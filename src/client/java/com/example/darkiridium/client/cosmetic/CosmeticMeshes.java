package com.example.darkiridium.client.cosmetic;

import com.example.darkiridium.client.render.SceneMesh;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.example.darkiridium.client.render.SceneMesh.*;

/** Models are authored in player model units, with separate opaque and glass surfaces. */
public final class CosmeticMeshes {
    public record Model(List<Face> solid, List<Face> glass) {}
    private static final Vec3 X = point(1, 0, 0), Y = UP, Z = point(0, 0, 1);
    private static final int INK_COLOR = alpha(INK, 1), CREAM_COLOR = alpha(CREAM, 1);
    private static final int TRIM = alpha(GRAY, 1);

    private CosmeticMeshes() {}

    public static Model item(Wardrobe.Item item) {
        var body = new Builder();
        var glass = new Builder();
        int color = alpha(item.rgb(), 1);
        int trim = item.seasonal() ? CREAM_COLOR : TRIM;
        boolean alternate = item.variation() % 2 != 0;
        switch (item.shape()) {
            case BAND -> {
                loop(body, point(0,-7.1,0), X.scale(5.2), Z.scale(5.1), .29, color);
                for (int i = -1; i <= 1; i++) {
                    Vec3 jewel = point(i*2.6,-7.15,-5.23 + Math.abs(i)*.57);
                    if (item.seasonal()) snowflake(body, jewel, i == 0 ? .9 : .59, trim);
                    else body.oval(jewel, i == 0 ? .64 : .35, i == 0 ? .49 : .25, .24, 10, trim);
                }
            }
            case ANTENNA -> {
                double s = alternate ? 1 : -1;
                body.oval(point(s*.85,-8.4,0), 1.65,.58,1.55,16,INK_COLOR);
                taper(body,color, .34,.29,.19,.11, point(s*.8,-8.5,0),point(s*1.15,-10,0),
                        point(s*1.75,-11.65,.18),point(s*2.25,-12.65,.34));
                body.oval(point(s*2.25,-12.7,.34), .66,.69,.65,14,trim);
                loop(body, point(s*2.25,-12.7,.34), X.scale(.81), Z.scale(.81), .095, color);
            }
            case VISOR -> eyewear(body, glass, color, alternate ? .6 : .46, true);
            case MONO -> {
                Vec3 center = point(2,-4.15,-4.77);
                loop(body, center,X.scale(1.48),Y.scale(1.4),.19,color);
                if (alternate) loop(body,center.add(0,0,-.34),X.scale(1.29),Y.scale(1.23),.092,trim);
                glass.oval(center, 1.33,1.26,.19,18,alpha(item.rgb(),.42));
                taper(body,trim,.12, .105, .08, .052, center.add(1.25,.56,0),point(3.75,-2.9,-4.62),
                        point(3.9,-1.85,-4.49),point(3.66,-.98,-4.35));
            }
            case CROWN -> {
                loop(body,point(0,-8.46,0),X.scale(4.42),Z.scale(4.27),.34,color);
                for (int i = 0; i < 7; i++) {
                    double a = TAU*i/7 - Math.PI/2;
                    Vec3 foot = polar(4.35,a).add(0,-8.57,0);
                    Vec3 tip = polar(4.74,a).add(0,-10.26-(i==0?.95:.24*Math.cos(i)),0);
                    leaf(body,foot,tip,Math.abs(i)==0?.65:.51,.28,color,trim);
                    if (i==0 || alternate) body.oval(tip, .27,.3,.25,10,trim);
                }
            }
            case CAP -> cap(body, color, trim, false);
            case EARS -> {
                for (int s : new int[]{-1,1}) {
                    Vec3 base = point(s*2.86,-8.08,-1.15), tip = point(s*4.04,-11.36,-1.6);
                    leaf(body,base,tip,1.14,.64,color,INK_COLOR);
                    leaf(body,base.add(0,-.4,-.51),tip.add(-s*.14,.37,-.37),.69,.24,trim,color);
                }
            }
            case HORNS, ANTLERS -> horns(body, color, trim, item.shape() == Wardrobe.Shape.ANTLERS);
            case HALO -> {
                Vec3 center = point(0,-12.05,0);
                loop(body,center,point(4.28,.35,0),point(0,.45,4.15),.19,color);
                loop(body,center.add(0,.28,0),X.scale(3.92),Z.scale(3.84),.065,trim);
                for (int i = 0; i < 3; i++) {
                    Vec3 stone = center.add(polar(4.32,-Math.PI/2 + i*TAU/3));
                    body.oval(stone, .31,.24,.31,10,trim);
                }
            }
            case PACK, GIFT -> pack(body,color,trim,item.shape() == Wardrobe.Shape.GIFT,item.id().equals("cell"));
            case WINGS -> wings(body, color, trim, item.id().equals("wings-moth") ? 1 : 0);
            case SCARF -> {
                loop(body,point(0,.39,0),X.scale(4.45),Z.scale(2.58),.58,color);
                loop(body,point(0,.98,0),X.scale(4.28),Z.scale(2.44),.21,trim);
                leaf(body,point(2,.6,-2.43),point(2.5,5.38,-3.61),.87,.26,color,trim);
                leaf(body,point(1.58,.66,-2.37),point(.91,3.88,-3.2),.78,.21,color,trim);
                for (int i = -1; i<=1; i++) body.cord(List.of(point(2.42+i*.23,4.78,-3.39),
                        point(2.55+i*.23,5.64,-3.63)),.052,trim);
            }
            case SANTA -> {
                loop(body,point(0,-8.53,0),X.scale(4.35),Z.scale(4.31),.63,trim);
                taper(body,color,3.86,3.38,2.47,1.54,.79,.38, point(0,-8.72,0),point(.06,-9.86,0),
                        point(.45,-11.35,.02),point(1.16,-12.67,-.04),point(2.29,-13.26,-.12),point(3.53,-12.91,-.29));
                body.oval(point(3.62,-12.64,-.34), .85,.86,.83,16,trim);
            }
            case TOP -> {
                body.oval(point(0,-8.56,0), 5.54,.35,5.46,24,color);
                taper(body,color,3.33,3.46,3.69,3.48, .07,point(0,-8.6,0),point(0,-9.18,0),
                        point(0,-12.15,0),point(0,-12.39,0),point(0,-12.48,0));
                loop(body,point(0,-9.36,0),X.scale(3.46),Z.scale(3.46),.23,trim);
            }
            case TREE -> {
                body.oval(point(0,-8.5,0), 1,.45,1,14,INK_COLOR);
                for (int layer = 0; layer < 3; layer++) {
                    double y = -8.82 - layer*1.32;
                    taper(body,alpha(mix(item.rgb(),INK, .16-layer*.06),1), 3.35-layer*.87, 3.12-layer*.84, .19,
                            point(0,y,0),point(0,y-.34,0),point(0,y-2.65,0));
                    for (int j=0;j<4;j++) {
                        Vec3 p = polar(2.46-layer*.64,j*TAU/4+layer*.53).add(0,y-.54,0);
                        body.oval(p,.22,.23,.22,8,j==0 ? trim : alpha(ORANGE,1));
                    }
                }
                star(body, point(0,-14,0), .94, .32, trim, alpha(ORANGE,1));
            }
            case STAR -> {
                loop(body,point(0,-8.5,0),X.scale(4.39),Z.scale(4.29),.16,INK_COLOR);
                body.cord(List.of(point(0,-8.65,-.25),point(0,-10,-.25)),.19,trim);
                star(body,point(0,-11.12,-.27),2.75,.68,color,trim);
            }
        }
        return new Model(body.bake(), glass.bake());
    }

    public static Model glasses() {
        var frame = new Builder();
        var glass = new Builder();
        eyewear(frame,glass,alpha(ORANGE,1),.26,false);
        return new Model(frame.bake(),glass.bake());
    }

    private static void eyewear(Builder frame, Builder glass, int color, double opacity, boolean visor) {
        double rx = visor ? 2.09 : 1.69, ry = visor ? 1.29 : 1.15;
        for (int s : new int[]{-1,1}) {
            Vec3 center = point(s*2.02,-4.29,-4.94);
            loop(frame,center,point(rx,0,s*.21),Y.scale(ry),visor ? .23 : .14,color);
            glass.oval(center,rx*.93,ry*.92,.27,20,alpha(visor ? color : BLUE,opacity));
            taper(frame,INK_COLOR,.17,.15,.12,.086,point(s*4.01,-4.51,-4.74),point(s*4.32,-4.55,-3.58),
                    point(s*4.39,-4.5,1.85),point(s*4.26,-3.95,3.03));
        }
        frame.cord(List.of(point(-.55,-4.28,-4.98),point(-.27,-4.59,-5.11),point(.27,-4.59,-5.11),
                point(.55,-4.28,-4.98)),.14,color);
    }

    private static void cap(Builder b, int color, int trim, boolean conical) {
        if (conical) {
            taper(b,color,6.48,5.76,3.8,.8,.12,point(0,-8.1,0),point(0,-8.39,0),point(0,-9.36,0),
                    point(0,-10.45,0),point(0,-10.63,0));
            loop(b,point(0,-8.13,0),X.scale(6.44),Z.scale(6.44),.115,trim);
            return;
        }
        taper(b,color,4.64,4.7,4.33,2.85,.29,point(0,-7.4,0),point(0,-8.14,0),point(0,-9.65,0),
                point(0,-10.52,0),point(0,-10.88,0));
        loop(b,point(0,-7.55,0),X.scale(4.63),Z.scale(4.62),.13,trim);
        b.oval(point(0,-7.57,-4.42), 3.57,.31,2.96,24,color);
        b.oval(point(0,-8.71,-4.38), .54,.35,.15,12,trim);
    }

    private static void horns(Builder b, int color, int trim, boolean branches) {
        for (int s : new int[]{-1,1}) {
            Vec3 p = point(s*2.75,-8.12,0), shoulder = point(s*3.52,-10.25,.42),
                    bend = point(s*4.48,-11.46,.61), tip = point(s*(branches?5.72:4.81),-13.44,branches?.68:-.24);
            taper(b,color,.85,.71,.55,.31,.04,p,point(s*3.12,-9.19,.18),shoulder,bend,tip);
            if (branches) {
                taper(b,trim,.46,.28,.05,shoulder,point(s*2.96,-11.5,.55),point(s*2.83,-12.65,.2));
                taper(b,color,.35,.19,.035,bend,point(s*5.69,-11.82,.68),point(s*6.43,-12.89,.38));
            } else loop(b,point(s*3.05,-8.79,.15),X.scale(.75),Z.scale(.73),.1,trim);
        }
    }

    private static void pack(Builder b,int color,int trim,boolean gift,boolean battery) {
        Vec3 center = point(0,4.18,3.71);
        b.oval(center,3.25,3.64,gift?2.56:2.26,24,color);
        if (gift) {
            loop(b,center,X.scale(3.29),Y.scale(3.71),.17,trim);
            loop(b,center,Y.scale(3.72),Z.scale(2.59),.26,trim);
            b.oval(center.add(0,-3.5,.75),.52,.35,.47,14,trim);
            for (int s : new int[]{-1,1}) {
                loop(b,center.add(s*.86,-3.56,.85),point(1.06,-s*.42,0),Z.scale(.59),.18,trim);
            }
        } else {
            b.oval(center.add(0,.37,1.64),2.35,1.58,.78,18,battery?INK_COLOR:trim);
            loop(b,center.add(0,.38,2.27),X.scale(1.82),Y.scale(.89),.106,battery?trim:color);
            if (battery) b.oval(center.add(0,.36,2.38),.66,.81,.17,14,alpha(SAGE,1));
            else b.oval(center.add(0,-3.07,.05),1.16,.46,.82,12,trim);
        }
    }

    private static void wings(Builder b,int color,int trim,int kind) {
        for (int s : new int[]{-1,1}) {
            Vec3 root = point(s*1.3,2.8,2.9);
            if (kind == 0 || kind == 3) {
                for (int i=0;i<6;i++) {
                    Vec3 lead = root.add(s*(.4+i*.31),i*.57,i*.16);
                    Vec3 end = point(s*(12.7-i*1.12),-3.4+i*2.06,5.7+i*.45);
                    leaf(b,lead,end,.96-i*.066,.3,i%3==0?trim:color,color);
                    b.cord(List.of(lead.lerp(end,.18).add(0,0,-.24),lead.lerp(end,.73).add(0,0,-.25)),.07,trim);
                }
            } else {
                double span = kind == 4 ? 14.5 : 13.1;
                Vec3 upper = point(s*span,kind==2?-7.1:-4,6.8), outer = point(s*(span-.86),3.64,7.9),
                        lower = point(s*7.2,10.4,6.4);
                leaf(b,root,upper,3.53,.55,color,trim);
                leaf(b,root,outer,3.32,.5,alpha(mix(color,INK,.16),1),color);
                leaf(b,root,lower,3.3,.48,color,trim);
                for (Vec3 to : List.of(upper,outer,lower)) {
                    taper(b,trim,.21,.15,.07, root.add(0,0,.68),root.lerp(to,.46).add(0,.18,.75),to.lerp(root,.09).add(0,0,.47));
                }
            }
        }
    }

    public static Model legacy(String id) {
        var b = new Builder();
        int clay = alpha(ORANGE,1), blue = alpha(BLUE,1), sage = alpha(SAGE,1), dark = alpha(mix(INK,GRAY,.3),1);
        switch (id) {
            case "nimbus" -> {
                for(int i=0;i<2;i++) b.loop(point(0,-11.75+i*.52,0),point(5.8,i*.8-.4,0),point(0,.66,5.6),
                        i==0?.19:.075,32,i==0?clay:CREAM_COLOR);
                bodyBeads(b,point(0,-11.8,0),5.79,clay);
            }
            case "w1" -> wings(b,clay,CREAM_COLOR,1);
            case "w2" -> wings(b,blue,CREAM_COLOR,4);
            case "black" -> wings(b,dark,TRIM,2);
            case "hw_bone_wings" -> wings(b,CREAM_COLOR,clay,3);
            case "cap" -> {
                cap(b,clay,CREAM_COLOR,false);
                b.cord(List.of(point(0,-10.5,0),point(0,-11.45,0)),.17,TRIM);
            }
            case "china" -> cap(b,sage,CREAM_COLOR,true);
            case "nike" -> {
                cap(b,dark,TRIM,false);
                taper(b,CREAM_COLOR,.07,.13,.134,.045, point(-.98,-8.69,-4.41),point(-.54,-8.31,-4.51),
                        point(.23,-8.48,-4.52),point(1.42,-9,-4.32));
            }
            case "morty" -> {
                loop(b,point(0,-4.33,0),X.scale(4.53),Z.scale(4.51),.14,INK_COLOR);
                b.oval(point(-2,-4.27,-4.57),1.55,1.25,.41,20,dark);
                loop(b,point(-2,-4.27,-4.88),X.scale(1.16),Y.scale(.98),.083,clay);
            }
            case "bandana" -> {
                loop(b,point(0,-2.22,0),X.scale(4.62),Z.scale(4.52),.59, dark);
                leaf(b,point(-3.94,-2.24,-4.21),point(3.94,-2.29,-4.24),1.19,.47,dark,TRIM);
                leaf(b,point(3.7,-1.86,3.7),point(5.8,2.66,6),.68,.25,dark,TRIM);
            }
            case "kagune", "robot_tentacles" -> {
                boolean robot = id.equals("robot_tentacles");
                int color = robot ? dark : clay;
                for (int s : new int[]{-1,1}) for (int i=0;i<3;i++) {
                    Vec3 end = point(s*(7+i*2.03),-4+i*5.2,8+i);
                    var path = List.of(point(s*1.7,3,3),point(s*3.95,2+i*1.86,5.25),
                            point(s*(7.1+i*.86),1+i*3.1,7.36),point(s*(8.5+i*1.01),-1+i*4.9,8.95),end);
                    b.tube(path,new double[]{.72,.66,.52,.4,.10},14,color,false);
                    if (robot) {
                        for(int j=1;j<4;j++) b.oval(path.get(j),.68,.68,.68,10,TRIM);
                        for(int f : new int[]{-1,1}) taper(b,blue,.31,.22,.04,end,end.add(f*.8,0,.35),end.add(f*.5,-.63,.83));
                    }
                }
            }
            case "katana" -> {
                taper(b,dark,.34,.48,.51,.15,point(-5.57,8,4),point(-3.38,5,4.38),point(2.7,-.68,4.44),point(5.43,-3.37,4.42));
                b.cord(List.of(point(4.95,-2.92,4.42),point(8,-5.87,4.44)),.26,TRIM);
                b.oval(point(5.27,-3.2,4.45),.74,.26,.7,16,clay);
            }
            case "hw_spider" -> {
                b.oval(point(0,4.05,5.8),1.8,2.15,1.8,20,dark);
                b.oval(point(0,1.69,4.98),1.35,1.23,1.23,16,clay);
                for (int s : new int[]{-1,1}) for (int j=0;j<4;j++) taper(b,dark,.38,.29,.23,.07,
                        point(s*1.12,2.2+j*.94,5),point(s*(5.21+j*.33),j*2.06-1,5.8),
                        point(s*(6.2+j*.34),1+j*2.73,5.06),point(s*(7.05+j*.32),3+j*2.91,3.67));
            }
            case "hw_pumpkin" -> {
                for(int i=0;i<9;i++) b.oval(point(0,4.35,4.91).add(polar(1.44,i*TAU/9)),1.63,2.78,1.55,16,clay);
                taper(b,sage,.39,.37,.15,point(0,1.62,4.91),point(.26,.51,4.97),point(.62,.05,5.28));
                for(int s : new int[]{-1,1}) leaf(b,point(s*.52,3.35,7.65),point(s*1.64,4.07,7.58),.28,.21,CREAM_COLOR,dark);
                b.cord(List.of(point(-1.23,4.65,7.55),point(-.6,5.18,7.78),point(.58,5.18,7.78),point(1.27,4.54,7.56)),.155,CREAM_COLOR);
            }
            case "pet_death", "pet_zombie" -> {
                boolean ghost = id.equals("pet_death");
                double y = ghost ? -5 : 8;
                Vec3 c = point(-11,y,1.25);
                b.oval(c,2.29,2.44,2.05,18,ghost?dark:sage);
                b.oval(c.add(0,3.97,.39), 2.18,2.87,1.71,18,ghost?dark:blue);
                for(int s : new int[]{-1,1}) {
                    b.oval(c.add(s*.8,-.15,-1.9),.32,.37,.25,12,ghost?CREAM_COLOR:dark);
                    b.oval(c.add(s*1.03,6.3,.25),.71,.72,.94,12,dark);
                }
                if(ghost) loop(b,c.add(-3.3,4,0),X.scale(.96),Y.scale(1.21),.17,clay);
                else loop(b,c.add(0,4,0),X.scale(3.81),Y.scale(4.67),.105,clay);
            }
            case "cat_ears", "crown", "horns" -> {
                Wardrobe.Shape shape = switch(id) {
                    case "cat_ears" -> Wardrobe.Shape.EARS;
                    case "crown" -> Wardrobe.Shape.CROWN;
                    default -> Wardrobe.Shape.HORNS;
                };
                return item(new Wardrobe.Item(id,shape,id.equals("horns") ? INK : ORANGE,false,0));
            }
            default -> throw new IllegalArgumentException("Unknown cosmetic " + id);
        }
        return new Model(b.bake(),List.of());
    }

    private static void bodyBeads(Builder b,Vec3 center,double r,int color) {
        for(int i=0;i<4;i++) b.oval(center.add(polar(r,TAU*i/4)),.38,.31,.38,12,color);
    }

    public static List<Face> propeller() {
        var b = new Builder();
        for(int s : new int[]{-1,1})
            leaf(b,point(0,-11.44,0),point(s*3.21,-11.46,s*.41),.48,.17,TRIM,CREAM_COLOR);
        b.oval(point(0,-11.44,0),.39,.24,.39,12,alpha(ORANGE,1));
        return b.bake();
    }

    private static void loop(Builder b, Vec3 c, Vec3 x, Vec3 y, double w, int color) {
        b.loop(c,x,y,w,28,color);
    }

    private static void taper(Builder b,int color,double a,double d,double e,Vec3... path) {
        b.tube(List.of(path),new double[]{a,d,e},20,color,false);
    }
    private static void taper(Builder b,int color,double a,double d,double e,double f,Vec3... path) {
        b.tube(List.of(path),new double[]{a,d,e,f},20,color,false);
    }
    private static void taper(Builder b,int color,double a,double d,double e,double f,double g,Vec3... path) {
        b.tube(List.of(path),new double[]{a,d,e,f,g},20,color,false);
    }
    private static void taper(Builder b,int color,double a,double d,double e,double f,double g,double h,Vec3... path) {
        b.tube(List.of(path),new double[]{a,d,e,f,g,h},24,color,false);
    }

    private static void leaf(Builder b, Vec3 start, Vec3 tip, double width, double depth, int color, int trim) {
        Vec3 span = tip.subtract(start);
        Vec3 across = span.cross(Math.abs(span.normalize().dot(Z)) > .92 ? Y : Z).normalize();
        Vec3 normal = across.cross(span).normalize();
        Vec3 mid = start.lerp(tip,.46);
        Vec3 ridge = mid.add(normal.scale(depth));
        Vec3 back = mid.subtract(normal.scale(depth*.62));
        List<Vec3> outline = new ArrayList<>();
        outline.add(start);
        for (int side : new int[]{1,-1}) {
            for(int i=1;i<6;i++){
                double t = (side==1?i:6-i)/6d;
                outline.add(start.lerp(tip,t).add(across.scale(side * width * Math.pow(Math.sin(Math.PI*t),.91))));
            }
            if(side==1) outline.add(tip);
        }
        for(int i=0;i<outline.size();i++){
            Vec3 a=outline.get(i), c=outline.get((i+1)%outline.size());
            b.triangle(ridge,a,c,color);
            b.triangle(back,c,a,trim);
        }
    }

    public static void star(Builder b, Vec3 center, double radius, double depth, int color, int trim) {
        Vec3 previous = null;
        for (int i=0;i<=10;i++) {
            double a = i*Math.PI/5-Math.PI/2, r = radius*(i%2==0?1:.46);
            Vec3 next = center.add(Math.cos(a)*r,Math.sin(a)*r,0);
            if (previous != null) {
                b.triangle(center.add(0,0,-depth),next,previous,i%2==0?color:trim);
                b.triangle(center.add(0,0,depth),previous,next,i%2==0?color:trim);
            }
            previous = next;
        }
    }

    public static void snowflake(Builder b, Vec3 center, double r, int color) {
        for (int i=0;i<6;i++) {
            double a=i*TAU/6;
            Vec3 arm=point(Math.cos(a),Math.sin(a),0);
            Vec3 fork=point(-arm.y,arm.x,0);
            b.cord(List.of(center,center.add(arm.scale(r))),r*.062,color);
            for(int s : new int[]{-1,1}) b.cord(List.of(center.add(arm.scale(r*.56)),
                    center.add(arm.scale(r*.82)).add(fork.scale(s*r*.2))),r*.045,color);
        }
    }
}
