package com.example.darkiridium.client.cosmetic;

import net.minecraft.world.phys.Vec3;

import java.util.List;

import static com.example.darkiridium.client.render.SceneMesh.*;

/** Hand-built, stepped models in player model units. Transparent lenses stay separate. */
public final class CosmeticMeshes {
    public record Model(List<Face> solid, List<Face> glass) {}
    private static final Vec3 X = point(1,0,0), Y = UP, Z = point(0,0,1);
    private static final int DARK = alpha(0x1c1826,1), EDGE = alpha(0x443954,1);
    private static final int SILVER = alpha(0xb9aec9,1), VIOLET = alpha(0xb397f5,1);
    private static final int WHITE = alpha(0xf2eefa,1), GOLD = alpha(0xd6b970,1);
    private static final int ICE = alpha(0xa8d9ec,1), GREEN = alpha(0x52775c,1);
    private static final int RED = alpha(0xa94c63,1);
    private static final int ORANGE = alpha(0xd97757,1);

    private CosmeticMeshes() {}

    public static Model item(Wardrobe.Item item) {
        var b = new Builder();
        var glass = new Builder();
        int color = alpha(item.rgb(),1);
        int trim = item.seasonal() ? WHITE : SILVER;
        boolean alternate = item.variation() % 2 != 0;
        switch (item.shape()) {
            case BAND -> {
                b.frame(point(0,-7.15,0),X.scale(4.5),Z.scale(4.5),.24,color);
                for (int i=-1;i<=1;i++) {
                    Vec3 p=point(i*2.6,-7.2,-4.83);
                    if (item.seasonal()) snowflake(b,p,i==0?.82:.5,trim);
                    else gem(b,p,i==0?.67:.35,i==0?.77:.42,.27,alternate?GOLD:VIOLET);
                }
                b.box(point(0,-7.2,4.65),.62,.36,.22,trim);
            }
            case ANTENNA -> {
                double s=alternate?1:-1;
                b.box(point(s*1.2,-8.3,0),1.4,.3,1.35,DARK);
                b.beam(point(s*1.2,-8.5,0),point(s*1.2,-10.4,0),.18,.18,SILVER);
                b.beam(point(s*1.2,-10.4,0),point(s*2.2,-11.4,0),.18,.18,color);
                b.box(point(s*2.2,-11.8,0),.57,.57,.57,color);
                b.box(point(s*2.2,-11.8,-.59),.28,.28,.07,VIOLET);
                b.frame(point(s*2.2,-11.8,0),X.scale(.8),Z.scale(.8),.09,trim);
            }
            case VISOR -> eyewear(b,glass,color,alternate?.48:.35,true);
            case MONO -> {
                Vec3 c=point(2,-4.2,-4.9);
                b.frame(c,X.scale(1.45),Y.scale(1.35),.18,color);
                glass.box(c,1.27,1.17,.1,alpha(item.rgb(),.35));
                b.box(c.add(1.68,0,.1),.3,.46,.3,trim);
                for(int i=0;i<5;i++) b.frame(point(3.7,-3+i*.58,-4.6),X.scale(.19),Y.scale(.26),.06,i%2==0?trim:color);
                if(alternate) for(int i=-1;i<=1;i++) {
                    b.box(c.add(i*.9,-1.57,0),.19,.27,.18,trim);
                    b.box(c.add(i*.9,1.57,0),.19,.27,.18,trim);
                }
            }
            case CROWN -> crown(b,color,alternate?GOLD:VIOLET);
            case CAP -> cap(b,color,trim,false);
            case EARS -> ears(b,color,trim);
            case HORNS, ANTLERS -> horns(b,color,trim,item.shape()==Wardrobe.Shape.ANTLERS);
            case HALO -> {
                Vec3 c=point(0,-11.5,0);
                b.frame(c,X.scale(4.35),Z.scale(4.35),.19,color);
                for(int s:new int[]{-1,1}) for(int q:new int[]{-1,1})
                    gem(b,c.add(s*4.35,0,q*4.35),.37,.44,.37,item.seasonal()?RED:VIOLET);
                b.frame(c.add(0,.36,0),X.scale(3.82),Z.scale(3.82),.075,trim);
            }
            case PACK, GIFT -> pack(b,color,trim,item.shape()==Wardrobe.Shape.GIFT,item.id().equals("cell"));
            case WINGS -> wings(b,color,trim,item.id().equals("wings-moth")?1:0);
            case SCARF -> scarf(b,color,trim);
            case SANTA -> {
                b.frame(point(0,-8.5,0),X.scale(4.4),Z.scale(4.4),.6,WHITE);
                for(int i=0;i<5;i++) b.box(point(i*.35,-9.1-i*.8,0),3.8-i*.65,.42,3.8-i*.65,color);
                b.beam(point(1.4,-12.3,0),point(3,-12.3,0),.48,.48,color);
                b.box(point(3.3,-11.9,0),.72,.72,.72,WHITE);
            }
            case TOP -> {
                b.box(point(0,-8.6,0),5.5,.25,5.5,color);
                b.box(point(0,-10.35,0),3.6,1.55,3.6,color);
                b.frame(point(0,-9.2,0),X.scale(3.65),Z.scale(3.65),.27,trim);
                gem(b,point(0,-9.3,-3.94),.52,.55,.13,VIOLET);
            }
            case TREE -> {
                b.box(point(0,-8.55,0),.6,.5,.6,alpha(0x655044,1));
                for(int layer=0;layer<4;layer++) {
                    double r=3.35-layer*.72, y=-9-layer*1.12;
                    b.box(point(0,y,0),r,.43,r,alpha(mix(item.rgb(),0x1c1826,.08+layer*.025),1));
                    b.box(point(0,y-.48,0),r*.75,.16,r*.75,WHITE);
                    for(int s:new int[]{-1,1}) b.box(point(s*r*.65,y,-r-.05),.19,.24,.18,layer%2==0?RED:GOLD);
                }
                star(b,point(0,-13.9,0),.85,.23,GOLD,WHITE);
            }
            case STAR -> {
                b.frame(point(0,-8.5,0),X.scale(4.4),Z.scale(4.4),.17,DARK);
                b.box(point(0,-9.4,0),.16,.9,.16,trim);
                star(b,point(0,-11.15,0),2.2,.32,color,GOLD);
            }
            case BERET -> beret(b,color,trim,alternate);
            case MASK -> mask(b,color,trim,alternate);
            case FLOWER -> flower(b,color,trim,alternate);
            case EARPHONES -> earphones(b,color,trim,alternate);
            case JETPACK -> jetpack(b,color,trim,alternate);
            case PANEL_WINGS -> panelWings(b,color,trim,item.variation()%3);
            case TAIL -> tail(b,color,trim,alternate);
            case SWORD -> sword(b,color,trim,alternate);
            case LANTERN -> lantern(b,color,trim,alternate);
            case BEANIE -> beanie(b,color,trim,item.seasonal());
            case WREATH -> wreath(b,color,trim);
            case CANDLE -> candle(b,color,trim,alternate);
        }
        return new Model(b.bake(),glass.bake());
    }

    private static void beret(Builder b,int color,int trim,boolean tilted) {
        double lean=tilted?.45:-.35;
        b.box(point(0,-8.3,0),4.2,.55,4.2,color);
        b.box(point(lean,-8.75,0),3.6,.5,3.6,color);
        b.box(point(lean*1.8,-9.15,0),2.7,.38,2.7,color);
        b.frame(point(0,-8.05,0),X.scale(4.3),Z.scale(4.3),.16,trim);
        b.box(point(lean*2,-9.4,0),.24,.32,.24,trim);
        b.box(point(0,-8.6,-4.24),1.15,.42,.12,trim);
    }

    private static void mask(Builder b,int color,int trim,boolean fanged) {
        b.box(point(0,-4.2,-4.95),2.35,1.75,.42,color);
        b.box(point(0,-4.2,-5.3),2.05,1.35,.12,trim);
        for(int s:new int[]{-1,1}) {
            b.box(point(s*.93,-3.85,-5.38),.62,.5,.06,DARK);
            b.box(point(s*.93,-3.85,-5.42),.25,.2,.03,VIOLET);
            b.box(point(s*.93,-4.9,-5.38),.58,.16,.06,DARK);
            b.box(point(s*2.32,-4.2,-4.4),.14,.95,.75,DARK);
            b.box(point(s*2.45,-4.2,-3.1),.18,.3,.55,trim);
        }
        b.box(point(0,-4.15,-5.37),.22,.9,.07,DARK);
        if(fanged) for(int s:new int[]{-1,1}) b.box(point(s*.62,-5.42,-5.34),.18,.36,.05,WHITE);
    }

    private static void flower(Builder b,int color,int trim,boolean alternate) {
        for(int i=0;i<(alternate?6:5);i++) {
            double a=i*TAU/(alternate?6:5);
            Vec3 center=point(Math.cos(a)*2.6,-9.1+Math.sin(a*.7)*.2,Math.sin(a)*2.6);
            b.box(center,.92,.34,.92,i%2==0?color:trim);
            b.box(center.add(Math.cos(a)*.7,.05,Math.sin(a)*.7),.52,.22,.52,color);
        }
        b.box(point(0,-9.05,0),.62,.4,.62,GOLD);
        b.frame(point(0,-8.45,0),X.scale(3.4),Z.scale(3.4),.12,DARK);
    }

    private static void earphones(Builder b,int color,int trim,boolean alternate) {
        b.frame(point(0,-8.6,0),X.scale(3.9),Z.scale(3.9),.2,color);
        b.box(point(0,-9.4,0),3.1,.35,2.4,color);
        for(int s:new int[]{-1,1}) {
            b.box(point(s*4.05,-4.9,0),.95,1.35,1.35,color);
            b.box(point(s*3.65,-4.9,0),.32,1.05,1.05,trim);
            b.box(point(s*4.15,-3.35,0),.35,.35,.35,alternate?VIOLET:GOLD);
        }
    }

    private static void jetpack(Builder b,int color,int trim,boolean alternate) {
        for(int s:new int[]{-1,1}) {
            b.box(point(s*1.45,4.9,4.55),1.05,2.6,1.05,color);
            b.box(point(s*1.45,7.45,4.55),.8,.35,.8,trim);
            b.box(point(s*1.45,2.15,4.55),.55,.35,.55,DARK);
            b.box(point(s*1.45,1.75,4.55),.42,.28,.42,alternate?VIOLET:ORANGE);
            b.box(point(s*1.45,4.4,3.5),.3,.5,.3,trim);
        }
        b.box(point(0,4.8,4.2),1.1,1.6,.55,DARK);
        b.box(point(0,4.8,4.52),.5,.9,.12,VIOLET);
        for(int s:new int[]{-1,1}) b.box(point(s*2.25,5.6,4.0),.35,1.9,.35,trim);
    }

    private static void panelWings(Builder b,int color,int trim,int style) {
        for(int s:new int[]{-1,1}) {
            b.box(point(s*1.35,3.0,3.2),.55,.7,.5,DARK);
            for(int i=0;i<5;i++) {
                double x=3.1+i*1.72, top=1.6-i*.55, bottom=8.6-i*.85;
                if(style==1) bottom=6.8+Math.sin(i*.9)*1.4;
                if(style==2) top=2.6-i*.35;
                b.box(point(s*x,(top+bottom)*.5,4.3+i*.11),.86,(bottom-top)*.5,.16,i%3==0?trim:color);
                b.box(point(s*x,top+.3,4.15+i*.11),.5,.16,.09,trim);
                if(i%2==0) b.box(point(s*(x-.45),(top+bottom)*.5,4.12+i*.11),.12,.5,.08,DARK);
            }
            b.beam(point(s*1.5,3.3,3.3),point(s*10.2,7.2,5.3),.22,.22,trim);
        }
    }

    private static void tail(Builder b,int color,int trim,boolean alternate) {
        Vec3[] path={point(.9,3.4,3.3),point(1.6,2.3,5.1),point(2.6,.4,6.6),point(3.9,-1.9,7.2),point(5.6,-3.6,6.4)};
        double[] widths={.62,.55,.44,.32,.2};
        for(int i=0;i<path.length-1;i++) b.beam(path[i],path[i+1],widths[i]*2,widths[i]*2,i==path.length-2?trim:color);
        Vec3 tip=alternate?point(6.7,-3.2,5.6):point(6.5,-4.8,6.0);
        b.beam(path[4],tip,.28,.28,trim);
        b.box(point(.9,3.5,3.2),.75,.6,.55,DARK);
        for(int i=1;i<path.length;i++) b.box(path[i],widths[i]+.06,.16,widths[i]+.06,i%2==0?trim:color);
    }

    private static void sword(Builder b,int color,int trim,boolean alternate) {
        Vec3 low=point(-4.9,8.2,4.35), guard=point(4.6,-2.4,4.35), grip=point(7.2,-5.2,4.35);
        b.beam(low,guard,.52,.3,color);
        b.beam(low,guard,.24,.32,trim);
        b.beam(guard,grip,.26,.26,alternate?GOLD:trim);
        b.beam(guard.add(-.75,-.75,0),guard.add(.75,.75,0),.16,.5,alternate?VIOLET:GOLD);
        for(int i=0;i<4;i++) b.box(guard.lerp(grip,.18+i*.2),.3,.13,.3,DARK);
        b.beam(low,low.add(.55,-.55,0),.55,.32,GOLD);
    }

    private static void lantern(Builder b,int color,int trim,boolean alternate) {
        Vec3 c=point(-3.5,3.2,4.2);
        b.beam(point(-1.2,6.4,3.6),c.add(0,1.3,0),.16,.16,DARK);
        b.box(c.add(0,1.15,0),.42,.18,.42,trim);
        b.box(c,.78,.95,.78,color);
        b.box(c.add(0,0,-.8),.6,.72,.06,alternate?VIOLET:GOLD);
        b.box(c.add(0,0,.8),.6,.72,.06,alternate?VIOLET:GOLD);
        b.box(c.add(.8,0,0),.06,.72,.6,alternate?GOLD:VIOLET);
        b.box(c.add(0,-1.1,0),.55,.2,.55,DARK);
        b.box(c.add(0,-1.35,0),.4,.18,.4,trim);
    }

    private static void beanie(Builder b,int color,int trim,boolean pom) {
        b.box(point(0,-8.5,0),4.3,.55,4.3,trim);
        b.box(point(0,-9.2,0),4.0,.9,4.0,color);
        b.box(point(0,-10.15,0),3.35,.9,3.35,color);
        b.box(point(0,-10.95,0),2.35,.75,2.35,color);
        b.box(point(0,-11.5,0),1.15,.4,1.15,color);
        for(int i=-1;i<=1;i++) b.box(point(i*2.2,-8.5,-4.35),.55,.7,.12,i%2==0?WHITE:color);
        if(pom) b.box(point(0,-12.0,0),.72,.55,.72,WHITE);
        b.box(point(0,-8.05,-4.3),1.6,.16,.12,trim);
    }

    private static void wreath(Builder b,int color,int trim) {
        b.frame(point(0,-7.6,0),X.scale(4.4),Z.scale(4.4),.3,color);
        for(int i=0;i<12;i++) {
            double a=i*TAU/12;
            Vec3 p=point(Math.cos(a)*4.4,-7.6,Math.sin(a)*4.4);
            b.box(p,.5,.32,.5,i%3==0?trim:color);
            if(i%3==1) b.box(p.add(0,.22,.15),.18,.18,.18,i%6==1?RED:GOLD);
        }
        b.box(point(0,-7.6,-4.55),.9,.7,.3,RED);
        b.box(point(0,-7.6,-4.72),.4,.3,.06,WHITE);
    }

    private static void candle(Builder b,int color,int trim,boolean alternate) {
        b.box(point(0,-9.0,0),.85,.28,.85,trim);
        b.box(point(0,-10.4,0),.6,1.4,.6,color);
        b.box(point(0,-11.25,0),.42,.4,.42,alternate?VIOLET:WHITE);
        star(b,point(0,-11.8,0),.55,.12,GOLD,WHITE);
        for(int s:new int[]{-1,1}) b.box(point(s*.75,-10.2,.1),.16,.35,.16,GOLD);
    }

    public static Model glasses() {
        var b=new Builder(); var glass=new Builder();
        eyewear(b,glass,VIOLET,.28,false);
        return new Model(b.bake(),glass.bake());
    }

    private static void eyewear(Builder b,Builder glass,int color,double opacity,boolean visor) {
        double rx=visor?1.92:1.65, ry=visor?1.24:1.04;
        for(int s:new int[]{-1,1}) {
            Vec3 c=point(s*2.05,-4.28,-5.02);
            b.frame(c,X.scale(rx),Y.scale(ry),visor?.2:.13,color);
            glass.box(c,rx-.16,ry-.16,.11,alpha(0x93bed8,opacity));
            // A small bright pixel reads as a reflection, not an opaque lens.
            glass.box(c.add(-.67,-.48,-.115),.39,.075,.015,alpha(0xf2eefa,.55));
            b.beam(point(s*3.9,-4.28,-4.9),point(s*4.35,-4.28,-3.9),.14,.14,color);
            b.beam(point(s*4.35,-4.28,-3.9),point(s*4.35,-4.28,2.9),.14,.14,DARK);
            b.box(point(s*4.35,-4.28,-3.65),.21,.23,.32,SILVER);
        }
        b.beam(point(-.44,-4.48,-5.02),point(.44,-4.48,-5.02),.12,.12,color);
    }

    private static void crown(Builder b,int color,int jewel) {
        b.frame(point(0,-8.45,0),X.scale(4.35),Z.scale(4.35),.38,color);
        for(int s:new int[]{-1,1}) for(int i=-1;i<=1;i++) {
            double h=i==0?1.35:.83;
            b.box(point(i*3,-8.9-h*.5,s*4.35),.48,h*.5,.35,color);
            b.box(point(s*4.35,-8.9-h*.5,i*3),.35,h*.5,.48,color);
            gem(b,point(i*3,-9,s*4.75),.27,.36,.15,jewel);
        }
    }

    private static void ears(Builder b,int color,int trim) {
        for(int s:new int[]{-1,1}) for(int i=0;i<4;i++) {
            Vec3 p=point(s*(2.65+i*.35),-8.35-i*.73,-1.05);
            b.box(p,1.15-i*.24,.4,.63,color);
            if(i<3) b.box(p.add(0,.04,-.65),.62-i*.17,.28,.055,trim);
        }
    }

    private static void cap(Builder b,int color,int trim,boolean conical) {
        if(conical) {
            for(int i=0;i<5;i++) b.box(point(0,-8.25-i*.46,0),6.2-i*1.16,.24,6.2-i*1.16,color);
            b.frame(point(0,-8.2,0),X.scale(6.25),Z.scale(6.25),.09,trim);
            return;
        }
        b.box(point(0,-8.3,0),4.45,.72,4.45,color);
        b.box(point(0,-9.35,.25),3.75,.4,3.8,color);
        b.box(point(0,-9.92,.5),2.8,.17,2.9,color);
        b.box(point(0,-7.9,-5.5),3.6,.19,2.1,color);
        b.box(point(0,-7.87,-7.5),2.7,.16,.3,trim);
        b.box(point(0,-8.62,-4.49),.7,.45,.09,trim);
        b.box(point(0,-8.62,-4.6),.24,.24,.025,VIOLET);
    }

    private static void horns(Builder b,int color,int trim,boolean branches) {
        for(int s:new int[]{-1,1}) {
            Vec3[] path={point(s*2.8,-8.1,0),point(s*3.4,-9.6,.15),point(s*4.4,-10.8,.25),point(s*4.7,-12.5,0)};
            segments(b,path,new double[]{.66,.48,.24},color);
            b.box(path[0],.78,.2,.78,trim);
            if(branches) {
                b.beam(path[1],point(s*2.6,-11.5,.15),.22,.22,trim);
                b.beam(path[2],point(s*6.1,-12.1,.25),.23,.23,color);
            } else b.box(path[2],.29,.24,.3,VIOLET);
        }
    }

    private static void pack(Builder b,int color,int trim,boolean gift,boolean battery) {
        Vec3 c=point(0,4.4,4.2);
        b.box(c,3.3,3.55,1.85,color);
        b.box(c.add(0,-3.65,0),2.8,.18,1.55,trim);
        for(int s:new int[]{-1,1}) b.box(point(s*2.6,4.5,2.2),.35,3.5,.2,DARK);
        if(gift) {
            b.box(c.add(0,0,1.9),.38,3.55,.12,trim);
            b.box(c.add(0,0,1.91),3.32,.38,.13,trim);
            b.box(c.add(0,-3.62,0),.38,.11,1.88,trim);
            for(int s:new int[]{-1,1}) b.frame(c.add(s*.86,-4.1,0),X.scale(.68),Z.scale(.6),.18,trim);
        } else {
            b.box(c.add(0,.9,2.05),2.55,1.56,.47,battery?DARK:trim);
            b.box(c.add(0,.9,2.55),2.18,1.15,.06,battery?GREEN:color);
            for(int s:new int[]{-1,1}) b.box(c.add(s*2,-1.9,1.96),.29,.55,.15,GOLD);
            b.frame(c.add(0,-3.95,0),X.scale(1.05),Y.scale(.6),.14,DARK);
            if(battery) for(int i=0;i<3;i++) b.box(c.add(-1.2+i*1.2,.9,2.64),.32,.65,.04,VIOLET);
        }
    }

    private static void scarf(Builder b,int color,int trim) {
        b.frame(point(0,.6,0),X.scale(4.5),Z.scale(2.6),.55,color);
        b.box(point(2,2.9,-2.8),.85,2.25,.3,color);
        b.box(point(.35,2,-2.8),.6,1.4,.3,color);
        for(int i=0;i<3;i++) b.box(point(2,1.6+i*1.2,-3.12),.86,.18,.04,trim);
        for(int i=-1;i<=1;i++) b.box(point(2+i*.57,5.4,-2.8),.14,.35,.28,trim);
    }

    private static void wings(Builder b,int color,int trim,int kind) {
        for(int s:new int[]{-1,1}) {
            Vec3 root=point(s*1.3,2.8,3);
            Vec3 top=point(s*10.9,-5.4,4.8), outer=point(s*13,1.3,5.5);
            b.beam(root,top,.3,.3,kind==3?WHITE:DARK);
            if(kind==1 || kind==2 || kind==4) {
                // Flat stepped panels keep the silhouette broad without smooth balloon surfaces.
                for(int i=0;i<6;i++) {
                    double x=3.3+i*1.65, topY=-1.2-i*.73, bottom=8.2-i*.65;
                    if(kind==1) bottom=6.5+Math.sin(i*.8)*1.8;
                    b.box(point(s*x,(topY+bottom)*.5,4.4+i*.13),.87,(bottom-topY)*.5,.17,
                            i%3==0?trim:color);
                    if(kind==1) b.box(point(s*x,topY+2.3,4.16+i*.13),.45,.55,.09,VIOLET);
                    if(kind==4) b.box(point(s*x,topY+.5,4.15+i*.13),.62,.16,.1,WHITE);
                }
                b.beam(top,outer,.23,.23,trim);
                for(int i=0;i<3;i++) b.beam(root,point(s*(7+i*2.7),7-i*2.5,5.2),.17,.17,trim);
            } else {
                for(int i=0;i<7;i++) {
                    Vec3 start=root.add(s*i*.55,i*.3,0), end=point(s*(12.8-i*.95),-3.8+i*1.75,5+i*.15);
                    b.beam(start,end,kind==3?.25:.45,kind==3?.25:.18,i%3==0?trim:color);
                    if(kind==3) b.box(end,.34,.34,.34,GOLD);
                    else for(int j=0;j<3;j++) b.box(end.add(-s*j*.45,j*.35,0),.55,.3,.19,i%2==0?color:trim);
                }
            }
            b.box(root,.65,.75,.5,DARK);
        }
    }

    public static Model legacy(String id) {
        var b=new Builder();
        switch(id) {
            case "nimbus" -> {
                return item(new Wardrobe.Item(id,Wardrobe.Shape.HALO,0xb397f5,false,0));
            }
            case "w1" -> wings(b,VIOLET,WHITE,1);
            case "w2" -> wings(b,ICE,VIOLET,4);
            case "black" -> wings(b,DARK,SILVER,2);
            case "hw_bone_wings" -> wings(b,WHITE,GOLD,3);
            case "cap" -> {
                cap(b,VIOLET,WHITE,false);
                b.box(point(0,-10.7,0),.16,.65,.16,SILVER);
            }
            case "china" -> cap(b,alpha(0x677e62,1),GOLD,true);
            case "nike" -> {
                cap(b,DARK,SILVER,false);
                b.beam(point(-1,-8.9,-4.61),point(-.5,-8.5,-4.61),.12,.12,WHITE);
                b.beam(point(-.5,-8.5,-4.61),point(1.5,-9.1,-4.61),.12,.12,WHITE);
            }
            case "morty" -> {
                b.frame(point(0,-4.3,0),X.scale(4.5),Z.scale(4.5),.13,DARK);
                b.box(point(-2,-4.25,-4.7),1.48,1.22,.25,DARK);
                b.frame(point(-2,-4.25,-4.98),X.scale(1.13),Y.scale(.89),.08,VIOLET);
            }
            case "bandana" -> {
                b.frame(point(0,-2,0),X.scale(4.5),Z.scale(4.5),.5,DARK);
                b.box(point(0,-1.6,-4.55),4.1,1.25,.3,DARK);
                for(int i=-2;i<=2;i++) b.box(point(i*1.1,-1.6,-4.88),.28,.09,.04,SILVER);
                b.beam(point(4,-2,4),point(5,2,5),.45,.18,DARK);
            }
            case "kagune", "robot_tentacles" -> {
                boolean robot=id.equals("robot_tentacles");
                for(int s:new int[]{-1,1}) for(int i=0;i<3;i++) {
                    Vec3[] path={point(s*1.7,3,3),point(s*4,2+i*1.9,5.2),point(s*(7+i*.9),1+i*3.1,7.3),
                            point(s*(8.5+i),-1+i*4.9,9),point(s*(7+i*2),-4+i*5.2,9+i)};
                    segments(b,path,new double[]{.65,.53,.36,.18},robot?DARK:RED);
                    for(int j=1;j<4;j++) b.box(path[j],.55-j*.07,.55-j*.07,.55-j*.07,robot?SILVER:VIOLET);
                    if(robot) for(int q:new int[]{-1,1}) {
                        Vec3 p=path[4];
                        b.beam(p,p.add(q*.9,-.25,.6),.16,.16,SILVER);
                        b.beam(p.add(q*.9,-.25,.6),p.add(q*.45,-1,1),.12,.12,VIOLET);
                    }
                }
            }
            case "katana" -> {
                Vec3 bottom=point(-5.6,8,4.3), guard=point(5.2,-3.2,4.3), handle=point(8,-6,4.3);
                b.beam(bottom,guard,.45,.25,DARK);
                b.beam(guard,handle,.28,.28,SILVER);
                b.beam(guard.add(-.7,-.7,0),guard.add(.7,.7,0),.19,.48,GOLD);
                for(int i=0;i<5;i++) b.box(guard.lerp(handle,.15+i*.17),.31,.14,.32,VIOLET);
                b.beam(bottom,bottom.add(.6,-.6,0),.48,.29,GOLD);
            }
            case "hw_spider" -> {
                b.box(point(0,4.3,5.5),1.8,2.2,1.65,DARK);
                b.box(point(0,1.6,4.9),1.4,1.1,1.2,RED);
                for(int s:new int[]{-1,1}) {
                    b.box(point(s*.68,1.35,3.64),.27,.27,.09,GOLD);
                    for(int i=0;i<4;i++) {
                        Vec3 a=point(s*1.2,2.2+i,5), c=point(s*(5.2+i*.3),-1+i*2,5.8), d=point(s*(6.8+i*.3),3+i*2.7,3.6);
                        b.beam(a,c,.24,.24,DARK); b.beam(c,d,.17,.17,DARK);
                        b.box(c,.3,.3,.3,GOLD);
                    }
                }
            }
            case "hw_pumpkin" -> pumpkin(b);
            case "pet_death", "pet_zombie" -> pet(b,id.equals("pet_death"));
            case "cat_ears", "crown", "horns" -> {
                Wardrobe.Shape shape=switch(id) {
                    case "cat_ears" -> Wardrobe.Shape.EARS;
                    case "crown" -> Wardrobe.Shape.CROWN;
                    default -> Wardrobe.Shape.HORNS;
                };
                return item(new Wardrobe.Item(id,shape,id.equals("crown")?0xd6b970:0x282136,false,0));
            }
            default -> throw new IllegalArgumentException("Unknown cosmetic " + id);
        }
        return new Model(b.bake(),List.of());
    }

    private static void pumpkin(Builder b) {
        int orange=alpha(0xc77946,1);
        b.box(point(0,4.3,5),2.8,2.55,2.25,orange);
        b.box(point(0,4.3,5),2.15,2.9,1.85,orange);
        for(int s:new int[]{-1,1}) {
            b.box(point(s*2.9,4.3,5),.35,1.9,1.7,alpha(0xa75d38,1));
            b.box(point(s*1.15,3.7,7.29),.52,.44,.06,DARK);
            b.box(point(s*1.15,3.68,7.36),.23,.18,.015,GOLD);
            b.box(point(s*2,4.4,2.6),.3,2.3,.2,DARK);
        }
        b.box(point(0,5.2,7.29),1.25,.24,.06,DARK);
        b.box(point(0,5,7.36),.19,.2,.02,GOLD);
        b.beam(point(0,1.5,5),point(.4,.2,5.3),.34,.34,GREEN);
        b.box(point(1,.5,5.3),.65,.12,.4,GREEN);
        for(int i=0;i<3;i++) {
            Vec3 p=point(-1.4+i*1.3,1.15,5.5);
            b.box(p,.35,.65,.35,i%2==0?VIOLET:WHITE);
            b.box(p.add(0,-.8,0),.19,.16,.19,WHITE);
        }
    }

    private static void pet(Builder b,boolean reaper) {
        Vec3 c=point(-11,reaper?-5:8,1.25);
        int skin=reaper?DARK:GREEN;
        b.box(c,2.1,2.1,2.1,skin);
        b.box(c.add(0,4,.1),1.75,1.85,1.25,reaper?DARK:alpha(0x586e95,1));
        for(int s:new int[]{-1,1}) {
            b.box(c.add(s*.8,-.2,-2.13),.33,.3,.05,reaper?WHITE:DARK);
            b.box(c.add(s*.86,6.4,.2),.64,.9,.73,reaper?DARK:alpha(0x443954,1));
            b.beam(c.add(s*1.85,2.7,0),c.add(s*2.7,4.7,-.7),.48,.48,skin);
        }
        if(reaper) {
            b.box(c.add(0,.8,-2.13),.48,.14,.05,SILVER);
            for(int i=-1;i<=1;i++) b.box(c.add(i*1.12,6,.1),.5,.45+Math.abs(i)*.3,1.3,DARK);
            Vec3 staff=c.add(-3.7,3.4,0);
            b.box(staff,.16,4,.16,alpha(0x685548,1));
            b.beam(staff.add(0,-3.7,0),staff.add(2.9,-3.7,0),.17,.25,SILVER);
            b.beam(staff.add(2.9,-3.7,0),staff.add(3.8,-2.5,0),.14,.2,SILVER);
            Vec3 lamp=c.add(3.2,5,-.7);
            b.box(lamp,.52,.68,.52,GOLD);
            b.frame(lamp.add(0,-.8,0),X.scale(.46),Y.scale(.32),.1,DARK);
            for(int s:new int[]{-1,1}) b.box(lamp.add(s*.5,0,-.54),.08,.7,.08,DARK);
        } else {
            b.box(c.add(0,.85,-2.15),.5,.12,.04,DARK);
            // Square-edged skipping rope; Cosmetics supplies the pet's existing motion.
            b.frame(c.add(0,4,-.7),X.scale(3.65),Y.scale(4.65),.1,VIOLET);
            for(int s:new int[]{-1,1}) b.box(c.add(s*2.7,4.7,-.7),.2,.45,.2,GOLD);
        }
    }

    private static void segments(Builder b,Vec3[] path,double[] sizes,int color) {
        for(int i=0;i<path.length-1;i++) b.beam(path[i],path[i+1],sizes[i],sizes[i],color);
    }

    private static void gem(Builder b,Vec3 c,double x,double y,double z,int color) {
        b.box(c,x*.72,y,z,color);
        b.box(c,x,y*.63,z*.84,color);
        b.box(c.add(-x*.25,-y*.4,-z-.015),x*.22,y*.18,.025,WHITE);
    }

    public static List<Face> propeller() {
        var b=new Builder();
        b.box(point(0,-11.44,0),3.2,.12,.36,SILVER);
        b.box(point(0,-11.44,0),.36,.12,3.2,VIOLET);
        b.box(point(0,-11.5,0),.42,.24,.42,GOLD);
        return b.bake();
    }

    public static void star(Builder b,Vec3 center,double radius,double depth,int color,int trim) {
        // A pixel star: one central square, four stepped arms and four corner pixels.
        double u=radius/3;
        b.box(center,u,u,depth,color);
        for(int s:new int[]{-1,1}) {
            b.box(center.add(s*u*1.65,0,0),u*.65,u*.55,depth,color);
            b.box(center.add(0,s*u*1.65,0),u*.55,u*.65,depth,color);
            b.box(center.add(s*u*2.6,0,0),u*.3,u*.3,depth,trim);
            b.box(center.add(0,s*u*2.6,0),u*.3,u*.3,depth,trim);
        }
        b.box(center.add(0,0,-depth-.015),u*.4,u*.4,.02,trim);
    }

    public static void snowflake(Builder b,Vec3 center,double r,int color) {
        double u=r/4;
        b.box(center,r,u*.35,u*.3,color);
        b.box(center,u*.35,r,u*.3,color);
        for(int s:new int[]{-1,1}) for(int q:new int[]{-1,1}) {
            b.box(center.add(s*r*.6,q*u,0),u*.3,u,u*.3,color);
            b.box(center.add(s*u,q*r*.6,0),u,u*.3,u*.3,color);
        }
    }
}
