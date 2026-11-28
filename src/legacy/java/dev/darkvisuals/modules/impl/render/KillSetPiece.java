package dev.darkvisuals.modules.impl.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.example.darkiridium.client.cosmetic.CosmeticMeshes;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static com.example.darkiridium.client.render.SceneMesh.*;

final class KillSetPiece {
    private final Vec3 origin, approach;
    private final double width, height;
    private final List<Part> pieces = new ArrayList<>();
    private int grabbed = -1;
    private double holdDistance;
    private long previousFrame;

    private static final class Part {
        Vec3 position;
        final Vec3 size, impulse;
        Vec3 rest, velocity = Vec3.ZERO;
        boolean moved;
        Part(Vec3 start, Vec3 rest, Vec3 size, Vec3 impulse) {
            position = start; this.rest = rest; this.size = size; this.impulse = impulse;
        }
    }

    KillSetPiece(Vec3 origin, float width, float height, Vec3 viewer) {
        this.origin = origin;
        this.width = Math.clamp(width, .45, 2.5);
        this.height = Math.clamp(height, .65, 3.8);
        Vec3 toward = viewer.subtract(origin).multiply(1, 0, 1).normalize();
        approach = toward.lengthSqr() < .01 ? new Vec3(0, 0, 1) : toward;
        add(0, .84, 0, .62, .23, .58);
        add(0, .58, 0, .72, .33, .47);
        for (int side : new int[]{-1, 1}) {
            add(side * .55, .59, 0, .26, .34, .30);
            add(side * .21, .23, 0, .29, .35, .32);
        }
    }

    private void add(double x, double y, double z, double w, double h, double d) {
        Vec3 start = origin.add(x * width, y * height, z * width);
        Vec3 impulse = new Vec3(x * 1.25, .35 + y * .4, (y - .4) * 1.4);
        Vec3 size = new Vec3(w * width, h * height, d * width);
        Vec3 rest = origin.add(x * width * 1.6, size.y / 2, z * width + impulse.z);
        pieces.add(new Part(start, rest, size, impulse));
    }

    void draw(PoseStack pose, KillEffect.Mode mode, double t) {
        var solid = new Builder();
        var air = new Builder();
        switch (mode) {
            case FPV -> drone(solid, air, t);
            case TORNADO -> tornado(solid, air, t);
            case FROST -> frost(solid, air, t);
            case RAGDOLL -> ragdoll(solid, t);
            case NEW_YEAR -> holiday(solid, air, t);
            default -> { }
        }
        solid.drawWorld(pose,true);
        air.drawWorld(pose,false);
    }

    private void drone(Builder solid, Builder air, double t) {
        final double arrival = .54;
        Vec3 impact = origin.add(0,height*.49,0);
        if (t < arrival) {
            double travel = Math.pow(t / arrival,.83);
            Vec3 center = impact.add(0,(1-travel)*1.7,0).add(approach.scale((1-travel)*8));
            Vec3 lateral = point(approach.z,0,-approach.x);
            solid.oval(center,.23,.108,.28,18,alpha(GRAY,1));
            solid.oval(center.add(0,.068,0),.155,.064,.18,16,alpha(INK,1));
            solid.oval(center.subtract(approach.scale(.237)),.074,.061,.07,14,alpha(ORANGE,1));
            for(int sx:new int[]{-1,1}) for(int sz:new int[]{-1,1}) {
                Vec3 rotor=center.add(lateral.scale(sx*.34)).add(approach.scale(sz*.32)).add(0,.03,0);
                solid.cord(List.of(center,center.lerp(rotor,.46).add(0,-.033,0),rotor),.028,alpha(GRAY,1));
                solid.loop(rotor,lateral.scale(.162),approach.scale(.155),.026,24,alpha(INK,1));
                solid.oval(rotor,.042,.041,.042,10,alpha(ORANGE,1));
                double angle=t*198+sx*sz;
                Vec3 blade=polar(.132,angle);
                solid.cord(List.of(rotor.subtract(blade),rotor,rotor.add(blade)),.013,alpha(CREAM,1));
            }
            for(int i=1;i<8;i++) {
                Vec3 head=center.add(approach.scale(i*.22)).add(0,i*.044,0);
                roundMote(air,head,.039+i*.001,alpha(PAPER,(1-i/8d)*Math.sin(travel*Math.PI)*.48));
            }
            return;
        }
        double u = (t-arrival)/(1-arrival), fade = 1-u;
        pulse(air,origin.add(0,.07,0),.12+u*1.92,.02+u*.12,alpha(ORANGE,fade*.72));
        for(int i=0;i<20;i++) {
            double a=i*2.39996, speed=.48+(i%7)*.23;
            Vec3 p=impact.add(polar(speed*u,a)).add(0,Math.sin(i*4.11)*u*1.13-.64*u*u,0);
            Vec3 previous=impact.add(polar(speed*Math.max(0,u-.13),a)).add(0,Math.sin(i*4.11)*u*.89-.64*u*u,0);
            air.cord(List.of(previous,p),.008+.011*fade,alpha(i%3==0?CREAM:ORANGE,fade*.88));
            roundMote(air,p,.035+.024*fade,alpha(ORANGE,fade*.83));
        }
    }

    private void tornado(Builder solid, Builder air, double t) {
        double strength = Math.pow(Math.sin(Math.PI*t),.68);
        for (int arm=0;arm<3;arm++) {
            Vec3 previous=null;
            for(int i=0;i<=52;i++) {
                double h=i/52d, angle=arm*TAU/3 + h*17 - t*21;
                double radius=(.12+Math.pow(h,1.38)*1.35)*(.62+strength*.38);
                Vec3 center=origin.add(.25*Math.sin(h*2.8+t*3),.13+h*(height+2.25),.22*h);
                Vec3 p=center.add(polar(radius,angle));
                if(previous!=null) {
                    double thickness=(.044+h*.2)*Math.sin(Math.PI*h);
                    ribbon(air,previous,p,UP.scale(thickness),arm==0?CREAM:PAPER,strength*(.84-h*.61));
                }
                previous=p;
            }
        }
        for(int i=0;i<17;i++) {
            double h=(i/17d+t*1.9)%1, a=h*15+t*27+i*2.4;
            Vec3 p=origin.add(polar(.15+h*1.1,a)).add(0,.08+h*(height+1.4),0);
            roundMote(air,p,.018+(.04*h),alpha(i%5==0?BLUE:CREAM,strength*(.55-.35*h)));
        }
        for(int i=0;i<pieces.size();i++){
            Part part=pieces.get(i);
            double wake=Math.sin(Math.PI*t);
            Vec3 offset=part.position.subtract(origin);
            double a=t*18+i*1.32;
            Vec3 p=origin.add(polar((.18+offset.length()*.35)*wake,a)).add(0,offset.y+t*2.55,0);
            if(t<.76) shard(solid,p,.038+part.size.x*.12,.11+part.size.y*.18,a,alpha(PAPER,1));
        }
    }

    private void frost(Builder solid, Builder air, double t) {
        final double fracture=.57;
        if(t<fracture) {
            double growth=Math.pow(Math.min(1,t/.36),.74);
            if(growth<.02) return;
            for(int i=0;i<9;i++) {
                double a=i*2.39996;
                Vec3 p=origin.add(polar(.27+width*.14+i%3*.1,a)).add(0,(i%3)*.11,0);
                double length=(.4+(i%5)*.17+height*.12)*growth;
                shard(solid,p.add(0,length*.48,0),(.06+i%3*.025)*growth,length,a,alpha(i%4==0?CREAM:BLUE,1));
            }
            pulse(air,origin.add(0,.065,0),.15+growth*.66,.07,alpha(BLUE,growth*.55));
            return;
        }
        double u=(t-fracture)/(1-fracture), fade=1-u;
        pulse(air,origin.add(0,.077,0),.44+1.54*u,.13,alpha(BLUE,fade*.83));
        for(int i=0;i<29;i++) {
            double a=i*2.39996, radius=(.26+i%8*.14)*(.55+u);
            double y=Math.max(.038,(i%9)*height*.10+u*.9-u*u*1.7);
            Vec3 p=origin.add(polar(radius,a)).add(0,y,0);
            double w=.023+i%4*.009;
            shard(air,p,w,.09+i%4*.041,a+u*8,alpha(i%3==0?CREAM:BLUE,fade*.92));
        }
    }

    private void ragdoll(Builder sculpt, double t) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        long now = System.nanoTime();
        double dt = previousFrame == 0 ? .016 : Math.clamp((now - previousFrame) * 1e-9, 0, .07);
        previousFrame = now;
        boolean pressed = mc.player != null && mc.screen == null
                && GLFW.glfwGetMouseButton(mc.getWindow().handle(), GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        if (!pressed) grabbed = -1;
        Vec3 eye = mc.player.getEyePosition(), view = mc.player.getLookAngle();
        if (pressed && grabbed < 0) {
            double best = .37;
            for (int i = 0; i < pieces.size(); i++) {
                Vec3 offset = pieces.get(i).position.subtract(eye);
                double along = offset.dot(view);
                double error = offset.subtract(view.scale(along)).length();
                if (along > .25 && along < 8 && error < best) { grabbed = i; holdDistance = along; best = error; }
            }
        }
        for (int i = 0; i < pieces.size(); i++) {
            Part part = pieces.get(i);
            if (i == grabbed) {
                part.position = part.position.lerp(eye.add(view.scale(holdDistance)), 1 - Math.exp(-13 * dt));
                part.velocity = Vec3.ZERO;
                part.moved = true;
            } else if (part.moved) {
                Vec3 nextVelocity = part.velocity.add(0, -9.8 * dt, 0);
                Vec3 next = part.position.add(nextVelocity.scale(dt));
                double halfHeight = part.size.y / 2;
                var hit = mc.level.clip(new net.minecraft.world.level.ClipContext(part.position.add(0, -halfHeight + .004, 0),
                        next.add(0, -halfHeight, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player));
                if (hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
                    part.position = hit.getLocation().add(0, halfHeight + .004, 0);
                    part.velocity = Vec3.ZERO;
                } else {
                    part.position = next;
                    part.velocity = nextVelocity;
                }
            } else {
                double scatter = Math.max(0, 1 - t * 12);
                var target = part.rest.add(part.impulse.scale(scatter));
                part.position = part.position.lerp(target, 1 - Math.exp(-5.5 * dt));
            }
            int clay = i == 0 ? CREAM : i == 1 ? ORANGE : i % 2 == 0 ? PAPER : GRAY;
            double opacity = Math.min(1, (1 - t) * 6);
            Vec3 radius = part.size.scale(.50);
            sculpt.oval(part.position,radius.x,radius.y,radius.z,16,alpha(clay,opacity));
            if (i > 1) sculpt.loop(part.position.add(0,-radius.y*.47,0),
                    point(radius.x*.9,0,0),point(0,0,radius.z*.9),.017,18,alpha(CREAM,opacity));
        }
    }

    private void holiday(Builder solid, Builder air, double t) {
        double fade=Math.min(1,(1-t)*4), rise=Math.min(1,t*4.5);
        double tree=height*.98+.63;
        if(rise>.02 && t<.82) {
            double peel=Math.clamp((t-.6)/.22,0,1);
            Vec3 tip=origin.add(0,tree+.14,0);
            var shape=new Builder();
            CosmeticMeshes.star(shape,Vec3.ZERO,.19*rise,.046*rise,alpha(CREAM,1),alpha(ORANGE,1));
            air.add(shape.bake(),tip,point(1,1,1),t*4.8,fade*(1-peel));
            for(int branch=0;branch<2;branch++) {
                Vec3 previous=null;
                for(int i=0;i<=46;i++) {
                    double f=i/46d, a=branch*Math.PI+f*TAU*2.2+t*3.1;
                    double r=(.86+.67*peel)*Math.pow(1-f,.89);
                    Vec3 p=origin.add(polar(r,a)).add(0,.09+tree*f,0);
                    if(previous!=null && f<rise+.032) {
                        ribbon(air,previous,p,UP.scale(.02+.051*(1-f)),branch==0?SAGE:PAPER,fade*(1-peel));
                    }
                    previous=p;
                }
            }
        }
        for(int i=0;i<28;i++) {
            double a=i*2.39996+t*.76;
            double y=Math.max(.045,height*.48+(1.2+i%6*.32)*t-3.57*t*t);
            Vec3 p=origin.add(polar(t*(.58+i%7*.226),a)).add(0,y,0);
            double radius=(.024+i%4*.012)*(1+.2*Math.sin(i+t*7));
            roundMote(air,p,radius,alpha(i%7==0?ORANGE:CREAM,fade*rise*.81));
        }
        pulse(air,origin.add(0,.05,0),.18+t*1.76,.05,alpha(CREAM,fade*.5));
    }

    private static void shard(Builder b,Vec3 center,double radius,double height,double angle,int color) {
        Vec3 top=center.add(polar(radius*.75,angle)).add(0,height*.54,0);
        Vec3 base=center.add(0,-height*.48,0);
        for(int i=0;i<6;i++) {
            Vec3 a=center.add(polar(radius,angle+i*TAU/6)), next=center.add(polar(radius,angle+(i+1)*TAU/6));
            b.triangle(a,top,next,color);
            b.triangle(next,base,a,color);
        }
    }

    private static void pulse(Builder b,Vec3 center,double radius,double width,int color) {
        int clear=color&0xFFFFFF;
        for(int i=0;i<54;i++) {
            double a=TAU*i/54,next=TAU*(i+1)/54;
            Vertex p=new Vertex(center.add(polar(radius,a)),Vec3.ZERO,color);
            Vertex q=new Vertex(center.add(polar(radius,next)),Vec3.ZERO,color);
            b.quad(p,q,new Vertex(center.add(polar(radius+width,next)),Vec3.ZERO,clear),
                    new Vertex(center.add(polar(radius+width,a)),Vec3.ZERO,clear));
            b.quad(q,p,new Vertex(center.add(polar(Math.max(0,radius-width),a)),Vec3.ZERO,clear),
                    new Vertex(center.add(polar(Math.max(0,radius-width),next)),Vec3.ZERO,clear));
        }
    }

    private static void ribbon(Builder b,Vec3 a,Vec3 c,Vec3 up,int color,double opacity) {
        var v=new Vertex(a,Vec3.ZERO,alpha(color,opacity));
        var w=new Vertex(c,Vec3.ZERO,alpha(color,opacity));
        b.quad(v,w,new Vertex(c.add(up),Vec3.ZERO,alpha(color,0)),new Vertex(a.add(up),Vec3.ZERO,alpha(color,0)));
        b.quad(w,v,new Vertex(a.subtract(up),Vec3.ZERO,alpha(color,0)),new Vertex(c.subtract(up),Vec3.ZERO,alpha(color,0)));
    }

    private static void roundMote(Builder b,Vec3 p,double radius,int color) {
        Vec3 toward=Minecraft.getInstance().gameRenderer.getMainCamera().position().subtract(p).normalize();
        Vec3 right=toward.cross(UP).normalize();
        if(right.lengthSqr()<.1) right=point(1,0,0);
        b.mote(p,right,right.cross(toward),radius,color);
    }
}
