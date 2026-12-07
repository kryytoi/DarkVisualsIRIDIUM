package dev.darkvisuals.modules.impl.render;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Pure animation and swept-box math, shared by the set pieces and their tests. */
final class KillMotion {
    static final int MAX_EFFECTS = 12;
    static final double STEP = .05;

    private KillMotion() {}

    static double phase(double t,double start,double end) {
        return Math.clamp((t-start)/(end-start),0,1);
    }

    static double smooth(double t) {
        t=Math.clamp(t,0,1);
        return t*t*(3-2*t);
    }

    static double envelope(double t,double in,double out) {
        return smooth(phase(t,0,in))*(1-smooth(phase(t,out,1)));
    }

    /** Collision distances are measured before moving the box on each axis. */
    static double clip(AABB moving,AABB obstacle,double delta,int axis) {
        double[] lo={moving.minX,moving.minY,moving.minZ}, hi={moving.maxX,moving.maxY,moving.maxZ};
        double[] a={obstacle.minX,obstacle.minY,obstacle.minZ}, b={obstacle.maxX,obstacle.maxY,obstacle.maxZ};
        for(int i=0;i<3;i++) if(i!=axis && (hi[i]<=a[i]+1e-7 || lo[i]>=b[i]-1e-7)) return delta;
        if(delta>0 && hi[axis]<=a[axis]+1e-7) return Math.min(delta,Math.max(0,a[axis]-hi[axis]));
        if(delta<0 && lo[axis]>=b[axis]-1e-7) return Math.max(delta,Math.min(0,b[axis]-lo[axis]));
        return delta;
    }

    static Vec3 gravity(Vec3 velocity,double dt) {
        return velocity.add(0,-9.8*dt,0);
    }
}
