package dev.darkvisuals.client.util.renderer;

import java.awt.image.BufferedImage;

/** High-contrast glint colours and a rendering-only activation flag. No Minecraft bootstrap needed. */
public final class GlintPalette {
    private static volatile boolean active;

    private GlintPalette() {}

    public static boolean isActive() { return active; }
    public static void setActive(boolean value) { active = value; }

    public static float maxLuminance(BufferedImage image) {
        float maximum = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int pixel = image.getRGB(x, y);
                if ((pixel >>> 24) != 0) maximum = Math.max(maximum, luminance(pixel));
            }
        }
        return Math.max(0.0001f, maximum);
    }

    public static int tintPixel(int source, int tint, float maximum) {
        int alpha = source >>> 24;
        float luma = luminance(source);
        if (alpha == 0 || luma <= 0) return 0;
        float pattern = Math.max(0, Math.min(1, luma / Math.max(0.0001f, maximum)));
        // Bright peaks with a visible base sheen, while retaining animated texture detail.
        float brightness = 0.18f + 0.82f * (float) Math.sqrt(pattern);
        float r = ((tint >>> 16) & 255) / 255f;
        float g = ((tint >>> 8) & 255) / 255f;
        float b = (tint & 255) / 255f;
        float peak = Math.max(r, Math.max(g, b));
        if (peak <= 0.0001f) { r = g = b = 0.65f; }
        else { r /= peak; g /= peak; b /= peak; }
        float highlight = 0.08f * pattern;
        int red = channel((r * (1 - highlight) + highlight) * brightness);
        int green = channel((g * (1 - highlight) + highlight) * brightness);
        int blue = channel((b * (1 - highlight) + highlight) * brightness);
        return (alpha << 24) | (red << 16) | (green << 8) | blue;
    }

    private static float luminance(int color) {
        return (((color >>> 16) & 255) * 299 + ((color >>> 8) & 255) * 587 + (color & 255) * 114) / 255000f;
    }
    private static int channel(float value) { return Math.max(0, Math.min(255, Math.round(value * 255))); }
}
