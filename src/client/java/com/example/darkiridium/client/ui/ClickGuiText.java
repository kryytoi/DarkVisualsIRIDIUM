package com.example.darkiridium.client.ui;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.mixin.FontAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.font.glyphs.EffectGlyph;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/** ClickGUI text aligned to the actual glyph bearings. */
final class ClickGuiText {
    enum Face {
        REGULAR, MEDIUM, SEMIBOLD, MONO;
        private final FontDescription original = new FontDescription.Resource(Darkiridium.id("clickgui_" + name().toLowerCase(java.util.Locale.ROOT)));
        FontDescription font() {
            if (this == MONO || UiTypography.active() == UiTypography.CLASSIC) return original;
            return (this == SEMIBOLD ? IridiumUi.Face.BOLD : IridiumUi.Face.REGULAR).font();
        }
    }
    private static final Map<Face, GlyphSource> SOURCES = new EnumMap<>(Face.class);
    private static final Map<Face, Map<String, IridiumUi.TextBounds>> CACHE = new EnumMap<>(Face.class);
    private static Font inputFont;
    private ClickGuiText() {}
    private static Font.Provider provider() { return ((FontAccessor) Minecraft.getInstance().font).darkiridium$getProvider(); }
    static Component styled(Component value, Face face) {
        return value.copy().withStyle(style -> style.withFont(face.font()).withBold(false));
    }
    static Font inputFont() {
        if (inputFont == null) inputFont = new Font(new Font.Provider() {
            @Override public GlyphSource glyphs(FontDescription description) { return provider().glyphs(Face.REGULAR.font()); }
            @Override public EffectGlyph effect() { return provider().effect(); }
        });
        return inputFont;
    }
    static IridiumUi.TextBounds bounds(Component component, Face face) {
        GlyphSource source = provider().glyphs(face.font());
        var cache = CACHE.computeIfAbsent(face, ignored -> new HashMap<>());
        if (SOURCES.put(face, source) != source) cache.clear();
        Component value = styled(component, face);
        var previous = cache.get(value.getString());
        if (previous != null) return previous;
        float[] extent = {Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, 0};
        value.getVisualOrderText().accept((index, style, codepoint) -> {
            var glyph = source.getGlyph(codepoint);
            var ink = glyph.createGlyph(extent[4], 0, IridiumUi.TEXT, 0, style, 0, 0);
            if (ink != null && !Character.isWhitespace(codepoint)) {
                extent[0] = Math.min(extent[0], ink.left()); extent[1] = Math.min(extent[1], ink.top());
                extent[2] = Math.max(extent[2], ink.right()); extent[3] = Math.max(extent[3], ink.bottom());
            }
            extent[4] += glyph.info().getAdvance(false); return true;
        });
        var result = Float.isFinite(extent[0]) ? new IridiumUi.TextBounds(extent[0], extent[1], extent[2]-extent[0], extent[3]-extent[1])
                : new IridiumUi.TextBounds(0, 0, extent[4], 9);
        if (cache.size() >= 256) cache.clear();
        cache.put(value.getString(), result); return result;
    }
    static void label(GuiGraphics graphics, Component value, float x, float y, float fontSize, Face face, int color) {
        color=ClickGuiDrawing.color(color);
        var ink = bounds(value, face); float scale = fontSize / 11;
        graphics.pose().pushMatrix();
        graphics.pose().translate(x - ink.left() * scale, y - ink.top() * scale);
        graphics.pose().scale(scale, scale);
        graphics.drawString(Minecraft.getInstance().font, styled(value, face), 0, 0, color, false);
        graphics.pose().popMatrix();
    }
    static float width(Component value, float fontSize, Face face) { return bounds(value, face).width() * fontSize / 11; }
    /** Align a label's capital line; descenders must not move neighboring labels upward. */
    static void inLine(GuiGraphics graphics, Component value, float x, float top, float height,
                       float fontSize, Face face, int color) {
        var capitals = bounds(Component.literal("H"), face);
        var ink = bounds(value, face);
        float scale = fontSize / 11;
        float y = top + (height - capitals.height() * scale) / 2 + (ink.top() - capitals.top()) * scale;
        label(graphics, value, x, y, fontSize, face, color);
    }
    static float advance(Component value, float fontSize, Face face) {
        GlyphSource source = provider().glyphs(face.font()); float[] width = {0};
        styled(value, face).getVisualOrderText().accept((index, style, codepoint) -> {
            width[0] += source.getGlyph(codepoint).info().getAdvance(false); return true;
        });
        return width[0] * fontSize / 11;
    }
    static void centered(GuiGraphics graphics, Component value, float x, float y, float fontSize, Face face, int color) {
        label(graphics, value, x - width(value, fontSize, face) / 2, y, fontSize, face, color);
    }
}
