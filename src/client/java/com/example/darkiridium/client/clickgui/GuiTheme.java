package com.example.darkiridium.client.clickgui;

import com.example.darkiridium.client.ui.IridiumUi;

import java.util.List;
import java.util.UUID;

public record GuiTheme(String id, String name, int background, int surface, int text, int secondary, int accent) {
    public static final List<GuiTheme> BUILTINS = List.of(
            new GuiTheme("iridium", "Iridium", IridiumUi.ON_PRIMARY, IridiumUi.SURFACE, IridiumUi.TEXT, IridiumUi.MUTED, IridiumUi.ACCENT),
            new GuiTheme("frost", "Frost", 0xFF0F171D, 0xFF1D2B35, 0xFFE9F3F8, 0xFFA3B6C2, 0xFF83D9F5),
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

    public static int blend(int a, int b, float t) {
        int result = 0xFF000000;
        for (int shift : new int[]{16, 8, 0}) {
            result |= Math.round((a >> shift & 255) * (1 - t) + (b >> shift & 255) * t) << shift;
        }
        return result;
    }
}
