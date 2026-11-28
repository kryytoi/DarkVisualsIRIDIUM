package com.example.darkiridium.client.ui;

/** Clock-driven motion also keeps hit testing in the same coordinates as the window. */
public final class ClickGuiMotion {
    private static final long DURATION = 220_000_000L;
    private long start = -1;
    private boolean closing;
    private float closeFrom;
    public static float ease(float value) { float t=Math.clamp(value,0,1); return t*t*(3-2*t); }
    public float value(long now) {
        if(start<0) start=now;
        float progress=ease((now-start)/(float)DURATION);
        return closing ? closeFrom*(1-progress) : progress;
    }
    public void close(long now) { if(!closing) { closeFrom=value(now); closing=true; start=now; } }
    public boolean closing() { return closing; }
    public boolean finished(long now) { return closing && now-start>=DURATION; }
    public static float contentOpacity(float progress) {
        return progress<.5f ? 1-ease(progress*2) : ease(progress*2-1);
    }
}
