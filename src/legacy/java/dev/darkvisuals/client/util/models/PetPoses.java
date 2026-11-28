package dev.darkvisuals.client.util.models;

/** Shared animation math. The cord endpoints always remain attached to the hands. */
public final class PetPoses {
    public static final float ZOMBIE_X = -0.94f;
    public static final float REAPER_X = -0.82f;
    public static final float HAND_X = 0.29f;
    public static final float HAND_Y = 0.46f;
    public static final float HAND_Z = 0.08f;
    private static final float ROPE_RADIUS = 0.60f;

    private PetPoses() {}

    public record Point(float x, float y, float z) {}

    public static float jump(float phase) {
        float lift = Math.max(0, (float) Math.cos(phase));
        return lift * lift * 0.20f;
    }

    public static Point ropePoint(float progress, float phase) {
        float t = Math.max(0, Math.min(1, progress));
        float angle = t * (float) Math.PI;
        float radius = (float) Math.sin(angle) * ROPE_RADIUS;
        if (t == 0 || t == 1) radius = 0;
        return new Point((float) Math.cos(angle) * HAND_X,
                HAND_Y - radius * (float) Math.cos(phase),
                HAND_Z + radius * (float) Math.sin(phase));
    }
}
