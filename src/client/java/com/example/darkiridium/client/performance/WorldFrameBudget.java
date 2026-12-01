package com.example.darkiridium.client.performance;

/** A short frame-rate history scoped to the current client level. Only touched on the client thread. */
public final class WorldFrameBudget {
    private static final long WINDOW = 3_000_000_000L;
    private Object world;
    private long start;
    private int frames;
    private int trend;
    private int pressure;

    public boolean setWorld(Object level) {
        if (world == level) return false;
        world = level;
        pressure = 0;
        pause();
        return true;
    }

    public void pause() {
        frames = 0;
        trend = 0;
    }

    public int pressure() { return pressure; }

    public void frame(Object level, long now, int targetFps) {
        if (level == null || world != level) return;
        if (frames++ == 0) {
            start = now;
            return;
        }
        long elapsed = now - start;
        if (elapsed < WINDOW) return;
        double fps = (frames - 1) * 1_000_000_000.0 / elapsed;
        if (fps < targetFps * .84) trend = Math.min(0, trend) - 1;
        else if (fps >= targetFps * .96) trend = Math.max(0, trend) + 1;
        else trend = 0;

        if (Math.abs(trend) >= 2) {
            pressure = Math.clamp(pressure - Integer.signum(trend), 0, 2);
            trend = 0;
        }
        start = now;
        frames = 1;
    }
}
