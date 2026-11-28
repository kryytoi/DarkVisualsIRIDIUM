package com.example.darkiridium.client.cosmetic;

/** Only extraction of the preview's own render state sees this flag. */
public final class GlassesPreview {
    private static boolean extracting;
    private static float alpha=1;
    private GlassesPreview() {}
    public static boolean extracting() { return extracting; }
    public static float alpha() { return alpha; }
    public static void extract(float opacity,Runnable draw) {
        boolean previous=extracting; float previousAlpha=alpha; extracting=true; alpha=opacity;
        try { draw.run(); } finally { extracting=previous; alpha=previousAlpha; }
    }
}
