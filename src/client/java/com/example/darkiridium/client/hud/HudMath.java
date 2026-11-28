package com.example.darkiridium.client.hud;

import java.util.Locale;

public final class HudMath {
    private HudMath() {}
    public static boolean nearby(double distanceSquared) { return Double.isFinite(distanceSquared) && distanceSquared<=2500 && distanceSquared>=0; }
    public static int durability(int maximum,int damage) { return maximum<=0?100:(int)Math.round(Math.clamp((maximum-damage)/(double)maximum,0,1)*100); }
    public static String time(long seconds) {
        if(seconds<0) return "—";
        return String.format(Locale.ROOT,"%d:%02d",seconds/60,seconds%60);
    }
    /** Zero points forward, positive angles point right, in screen coordinates. */
    public static double bearing(double dx,double dz,float yaw) {
        return Math.atan2(-dx,dz)-Math.toRadians(yaw);
    }
    public static double normalized(double pixel,double total,double size) { return Math.clamp(pixel/Math.max(1,total-size),0,1); }
    public static double snap(double pixel, int viewport, int size, boolean free) {
        double max = Math.max(4, viewport - size - 4);
        double clamped = Math.clamp(pixel, 4, max);
        if (free) return clamped;
        double center = (viewport - size) / 2.0;
        if (center >= 4 && Math.abs(clamped - center) <= 5) return center;
        return Math.clamp(Math.round(clamped / 8) * 8.0, 4, max);
    }
}
