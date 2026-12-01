package com.example.darkiridium.client.ui;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.mixin.FontAccessor;
import com.example.darkiridium.client.render.SceneMesh;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.font.glyphs.EffectGlyph;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

public final class IridiumUi {
    public static final int TEXT = 0xFF000000 | SceneMesh.CREAM;
    public static final int SECONDARY = 0xFF000000 | SceneMesh.PAPER;
    public static final int MUTED = 0xFF000000 | SceneMesh.GRAY;
    public static final int PRIMARY = 0xFF000000 | SceneMesh.ORANGE;
    public static final int ON_PRIMARY = 0xFF000000 | SceneMesh.INK;
    public static final int ACCENT = PRIMARY;
    public static final int FOCUS = 0xFF000000 | SceneMesh.BLUE;
    public static final int SURFACE = blend(ON_PRIMARY,TEXT,.04f);
    public static final int SURFACE_HIGH = blend(ON_PRIMARY,TEXT,.10f);
    public static final int OUTLINE = blend(ON_PRIMARY,MUTED,.42f);
    public static final int ERROR = PRIMARY;
    public enum Face { REGULAR, BOLD, DISPLAY, MENU_BODY, MENU_HEADING;
        FontDescription font() {
            var typography = UiTypography.active();
            return switch (this) {
                case MENU_BODY -> (typography == UiTypography.EDITORIAL ? UiTypography.SANS : typography).fontFor(REGULAR);
                case MENU_HEADING -> typography.fontFor(BOLD);
                default -> typography.fontFor(this);
            };
        }
    }
    private static final Identifier LOGO = Darkiridium.id("textures/gui/logo.png");
    private static final Identifier MENU_LOGO = Darkiridium.id("textures/gui/menu_logo.png");
    private static Font inputFont;
    private static final Map<Face, GlyphSource> SOURCES = new EnumMap<>(Face.class);
    private static final Map<Face, Map<String, TextBounds>> METRICS = new EnumMap<>(Face.class);

    public record TextBounds(float left, float top, float width, float height) {}

    private IridiumUi() {}

    public static Component text(String value) {
        return Component.literal(value).withStyle(style -> style.withFont(Face.REGULAR.font()));
    }

    public static Component tr(String key, Object... args) {
        return Component.translatable(key, args).withStyle(style -> style.withFont(Face.REGULAR.font()));
    }

    public static Component styled(Component component) {
        return styled(component, Face.REGULAR);
    }

    public static Component styled(Component component, Face face) {
        return component.copy().withStyle(style -> style.withFont(face.font()).withBold(false));
    }

    /** EditBox also measures plain strings, so its glyph provider must use the UI font. */
    public static Font inputFont() {
        if (inputFont == null) {
            inputFont = new Font(new Font.Provider() {
                @Override
                public GlyphSource glyphs(FontDescription description) { return provider().glyphs(Face.REGULAR.font()); }

                @Override
                public EffectGlyph effect() { return provider().effect(); }
            });
        }
        return inputFont;
    }

    private static Font.Provider provider() {
        return ((FontAccessor) Minecraft.getInstance().font).darkiridium$getProvider();
    }

    /** Glyph ink includes TTF bearings; the vanilla line height does not. */
    public static TextBounds bounds(Component component) {
        return bounds(component, Face.REGULAR);
    }

    public static TextBounds bounds(Component component, Face face) {
        GlyphSource source = provider().glyphs(face.font());
        var cache = METRICS.computeIfAbsent(face, f -> new HashMap<>());
        if (SOURCES.put(face, source) != source) cache.clear();
        Component value = styled(component, face);
        String key = value.getString();
        TextBounds cached = cache.get(key);
        if (cached != null) return cached;
        float[] extent = {Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
                Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, 0};
        value.getVisualOrderText().accept((index, style, codepoint) -> {
            var glyph = source.getGlyph(codepoint);
            var ink = glyph.createGlyph(extent[4], 0, TEXT, 0, style, 0, 0);
            if (ink != null && !Character.isWhitespace(codepoint)) {
                extent[0] = Math.min(extent[0], ink.left());
                extent[1] = Math.min(extent[1], ink.top());
                extent[2] = Math.max(extent[2], ink.right());
                extent[3] = Math.max(extent[3], ink.bottom());
            }
            extent[4] += glyph.info().getAdvance(style.isBold());
            return true;
        });
        TextBounds result = Float.isFinite(extent[0])
                ? new TextBounds(extent[0], extent[1], extent[2] - extent[0], extent[3] - extent[1])
                : new TextBounds(0, 0, extent[4], 9);
        if (cache.size() >= 256) cache.clear();
        cache.put(key, result);
        return result;
    }

    public static void background(GuiGraphics graphics, int width, int height) {
        graphics.fill(0, 0, width, height, ON_PRIMARY);
    }

    public static void surface(GuiGraphics graphics, int x, int y, int width, int height, int color) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Darkiridium.id("surface"), x, y, width, height, color);
    }

    public static void outline(GuiGraphics graphics, int x, int y, int width, int height, int color) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Darkiridium.id("outline"), x, y, width, height, color);
    }

    public static void logo(GuiGraphics graphics, int x, int y, int size) {
        logo(graphics, x, y, size, TEXT);
    }

    public static void logo(GuiGraphics graphics, int x, int y, int size, int color) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, LOGO, x, y, 0, 0,
                size, size, 320, 320, 320, 320, color);
    }

    static void menuLogo(GuiGraphics graphics, int x, int y, int size, int color) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, MENU_LOGO, x, y, 0, 0,
                size, size, 320, 320, 320, 320, color);
    }

    public static void icon(GuiGraphics graphics, String icon, int x, int y, int size, int color) {
        if ("glasses".equals(icon)) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, Darkiridium.id("textures/gui/clickgui/glasses.png"),
                    x, y, 0, 0, size, size, 192, 192, 192, 192, color);
            return;
        }
        graphics.blit(RenderPipelines.GUI_TEXTURED, Darkiridium.id("textures/gui/icons/" + icon + ".png"),
                x, y, 0, 0, size, size, 128, 128, 128, 128, color);
    }

    public static void label(GuiGraphics graphics, Component text, float x, float y, float scale, int color) {
        label(graphics, text, x, y, scale, color, Face.REGULAR);
    }

    public static void label(GuiGraphics graphics, Component text, float x, float y, float scale, int color, Face face) {
        if ((color >>> 24) == 0) return;
        TextBounds ink = bounds(text, face);
        graphics.pose().pushMatrix();
        graphics.pose().translate(x - ink.left() * scale, y - ink.top() * scale);
        graphics.pose().scale(scale, scale);
        graphics.drawString(Minecraft.getInstance().font, styled(text, face), 0, 0, color, false);
        graphics.pose().popMatrix();
    }

    static void shimmerLabel(GuiGraphics graphics, String prefix, String shimmer, float x, float y, float scale,
                             int baseColor, CrystalPalette palette, float phase, float alpha, Face face) {
        if (alpha <= 0) return;
        TextBounds ink = bounds(text(prefix + shimmer), face);
        var font = Minecraft.getInstance().font;
        graphics.pose().pushMatrix();
        graphics.pose().translate(x - ink.left() * scale, y - ink.top() * scale);
        graphics.pose().scale(scale, scale);
        float cursor = 0;
        if (!prefix.isEmpty()) {
            graphics.drawString(font, styled(text(prefix), face), 0, 0, opacity(baseColor, alpha), false);
            for (int i = 0; i < prefix.length();) {
                int cp = prefix.codePointAt(i);
                cursor += advance(cp, face);
                i += Character.charCount(cp);
            }
        }
        int bright = blend(palette.highlight(), baseColor, .38f);
        int index = 0;
        for (int i = 0; i < shimmer.length();) {
            int cp = shimmer.codePointAt(i);
            String glyph = new String(Character.toChars(cp));
            float wave = .5f + .5f * (float) Math.sin(phase * 2.4f - index * .55f);
            int tone = blend(palette.body(), palette.highlight(), .35f + .65f * wave);
            int color = opacity(blend(tone, bright, wave * wave), alpha);
            graphics.drawString(font, styled(text(glyph), face), Math.round(cursor), 0, color, false);
            cursor += advance(cp, face);
            i += Character.charCount(cp);
            index++;
        }
        graphics.pose().popMatrix();
    }

    public static void centered(GuiGraphics graphics, Component text, float x, float y, float scale, int color) {
        label(graphics, text, x - bounds(text).width() * scale / 2f, y, scale, color);
    }

    public static float advance(int codePoint, Face face) {
        return provider().glyphs(face.font()).getGlyph(codePoint).info().getAdvance(false);
    }

    public static int blend(int start, int end, float amount) {
        int red = Math.round((start >> 16 & 255) * (1 - amount) + (end >> 16 & 255) * amount);
        int green = Math.round((start >> 8 & 255) * (1 - amount) + (end >> 8 & 255) * amount);
        int blue = Math.round((start & 255) * (1 - amount) + (end & 255) * amount);
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }

    public static int opacity(int color, float alpha) {
        return Math.round((color >>> 24) * Math.clamp(alpha, 0f, 1f)) << 24 | color & 0x00FFFFFF;
    }
}
