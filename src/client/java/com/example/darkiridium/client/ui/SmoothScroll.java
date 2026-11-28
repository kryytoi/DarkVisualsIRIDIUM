package com.example.darkiridium.client.ui;

public final class SmoothScroll {
    private double position;
    private double target;
    private double limit;
    private long previousFrame;

    public void resize(double content, double viewport) {
        limit = Math.max(0, content - viewport);
        position = Math.clamp(position, 0, limit);
        target = Math.clamp(target, 0, limit);
    }

    public void move(double distance) { target = Math.clamp(target + distance, 0, limit); }
    public void reset() { position = target = 0; }
    public double position() { return position; }
    public double limit() { return limit; }

    public float update() {
        long now = System.nanoTime();
        double dt = previousFrame == 0 ? 1 / 60.0 : Math.clamp((now - previousFrame) * 1e-9, 0, .05);
        previousFrame = now;
        position += (target - position) * -Math.expm1(-20 * dt);
        if (Math.abs(target - position) < .025) position = target;
        return (float) position;
    }

    public void reveal(double top, double bottom, double viewport) {
        if (top < position) target = position = Math.clamp(top, 0, limit);
        else if (bottom > position + viewport) target = position = Math.clamp(bottom - viewport, 0, limit);
    }
}
