package dev.darkvisuals.modules.impl.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.example.darkiridium.client.cosmetic.CosmeticMeshes;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import java.awt.Color;

import java.util.ArrayList;
import java.util.List;

import static com.example.darkiridium.client.render.SceneMesh.*;

final class KillSetPiece {
    private final Vec3 origin, approach;
    private final double width, height;
    private final List<Part> pieces = new ArrayList<>();
    private static final int DARK = 0x282136, SILVER = 0xb9aec9, WHITE = 0xf2eefa;
    private static final int ICE = 0xa8d9ec, PINE = 0x52775c, GOLD = 0xd6b970, BERRY = 0xa94c63;
    private static final List<Face> STAR = starMesh();
    private int grabbed = -1;
    private double holdDistance;

    private static final class Part {
        Vec3 position, previous, velocity, rotation=Vec3.ZERO, previousRotation=Vec3.ZERO;
        Vec3 spin;
        final Vec3 size;
        Part(Vec3 position,Vec3 size,Vec3 velocity,Vec3 spin) {
            this.position=position; previous=position; this.size=size; this.velocity=velocity; this.spin=spin;
        }
    }

    KillSetPiece(Vec3 origin, float width, float height, Vec3 viewer) {
        this.origin=origin;
        this.width=Math.clamp(width,.45,2.5);
        this.height=Math.clamp(height,.65,3.8);
        Vec3 toward=viewer.subtract(origin).multiply(1,0,1).normalize();
        approach=toward.lengthSqr()<.01?new Vec3(0,0,1):toward;
        add(0,.87,0,.72,.26,.72);
        add(0,.55,0,.72,.37,.4);
        for(int s:new int[]{-1,1}) {
            add(s*.56,.55,0,.3,.37,.4);
            add(s*.2,.18,0,.32,.36,.4);
        }
    }

    private void add(double x,double y,double z,double w,double h,double d) {
        int i=pieces.size();
        pieces.add(new Part(origin.add(x*width,y*height,z*width),point(w*width,h*height,d*width),
                approach.scale(-1.25).add(x*1.9,1.4+y,Math.sin(i*2.4)*.5),
                point(1.1+i*.35,(i%2==0?1:-1)*1.5,Math.sin(i*1.7)*1.2)));
    }

    private static List<Face> starMesh() {
        var b=new Builder(); CosmeticMeshes.star(b,Vec3.ZERO,1,.17,alpha(GOLD,1),alpha(WHITE,1)); return b.bake();
    }

    double pick(Vec3 eye,Vec3 view) {
        double best=Double.POSITIVE_INFINITY;
        for(Part p:pieces) {
            var hit=new AABB(p.position.subtract(p.size.scale(.6)),p.position.add(p.size.scale(.6)))
                    .clip(eye,eye.add(view.scale(8)));
            if(hit.isPresent()) best=Math.min(best,hit.get().distanceTo(eye));
        }
        return best;
    }

    void grab(Vec3 eye,Vec3 view) {
        double best=Double.POSITIVE_INFINITY;
        for(int i=0;i<pieces.size();i++) {
            Part p=pieces.get(i);
            var hit=new AABB(p.position.subtract(p.size.scale(.6)),p.position.add(p.size.scale(.6)))
                    .clip(eye,eye.add(view.scale(8)));
            if(hit.isPresent() && hit.get().distanceTo(eye)<best) {
                best=hit.get().distanceTo(eye); grabbed=i; holdDistance=Math.max(.6,p.position.subtract(eye).dot(view));
            }
        }
    }

    void release() { grabbed=-1; }

    void tick() {
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null || mc.player==null) return;
        for(int i=0;i<pieces.size();i++) {
            Part p=pieces.get(i);
            p.previous=p.position; p.previousRotation=p.rotation;
            for(int sub=0;sub<4;sub++) {
                double dt=KillMotion.STEP/4;
                if(i==grabbed) {
                    Vec3 target=mc.player.getEyePosition().add(mc.player.getLookAngle().scale(holdDistance));
                    p.velocity=target.subtract(p.position).scale(12);
                    if(p.velocity.length()>12) p.velocity=p.velocity.normalize().scale(12);
                } else p.velocity=KillMotion.gravity(p.velocity,dt);
                Vec3 nextRotation=p.rotation.add(p.spin.scale(dt));
                // A swept volume encloses both orientations; flat ground uses the actual rotated bounds.
                Vec3 half=halfExtent(p.size,p.rotation), nextHalf=halfExtent(p.size,nextRotation);
                AABB box=new AABB(p.position.subtract(half),p.position.add(half));
                double[] delta={p.velocity.x*dt,p.velocity.y*dt,p.velocity.z*dt};
                boolean grounded=false;
                for(int axis:new int[]{1,0,2}) {
                    double desired=delta[axis];
                    Vec3 movement=point(axis==0?desired:0,axis==1?desired:0,axis==2?desired:0);
                    for(var shape:mc.level.getBlockCollisions(null,box.expandTowards(movement).inflate(.001)))
                        for(AABB obstacle:shape.toAabbs()) delta[axis]=KillMotion.clip(box,obstacle,delta[axis],axis);
                    Vec3 actual=point(axis==0?delta[axis]:0,axis==1?delta[axis]:0,axis==2?delta[axis]:0);
                    box=box.move(actual); p.position=p.position.add(actual);
                    if(Math.abs(desired-delta[axis])>1e-7) {
                        if(axis==1) { grounded=desired<0; p.velocity=point(p.velocity.x,-p.velocity.y*.2,p.velocity.z); }
                        else p.velocity=point(axis==0?-p.velocity.x*.15:p.velocity.x,p.velocity.y,axis==2?-p.velocity.z*.15:p.velocity.z);
                    }
                }
                AABB rotated=new AABB(p.position.subtract(nextHalf).add(.001,.001,.001),p.position.add(nextHalf).subtract(.001,.001,.001));
                if(mc.level.noCollision(rotated)) p.rotation=nextRotation;
                else p.spin=p.spin.scale(.3);
                if(grounded) { p.velocity=p.velocity.multiply(.8,1,.8); p.spin=p.spin.scale(.85); }
            }
        }
    }

    private static Vec3 halfExtent(Vec3 size,Vec3 rotation) {
        Vec3 x=point(size.x*.5,0,0).xRot((float)rotation.x).yRot((float)rotation.y);
        Vec3 y=point(0,size.y*.5,0).xRot((float)rotation.x).yRot((float)rotation.y);
        Vec3 z=point(0,0,size.z*.5).xRot((float)rotation.x).yRot((float)rotation.y);
        return point(Math.abs(x.x)+Math.abs(y.x)+Math.abs(z.x),Math.abs(x.y)+Math.abs(y.y)+Math.abs(z.y),Math.abs(x.z)+Math.abs(y.z)+Math.abs(z.z));
    }

    record Geometry(Builder solid,Builder air) {}

    Geometry geometry(KillEffect.Mode mode,double t,float partial,Color accent) {
        t=Math.clamp(t,0,1);
        int violet=accent.getRGB()&0xffffff;
        var solid=new Builder(); var air=new Builder();
        switch(mode) {
            case FPV -> drone(solid,air,t);
            case TORNADO -> tornado(solid,air,t,violet);
            case FROST -> frost(solid,air,t,violet);
            case RAGDOLL -> ragdoll(solid,air,t,partial,violet);
            case NEW_YEAR -> holiday(solid,air,t,violet);
            default -> { }
        }
        return new Geometry(solid,air);
    }

    void draw(PoseStack pose,KillEffect.Mode mode,double t,float partial,Color accent) {
        Geometry mesh=geometry(mode,t,partial,accent);
        mesh.solid.drawWorld(pose,true);
        mesh.air.drawWorld(pose,false);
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

    private void tornado(Builder solid,Builder air,double t,int violet) {
        double fade=KillMotion.envelope(t,.14,.7), lift=KillMotion.smooth(KillMotion.phase(t,0,.8));
        double tower=height+2.4;
        for(int arm=0;arm<4;arm++) {
            Vec3 previous=null;
            for(int i=0;i<=32;i++) {
                double h=i/32d, a=arm*TAU/4+h*17-t*30;
                double r=(.13+Math.pow(h,1.35)*1.35)*(.4+.6*fade);
                Vec3 p=origin.add(polar(r,a)).add(.22*h*Math.sin(t*7),.08+h*tower,.18*h);
                if(previous!=null) ribbon(air,previous,p,UP.scale(.04+.18*h),arm%2==0?WHITE:violet,
                        fade*(.65-.42*h));
                previous=p;
            }
        }
        for(int i=0;i<38;i++) {
            double h=(i/38d+t*1.1)%1, a=i*2.39996-t*29+h*9;
            Vec3 p=origin.add(polar(.16+h*1.28,a)).add(0,.1+h*tower,0);
            double size=.025+(i%4)*.013;
            block(air,p,point(size,size*.65,size),a,h*5,alpha(i%4==0?violet:SILVER,fade*.85));
        }
        pulse(air,origin.add(0,.035,0),.3+fade*.7,.08,alpha(violet,fade*.4));
        for(int i=0;i<pieces.size();i++) {
            Part part=pieces.get(i);
            double a=t*24+i*TAU/6, r=(.3+i*.035)*fade;
            Vec3 p=origin.add(polar(r,a)).add(0,part.previous.y-origin.y+lift*2.3,0);
            block(air,p,part.size.scale(.65),a,t*7,alpha(i==0?WHITE:DARK,fade));
        }
    }

    private void frost(Builder solid,Builder air,double t,int violet) {
        double grow=KillMotion.smooth(KillMotion.phase(t,0,.32));
        double shatter=KillMotion.phase(t,.57,1), fade=1-KillMotion.smooth(shatter);
        if(shatter==0 && grow>0) {
            for(int i=0;i<pieces.size();i++) {
                Part p=pieces.get(i);
                block(air,p.previous,p.size.scale(.94),0,0,alpha(mix(DARK,ICE,.25+grow*.5),grow*.8));
            }
            // Three overlapping flat ice slabs enclose the silhouette, with a stepped frost rim.
            air.box(origin.add(0,height*.52,0),width*.66,height*.54*grow,width*.54,alpha(ICE,grow*.24));
            air.frame(origin.add(0,height*.52,0),point(width*.67,0,0),point(0,height*.54*grow,0),.025,alpha(WHITE,grow*.8));
            for(int i=0;i<10;i++) {
                double a=i*TAU/10, length=(.45+(i%4)*.28+height*.24)*grow;
                Vec3 p=origin.add(polar(width*.53+(i%2)*.14,a)).add(0,length*.45,0);
                shard(air,p,.08+(i%3)*.035,length,a,alpha(i%3==0?WHITE:ICE,grow*.78));
            }
            if(grow>.8) for(int i=0;i<4;i++) {
                double y=height*(.18+i*.18);
                air.beam(origin.add(-width*.4,y,-width*.56),origin.add(width*.3,y+.17,-width*.56),.012,.012,alpha(WHITE,(grow-.8)*4));
            }
        } else if(shatter>0) {
            double u=shatter;
            for(int i=0;i<40;i++) {
                double a=i*2.39996, speed=.6+(i%7)*.18;
                Vec3 p=origin.add(polar(speed*u,a)).add(0,Math.max(.035,(i%8)*height/8+u*1.2-u*u*2),0);
                block(air,p,point(.05+(i%3)*.026,.08+(i%4)*.04,.035+(i%2)*.03),a+u*5,u*7,
                        alpha(i%5==0?WHITE:ICE,fade*.85));
            }
            pulse(air,origin.add(0,.04,0),width*.6+u*1.8,.09,alpha(ICE,fade*.65));
        }
        for(int i=0;i<12;i++) {
            double a=i*2.39996+t*.7;
            Vec3 p=origin.add(polar(.5+(i%4)*.2,a)).add(0,(i%5)*.35+t*.4,0);
            air.box(p,.018,.018,.018,alpha(WHITE,grow*fade*.6));
        }
        pulse(air,origin.add(0,.025,0),.2+grow*.9,.045,alpha(violet,grow*fade*.35));
    }

    private void ragdoll(Builder solid,Builder air,double t,float partial,int violet) {
        double opacity=1-KillMotion.smooth(KillMotion.phase(t,.8,1));
        Builder target=opacity>=.999?solid:air;
        for(int i=0;i<pieces.size();i++) {
            Part p=pieces.get(i);
            Vec3 position=p.previous.lerp(p.position,Math.clamp(partial,0,1));
            Vec3 rotation=p.previousRotation.lerp(p.rotation,Math.clamp(partial,0,1));
            int color=i==0?0xcbb9a5:i==1?violet:i%2==0?DARK:0x66567c;
            block(target,position,p.size,rotation.y,rotation.x,alpha(color,opacity));
            if(i==0) {
                // Face pixels rotate with the head instead of floating in world space.
                for(int s:new int[]{-1,1}) {
                    Vec3 offset=point(s*p.size.x*.2,0,-p.size.z*.505).xRot((float)rotation.x).yRot((float)rotation.y);
                    block(target,position.add(offset),point(p.size.x*.12,p.size.y*.1,.008),rotation.y,rotation.x,alpha(DARK,opacity));
                }
            }
            if(i==1) {
                Vec3 offset=point(0,-p.size.y*.25,-p.size.z*.51).xRot((float)rotation.x).yRot((float)rotation.y);
                block(target,position.add(offset),point(p.size.x*.32,.025,.01),rotation.y,rotation.x,alpha(WHITE,opacity));
            }
        }
    }

    private static void block(Builder b,Vec3 center,Vec3 size,double yaw,double pitch,int color) {
        if((color>>>24)==0) return;
        b.block(center,point(size.x*.5,0,0).xRot((float)pitch).yRot((float)yaw),
                point(0,size.y*.5,0).xRot((float)pitch).yRot((float)yaw),
                point(0,0,size.z*.5).xRot((float)pitch).yRot((float)yaw),color);
    }

    private void holiday(Builder solid,Builder air,double t,int violet) {
        double grow=KillMotion.smooth(KillMotion.phase(t,0,.28));
        double burst=KillMotion.phase(t,.7,1), fade=1-KillMotion.smooth(burst);
        if(grow>0 && fade>0) {
            double tree=height+1;
            Builder b=fade>=.999 && grow>=.999?solid:air;
            b.box(origin.add(0,.25,0),.12,.25,.12,alpha(0x685548,grow*fade));
            for(int layer=0;layer<5;layer++) {
                double reveal=KillMotion.smooth(KillMotion.phase(t,layer*.035,.14+layer*.035));
                double radius=(.92-layer*.16)*reveal, y=.5+layer*tree*.17;
                if(radius<=.001) continue;
                b.box(origin.add(0,y,0),radius,.18*reveal,radius,alpha(PINE,fade));
                b.box(origin.add(0,y+.19*reveal,0),radius*.8,.03*reveal,radius*.8,alpha(WHITE,fade));
                for(int side=0;side<4;side++) {
                    double a=side*TAU/4+Math.PI/4;
                    Vec3 p=origin.add(polar(radius*.86,a)).add(0,y-.07,0);
                    b.box(p,.045,.06,.045,alpha((side+layer)%3==0?violet:(side%2==0?GOLD:BERRY),fade));
                }
            }
            air.add(STAR,origin.add(0,.6+tree*.85,0),point(.24,.24,.24),t*3.5,grow*fade);
            for(int i=0;i<4;i++) {
                double a=i*TAU/4+.4, size=.14+(i%2)*.04;
                Vec3 p=origin.add(polar(.82,a)).add(0,size,0);
                b.box(p,size,size,size,alpha(i%2==0?violet:BERRY,grow*fade));
                b.box(p.add(0,size+.004,0),size+.015,.025,size+.015,alpha(WHITE,grow*fade));
                b.box(p.add(0,0,-size-.005),.025,size,.01,alpha(GOLD,grow*fade));
                b.box(p.add(0,size+.04,0),.07,.04,.04,alpha(GOLD,grow*fade));
            }
        }
        for(int i=0;i<24;i++) {
            double a=i*2.39996+t*.6;
            double y=.1+((i*.137-t*.8)%1+1)%1*(height+1.5);
            Vec3 p=origin.add(polar(.65+(i%5)*.17,a)).add(0,y,0);
            air.box(p,.018,.018,.018,alpha(WHITE,grow*fade*.8));
        }
        if(burst>0) for(int i=0;i<24;i++) {
            double a=i*2.39996;
            Vec3 p=origin.add(polar((.7+i%5*.21)*burst,a)).add(0,height*.7+burst*1.5-burst*burst*2.5,0);
            block(air,p,point(.04,.07,.015),a+burst*7,burst*8,alpha(i%3==0?violet:i%2==0?GOLD:WHITE,fade));
        }
        pulse(air,origin.add(0,.035,0),.35+t*1.3,.05,alpha(violet,grow*fade*.4));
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
