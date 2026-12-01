package com.example.darkiridium.client.visual;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.feature.BaseFeature;
import com.example.darkiridium.client.feature.FeatureSetting;
import com.example.darkiridium.client.hud.HudRenderer;
import com.example.darkiridium.client.ui.GuiMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import static com.example.darkiridium.client.render.SceneMesh.*;

/** Client-side snowfall and wind-shaped drifts on exposed surfaces near the player. */
public final class NewYear extends BaseFeature {
    private record Foot(BlockPos base,double x,double z,Vec3 right,Vec3 forward,long time) {}
    private record Snowbank(Drift drift,java.util.List<Face> mesh) {
        static Snowbank of(Drift drift) { return new Snowbank(drift,drift.mesh()); }
    }
    private record Drift(Vec3 center, double rx, double rz, double phase, double height) {
        static Drift at(BlockPos pos,boolean openGround) {
            int seed = pos.hashCode();
            double positionRange=openGround?.32:.10;
            double rx=openGround?.42+hash(seed+27)*.38:.31+hash(seed+27)*.10;
            double rz=openGround?.37+hash(seed+57)*.38:.30+hash(seed+57)*.10;
            return new Drift(point(pos.getX()+.5+(hash(seed+7)-.5)*positionRange,pos.getY()+1.005,
                    pos.getZ()+.5+(hash(seed+17)-.5)*positionRange),rx,rz,hash(seed+31)*TAU,.034);
        }
        Drift grow() { return new Drift(center,rx,rz,phase,Math.min(.35,height+.019)); }

        double radius(double theta) { return 1 + .115*Math.sin(theta*3+phase) + .049*Math.sin(theta*5-phase); }
        double profile(double radius, double theta) {
            double r = radius / radius(theta);
            double slope = Math.max(0,1-r*r);
            return Math.pow(slope,1.53) * (1 + .32*r*Math.cos(theta + phase));
        }
        double surface(double x, double z) {
            double dx = (x-center.x)/rx, dz = (z-center.z)/rz;
            return height*profile(Math.hypot(dx,dz),Math.atan2(dz,dx));
        }
        Vec3 sample(double angle, double ring) {
            double radius = ring*radius(angle);
            double x = center.x + rx*radius*Math.cos(angle), z = center.z + rz*radius*Math.sin(angle);
            return point(x,center.y + surface(x,z),z);
        }
        Vertex vertex(double angle, double ring) {
            Vec3 p = sample(angle,ring);
            double dx = (surface(p.x+.006,p.z)-surface(p.x-.006,p.z))/.012;
            double dz = (surface(p.x,p.z+.006)-surface(p.x,p.z-.006))/.012;
            double shade=.22*Math.pow(ring,3)-Math.clamp(dx*.19+dz*.28,-.52,.13);
            return new Vertex(p,Vec3.ZERO,alpha(mix(PAPER,GRAY,Math.clamp(.26+shade*.74,.26,.82)),1));
        }
        java.util.List<Face> mesh() {
            var b=new Builder();
            final int sectors=30,layers=5;
            Vertex[][] rings=new Vertex[layers+1][sectors];
            for(int j=0;j<rings.length;j++) for(int i=0;i<sectors;i++) rings[j][i]=vertex(i*TAU/sectors,j/(double)layers);
            for(int j=0;j<layers;j++) for(int i=0;i<sectors;i++) {
                int next=(i+1)%sectors;
                if(j==0) b.triangle(rings[0][i],rings[1][i],rings[1][next]);
                else b.quad(rings[j][i],rings[j+1][i],rings[j+1][next],rings[j][next]);
            }
            return b.bake();
        }
    }

    private static final NewYear INSTANCE = new NewYear();
    private static final long FOOT_LIFE = 9_000_000_000L;
    private final FeatureSetting density = setting(FeatureSetting.number("density", "darkiridium.winter.density", 44, 8, 90, 1));
    private final FeatureSetting surfaces = setting(FeatureSetting.bool("surfaces", "darkiridium.winter.surfaces", true));
    private final LinkedHashMap<BlockPos, Snowbank> drifts = new LinkedHashMap<>();
    private final ArrayDeque<Foot> footprints = new ArrayDeque<>();
    private final Random random = new Random(1189);
    private final ThreadPoolExecutor meshWorker = new ThreadPoolExecutor(0, 1, 15, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(1), Thread.ofPlatform().daemon().name("Dark Iridium snow meshes").factory());
    private Future<Map<BlockPos, Snowbank>> pendingMeshes;
    private ClientLevel world;
    private Vec3 lastFoot;
    private boolean leftFoot;

    private NewYear() { super("new-year", Category.VISUALS, false); }
    public static void register() {
        ClickGuiManager.get().register(INSTANCE);
        ClientTickEvents.END_CLIENT_TICK.register(INSTANCE::tick);
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Darkiridium.id("winter_snow"), (g, delta) -> {
            if (!INSTANCE.isEnabled() || Minecraft.getInstance().screen != null) return;
            INSTANCE.snow(g,0,0,g.guiWidth(),g.guiHeight());
            int center=g.guiWidth()/2;
            INSTANCE.ledge(g,center-90,center+90,g.guiHeight()-22);
            for (var panel : HudRenderer.bounds().values())
                INSTANCE.ledge(g,panel.x()+3,panel.x()+panel.width()-3,panel.y());
        });
    }

    private void tick(Minecraft mc) {
        ClientLevel current = isEnabled() && surfaces.bool() && mc.player != null ? mc.level : null;
        if (world != current) {
            clearSurfaceState();
            world = current;
        }
        if (current == null) return;
        Vec3 p = mc.player.position();
        collectMeshes(mc, p);
        drifts.entrySet().removeIf(entry -> entry.getKey().distToCenterSqr(p)>240
                || !supportsSnow(mc,entry.getKey())
                || mc.player.tickCount%20==0 && (entry.getValue().drift.rx>.41||entry.getValue().drift.rz>.41)
                && !openGround(mc,entry.getKey()));
        if (pendingMeshes == null && mc.player.tickCount % 2 == 0) {
            Map<BlockPos, Drift> candidates = new LinkedHashMap<>();
            int room = 130 - drifts.size();
            for (int attempt=0;attempt<8;attempt++) {
                BlockPos offset=mc.player.blockPosition().offset(random.nextInt(19)-9,0,random.nextInt(19)-9);
                if (!mc.level.hasChunkAt(offset)) continue;
                for (int y=3;y>=-5;y--) {
                    BlockPos base=offset.offset(0,y,0);
                    if (!supportsSnow(mc,base)) continue;
                    if (candidates.containsKey(base)) break;
                    var old = drifts.get(base);
                    if (old == null && room > 0) {
                        candidates.put(base, Drift.at(base, openGround(mc, base)));
                        room--;
                    } else if (old != null && old.drift.height < .35) {
                        candidates.put(base, old.drift.grow());
                    }
                    break;
                }
            }
            if (!candidates.isEmpty()) pendingMeshes = meshWorker.submit(() -> bakeMeshes(candidates));
        }
        long now=System.nanoTime();
        if (mc.player.onGround() && (lastFoot==null || lastFoot.distanceToSqr(p)>.34)) {
            lastFoot=p;
            Vec3 forward=mc.player.getLookAngle().multiply(1,0,1).normalize();
            if (forward.lengthSqr() < .1) forward=point(0,0,1);
            Vec3 right=point(forward.z,0,-forward.x);
            Vec3 sole=p.add(right.scale(leftFoot?.114:-.114));
            leftFoot=!leftFoot;
            var base=BlockPos.containing(sole.add(0,-.15,0));
            double height=.028;
            BlockPos footprintBank=null;
            for(int dx=-1;dx<=1;dx++) for(int dz=-1;dz<=1;dz++) {
                var candidate=base.offset(dx,0,dz);
                var bank=drifts.get(candidate);
                if(bank==null) continue;
                double surface=bank.drift.surface(sole.x,sole.z);
                if(surface>height) { height=surface; footprintBank=candidate; }
            }
            if(footprintBank!=null) footprints.addLast(new Foot(footprintBank,sole.x,sole.z,right,forward,now));
        }
        while (!footprints.isEmpty() && (footprints.size()>32 || now-footprints.getFirst().time()>FOOT_LIFE))
            footprints.removeFirst();
    }

    private static Map<BlockPos, Snowbank> bakeMeshes(Map<BlockPos, Drift> candidates) throws InterruptedException {
        Map<BlockPos, Snowbank> built = new LinkedHashMap<>();
        for (var candidate : candidates.entrySet()) {
            if (Thread.interrupted()) throw new InterruptedException();
            built.put(candidate.getKey(), Snowbank.of(candidate.getValue()));
        }
        return built;
    }

    private void collectMeshes(Minecraft mc, Vec3 player) {
        if (pendingMeshes == null || !pendingMeshes.isDone()) return;
        try {
            for (var entry : pendingMeshes.get().entrySet()) {
                var base = entry.getKey();
                if (base.distToCenterSqr(player) <= 240 && supportsSnow(mc, base))
                    drifts.put(base, entry.getValue());
            }
        } catch (ExecutionException failure) {
            Darkiridium.LOGGER.warn("Could not build snow meshes", failure.getCause());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } finally {
            pendingMeshes = null;
        }
    }

    private void clearSurfaceState() {
        if (pendingMeshes != null) {
            pendingMeshes.cancel(true);
            pendingMeshes = null;
            meshWorker.purge();
        }
        drifts.clear();
        footprints.clear();
        lastFoot = null;
        leftFoot = false;
    }

    public static void close() {
        INSTANCE.clearSurfaceState();
        INSTANCE.world = null;
        INSTANCE.meshWorker.shutdownNow();
    }

    private static boolean supportsSnow(Minecraft mc,BlockPos pos) {
        return mc.level.hasChunkAt(pos) && mc.level.getBlockState(pos).isFaceSturdy(mc.level,pos,Direction.UP)
                && mc.level.getBlockState(pos.above()).isAir();
    }

    private static boolean openGround(Minecraft mc,BlockPos pos) {
        for(int x=-1;x<=1;x++) for(int z=-1;z<=1;z++)
            if((x!=0||z!=0)&&!supportsSnow(mc,pos.offset(x,0,z))) return false;
        return true;
    }

    public static void drawWorld(PoseStack pose) {
        Minecraft mc=Minecraft.getInstance();
        if (!INSTANCE.isEnabled() || mc.player==null || mc.level==null) return;
        Vec3 eye=mc.gameRenderer.getMainCamera().position();
        double seconds=System.nanoTime()/1e9;
        var snow=new Builder();
        var ground=new Builder();
        if (INSTANCE.surfaces.bool() && INSTANCE.world == mc.level)
            INSTANCE.drifts.values().forEach(bank -> ground.append(bank.mesh));
        ground.drawWorld(pose,true);
        for (int i=0;i<(int)INSTANCE.density.number();i++) {
            double x=wrap(hash(i*17+1)*20+Math.sin(seconds*.74+i)*.54,eye.x,20);
            double z=wrap(hash(i*33+8)*20+Math.cos(seconds*.55+i)*.42,eye.z,20);
            double y=wrap(hash(i*9)*11-seconds*(.55+hash(i+76)*.98),eye.y+1.5,11);
            Vec3 position=point(x,y,z);
            double distance=position.distanceTo(eye);
            double opacity=Math.clamp((distance-.2)*2,0,1)*Math.clamp((9.2-distance)/2.8,0,1);
            Vec3 toward=eye.subtract(position).normalize(), right=toward.cross(UP).normalize();
            if(right.lengthSqr()<.1) continue;
            double size=.022+hash(i+87)*.045;
            snow.mote(position,right,right.cross(toward),size,alpha(i%5==0?PAPER:CREAM,opacity*.77));
        }
        if (INSTANCE.world == mc.level)
            for (var foot : INSTANCE.footprints) INSTANCE.print(snow, foot);
        snow.drawWorld(pose,false);
    }

    private void print(Builder b, Foot foot) {
        double alpha=1-(System.nanoTime()-foot.time)/((double)FOOT_LIFE);
        var bank=drifts.get(foot.base);
        if(alpha<=0||bank==null) return;
        for (var sole:new double[][]{{.047,.073,.042},{-.058,.055,.033}}) {
            Vec3 center=point(foot.x,0,foot.z).add(foot.forward.scale(sole[0]));
            Vec3 first=null;
            Vertex core=printVertex(bank.drift,center,alpha*.47);
            if(core==null) continue;
            for(int i=0;i<=16;i++) {
                double a=TAU*i/16;
                Vec3 next=center.add(foot.right.scale(Math.cos(a)*sole[2])).add(foot.forward.scale(Math.sin(a)*sole[1]));
                if(first!=null) {
                    Vertex edgeA=printVertex(bank.drift,first,alpha*.19),edgeB=printVertex(bank.drift,next,alpha*.19);
                    if(edgeA!=null && edgeB!=null) b.triangle(core,edgeA,edgeB);
                }
                first=next;
            }
        }
    }

    private static Vertex printVertex(Drift drift,Vec3 p,double opacity) {
        double h=drift.surface(p.x,p.z);
        return h>.012?new Vertex(point(p.x,drift.center.y+h+.006,p.z),Vec3.ZERO,alpha(GRAY,opacity)):null;
    }

    public static void drawClickGui(GuiGraphics g,int x,int y,int w,int h) {
        if(!INSTANCE.isEnabled()) return;
        INSTANCE.snow(g,x,y,w,h);
        INSTANCE.ledge(g,x+8,x+w-8,y+2);
    }

    private void snow(GuiGraphics g,int x,int y,int width,int height) {
        if(width<2 || height<2) return;
        double time=System.nanoTime()/1e9;
        var mesh=new GuiMesh(g,x,y,width,height);
        for(int i=0;i<(int)density.number();i++) {
            float radius=(float)(.95+1.5*hash(i*11+40));
            float sx=x+(float)(frac(hash(i*31+50)+Math.sin(time*.62+i)*.018)*width);
            double progress=frac(hash(i*81+23)+time*(.025+hash(i)*.05));
            float sy=y+(float)(height*progress);
            double fade=Math.min(1,Math.min(progress,1-progress)*12);
            mesh.disc(sx,sy,radius,alpha(i%5==0?PAPER:CREAM,fade*(.30+hash(i*47+2)*.51)));
        }
        mesh.submit(g);
    }

    private void ledge(GuiGraphics g,int x,int right,int y) {
        if(!surfaces.bool() || world != Minecraft.getInstance().level || drifts.isEmpty() || right<=x) return;
        double amount=Math.min(1,drifts.size()/34.0);
        var mesh=new GuiMesh(g,x,y-12,right-x,14);
        float previous=y;
        for(int i=x;i<right;i++) {
            double progress=(i+1-x)/(double)(right-x), envelope=Math.pow(Math.sin(Math.PI*progress),.5);
            double folds=.62+.22*Math.sin(progress*13+1.4)+.14*Math.cos(progress*25+.1);
            float next=y-(float)(envelope*folds*9*amount);
            int light=alpha(mix(PAPER,GRAY,.28),.92), shade=alpha(mix(PAPER,GRAY,.54),.90);
            mesh.triangle(i,previous,i+1,next,i,y+1,light,light,shade);
            mesh.triangle(i,y+1,i+1,next,i+1,y+1,shade,light,shade);
            previous=next;
        }
        mesh.submit(g);
    }

    private static double wrap(double value,double center,double range) {
        return center+range*(frac((value-center)/range+.5)-.5);
    }
    private static double hash(int i) { return frac(Math.sin(i*82.719+.07)*14389.1297); }
    private static double frac(double n) { return n-Math.floor(n); }
}
