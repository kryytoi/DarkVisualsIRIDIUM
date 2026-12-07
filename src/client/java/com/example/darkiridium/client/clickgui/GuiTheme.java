package com.example.darkiridium.client.clickgui;

import com.example.darkiridium.client.ui.IridiumUi;

import java.util.List;
import java.util.UUID;

public record GuiTheme(String id, String name, int background, int surface, int text, int secondary, int accent) {
    public static final List<GuiTheme> BUILTINS = List.of(
            new GuiTheme("iridium", "Iridium", IridiumUi.ON_PRIMARY, IridiumUi.SURFACE, IridiumUi.TEXT, IridiumUi.MUTED, IridiumUi.ACCENT),
            new GuiTheme("frost", "Frost", 0xFF0F171D, 0xFF1D2B35, 0xFFE9F3F8, 0xFFA3B6C2, 0xFF83D9F5),
            new GuiTheme("christmas", "Merry Christmas", 0xFF101622, 0xFF1B2436, 0xFFF2F6FF, 0xFFB0C0D8, 0xFFF5C76B),
            new GuiTheme("paper", "Paper", 0xFFF1F1F4, 0xFFDEDEE5, 0xFF19191F, 0xFF53535D, 0xFF6731AD));

    public GuiTheme {
        if (id == null || !id.matches("[a-z0-9-]{1,64}") || name == null || name.isBlank() || name.length() > 32) {
            throw new IllegalArgumentException("Invalid theme");
        }
        background |= 0xFF000000; surface |= 0xFF000000; text |= 0xFF000000;
        secondary |= 0xFF000000; accent |= 0xFF000000;
    }

    public boolean builtin() { return BUILTINS.stream().anyMatch(theme -> theme.id.equals(id)); }
    public int outline() { return blend(surface, text, 0.12f); }
    public int frameOutline() { return outline(); }
    public int selection() { return blend(surface, accent, 0.18f); }
    public int hint() { return secondary; }
    public int keySurface() { return blend(background, surface, 0.7f); }
    public int keyText() { return text; }

    public static GuiTheme custom(String name, String accentHex, String backgroundHex) {
        int background = parseColor(backgroundHex), accent = parseColor(accentHex);
        boolean light = ((background >> 16 & 255) * 0.2126 + (background >> 8 & 255) * 0.7152
                + (background & 255) * 0.0722) > 150;
        int target = light ? 0xFF000000 : 0xFFFFFFFF;
        return new GuiTheme("custom-" + UUID.randomUUID(), name.strip(), background,
                blend(background, target, 0.08f), light ? 0xFF19191F : 0xFFEDEDF0,
                blend(background, target, light ? 0.65f : 0.62f), accent);
    }

    public static int parseColor(String value) {
        if (value == null || !value.matches("#?[0-9a-fA-F]{6}")) throw new IllegalArgumentException("Expected #RRGGBB");
        return 0xFF000000 | Integer.parseInt(value.replace("#", ""), 16);
    }

    public static String toHex(int rgb) {
        return String.format(java.util.Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }

    public static int hsbToRgb(float hue, float saturation, float brightness) {
        float h = ((hue % 360f) + 360f) % 360f / 60f;
        float s = Math.clamp(saturation, 0f, 1f);
        float v = Math.clamp(brightness, 0f, 1f);
        int sector = (int) Math.floor(h) % 6;
        float f = h - (int) Math.floor(h);
        float p = v * (1f - s);
        float q = v * (1f - f * s);
        float t = v * (1f - (1f - f) * s);
        float r, g, b;
        switch (sector) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return 0xFF000000
                | (Math.round(r * 255f) << 16)
                | (Math.round(g * 255f) << 8)
                | Math.round(b * 255f);
    }

    public static float[] rgbToHsb(int rgb) {
        float r = ((rgb >> 16) & 255) / 255f;
        float g = ((rgb >> 8) & 255) / 255f;
        float b = (rgb & 255) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float delta = max - min;
        float hue = 0f;
        if (delta > 1e-5f) {
            if (max == r) hue = 60f * (((g - b) / delta) % 6f);
            else if (max == g) hue = 60f * (((b - r) / delta) + 2f);
            else hue = 60f * (((r - g) / delta) + 4f);
            if (hue < 0f) hue += 360f;
        }
        float sat = max <= 1e-5f ? 0f : delta / max;
        return new float[]{hue, sat, max};
    }

    public static int blend(int a, int b, float t) {
        int result = 0xFF000000;
        for (int shift : new int[]{16, 8, 0}) {
            result |= Math.round((a >> shift & 255) * (1 - t) + (b >> shift & 255) * t) << shift;
        }
        return result;
    }
}
