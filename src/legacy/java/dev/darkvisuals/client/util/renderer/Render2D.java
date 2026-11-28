package dev.darkvisuals.client.util.renderer;
import com.mojang.blaze3d.vertex.VertexFormat;

import dev.darkvisuals.client.render.builders.*;
import dev.darkvisuals.client.render.builders.states.*;
import dev.darkvisuals.client.render.renderers.impl.*;
import dev.darkvisuals.client.util.Wrapper;

import dev.darkvisuals.client.util.renderer.fonts.Instance;
import lombok.experimental.UtilityClass;
import java.awt.*;
import java.awt.image.BufferedImage;
import com.mojang.blaze3d.platform.NativeImage;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import net.minecraft.client.gui.GuiGraphics;
import dev.darkvisuals.compat.*;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

@UtilityClass
public class   Render2D implements Wrapper {

    private static final float[] NO_CUTS = {0f, 0f, 0f, 0f};

    private static final int GLASS_TINT_RGB = (200 << 16) | (215 << 8) | 230;

    private static float[] toArray(org.joml.Vector4f cutSizes) {
        if (cutSizes == null) return NO_CUTS;
        return new float[] {cutSizes.x, cutSizes.y, cutSizes.z, cutSizes.w};
    }

    public void drawGlass(PoseStack stack, float x, float y, float width, float height,
                          float alpha, float radius, int tintColor,
                          float distortion, float waveSize, float edgeLight, float shine) {
        float[] radii = {radius, radius, radius, radius};
        Builder.liquidGlass()
                .size(new SizeState(width, height))
                .radius(new QuadRadiusState(radii[0], radii[1], radii[2], radii[3]))
                .color(new QuadColorState(tintColor))
                .cutSizes(NO_CUTS)
                .distortion(distortion).waveSize(waveSize).edgeLight(edgeLight).shine(shine)
                .alpha(alpha)
                .build()
                .render(stack.last().pose(), x, y);
    }

    public void drawGlass(PoseStack stack, float x, float y, float width, float height,
                          float alpha, float radius, float distortion, float waveSize) {
        drawGlass(stack, x, y, width, height, alpha, radius, 0x0DFFFFFF, distortion, waveSize, 4f, 3f);
    }

    public void drawGlass(PoseStack stack, float x, float y, float width, float height,
                          float alpha, float topLeft, float topRight, float bottomRight, float bottomLeft,
                          int tintColor, float distortion, float waveSize, float edgeLight, float shine) {
        Builder.liquidGlass()
                .size(new SizeState(width, height))
                .radius(new QuadRadiusState(topLeft, topRight, bottomRight, bottomLeft))
                .color(new QuadColorState(tintColor))
                .cutSizes(NO_CUTS)
                .distortion(distortion).waveSize(waveSize).edgeLight(edgeLight).shine(shine)
                .alpha(alpha)
                .build()
                .render(stack.last().pose(), x, y);
    }

    public void drawGlass(PoseStack stack, float x, float y, float width, float height,
                          float alpha, float topLeft, float topRight, float bottomRight, float bottomLeft,
                          org.joml.Vector4f cutSizes, int tintColor,
                          float distortion, float waveSize, float edgeLight, float shine) {
        Builder.liquidGlass()
                .size(new SizeState(width, height))
                .radius(new QuadRadiusState(topLeft, topRight, bottomRight, bottomLeft))
                .color(new QuadColorState(tintColor))
                .cutSizes(toArray(cutSizes))
                .distortion(distortion).waveSize(waveSize).edgeLight(edgeLight).shine(shine)
                .alpha(alpha)
                .build()
                .render(stack.last().pose(), x, y);
    }

    public void drawGlass(PoseStack stack, float x1, float y1, float width1, float height1,
                          float x2, float y2, float width2, float height2,
                          float alpha, float radius, int tintColor,
                          float distortion, float waveSize, float edgeLight, float shine,
                          float mergeRadius) {
        float[] radii = {radius, radius, radius, radius};
        Builder.liquidGlass()
                .size(new SizeState(width1, height1))
                .radius(new QuadRadiusState(radii[0], radii[1], radii[2], radii[3]))
                .color(new QuadColorState(tintColor))
                .cutSizes(NO_CUTS)
                .distortion(distortion).waveSize(waveSize).edgeLight(edgeLight).shine(shine)
                .alpha(alpha)
                .secondBlob(x2, y2, width2, height2)
                .mergeRadius(mergeRadius)
                .merge(true)
                .build()
                .render(stack.last().pose(), x1, y1);
    }

    public void drawGlass(PoseStack stack, float x, float y, float width, float height,
                          float alpha, float radius, Color tintColor,
                          float distortion, float waveSize, float edgeLight, float shine) {
        drawGlass(stack, x, y, width, height, alpha, radius, tintColor.getRGB(),
                distortion, waveSize, edgeLight, shine);
    }

    public void drawGlass(PoseStack stack, float x, float y, float width, float height,
                          float alpha, float radius, Color tintColor, float blurRadius) {
        float[] radii = {radius, radius, radius, radius};
        Builder.liquidGlass()
                .size(new SizeState(width, height))
                .radius(new QuadRadiusState(radii[0], radii[1], radii[2], radii[3]))
                .color(new QuadColorState(tintColor.getRGB()))
                .cutSizes(NO_CUTS)
                .distortion(12f).waveSize(3f).edgeLight(4f).shine(3f)
                .blurRadius(blurRadius)
                .alpha(alpha)
                .build()
                .render(stack.last().pose(), x, y);
    }

    public void drawRoundedRect(PoseStack stack, float x, float y, float width, float height, float radius, Color color) {
        BuiltRectangle built = Builder.rectangle()
                .size(new SizeState(width, height))
                .radius(new QuadRadiusState(radius))
                .color(new QuadColorState(color))
                .build();
        built.render(stack.last().pose(), x, y);
    }

     public void drawRoundedRect(PoseStack stack, float x, float y, float width, float height,
                                 float topLeft, float topRight, float bottomRight, float bottomLeft, Color color) {
        BuiltRectangle built = Builder.rectangle()
                .size(new SizeState(width, height))
                .radius(new QuadRadiusState(topLeft, topRight, bottomRight, bottomLeft))
                .color(new QuadColorState(color))
                .build();
        built.render(stack.last().pose(), x, y);
    }

    public void drawRockstarRoundedRect(PoseStack stack, float x, float y, float width, float height, float radius, Color color) {
        RockstarBuiltRectangle built = Builder.rockstarRectangle()
                .size(new SizeState(width, height))
                .radius(new QuadRadiusState(radius))
                .color(new QuadColorState(color))
                .build();
        built.render(stack.last().pose(), x, y);
    }

    public void drawBlurredRect(PoseStack stack, float x, float y, float width, float height, float radius, float blurRadius, Color color) {

        int layers = 3;
        float baseAlpha = color.getAlpha();
        for (int i = 0; i < layers; i++) {
            float t = (i + 1) / (float) layers;
            float falloff = (1f - t);
            int a = Math.max(0, Math.min(255, (int) (baseAlpha * (0.6f * falloff + 0.2f))));
            float spread = Math.max(1f, Math.min(12f, blurRadius * 0.5f)) * (i + 1) * 0.5f;
            float rad = radius + i * 0.6f;
            drawRoundedRect(
                    stack,
                    x - spread,
                    y - spread,
                    width + spread * 2f,
                    height + spread * 2f,
                    rad,
                    new Color(color.getRed(), color.getGreen(), color.getBlue(), a)
            );
        }
    }

    public void drawRockstarBlurredRect(PoseStack stack, float x, float y, float width, float height, float radius, float blurRadius, Color color) {
        RockstarBuiltBlur built = Builder.rockstarBlur()
                .size(new SizeState(width, height))
                .radius(new QuadRadiusState(radius))
                .color(new QuadColorState(color))
                .build();
        built.render(stack.last().pose(), x, y);
        drawRockstarRoundedRect(
                stack,
                x,
                y,
                width,
                height,
                radius,
                new Color(color.getRed(), color.getGreen(), color.getBlue(), 60)
        );
    }

    public void drawShaderBlurRect(PoseStack stack, float x, float y, float width, float height, float radius, float blurRadius, Color color) {
        if (width <= 0 || height <= 0) return;
        try {
            BuiltBlur built = Builder.blur()
                    .size(new SizeState(width, height))
                    .radius(new QuadRadiusState(radius))
                    .blurRadius(blurRadius)
                    .color(new QuadColorState(color))
                    .build();
            built.render(stack.last().pose(), x, y);
        } catch (Throwable t) {
            drawBlurredRect(stack, x, y, width, height, radius, blurRadius, color);
        }
    }

     public void drawLiquidGlass(PoseStack stack, float x, float y, float width, float height, float radius, float fade) {
        Color tint = dev.darkvisuals.client.managers.ThemeManager.getInstance().getThemeColor();
        drawLiquidGlass(stack, x, y, width, height, radius, fade, tint);
    }

    public void drawLiquidGlass(PoseStack stack, float x, float y, float width, float height, float radius, float fade, Color tint) {
        int tr = tint.getRed(), tg = tint.getGreen(), tb = tint.getBlue();
        try {
            drawGlass(stack, x, y, width, height, fade, radius, (clampAlpha(35 * fade) << 24) | (tint.getRGB() & 0x00FFFFFF), 8f, 3f, 3.5f, 2.5f);
        } catch (Throwable t) {
            if (!dev.darkvisuals.modules.impl.utility.Optimization.isHudFastBackground()) {
                drawBlurredRect(stack, x, y, width, height, radius, 14f, new Color(tr, tg, tb, clampAlpha(60 * fade)));
            }

            drawRoundedRect(stack, x, y, width, height, radius, new Color(tr, tg, tb, clampAlpha(75 * fade)));

            drawGradientRect(stack, x, y + radius * 0.5f, width, height - radius,
                    new Color(tr, tg, tb, clampAlpha(28 * fade)),
                    new Color(Math.max(0, tr - 25), Math.max(0, tg - 25), Math.max(0, tb - 25), clampAlpha(65 * fade)),
                    false);

            drawBorder(stack, x, y, width, height, radius, 0f, 1f, new Color(tr, tg, tb, clampAlpha(110 * fade)));
        }
    }

     public void drawHudBackground(PoseStack stack, float x, float y,
                                  float width, float height, float radius, float fade) {
        if (dev.darkvisuals.client.ui.hud.HudStyle.isLiquidGlass()) {
            drawGlass(stack, x, y, width, height, fade, radius,
                    glassTint(0.24f * fade), 8f, 3f, 3.5f, 2.5f);
            return;
        }
        if (dev.darkvisuals.client.ui.hud.HudStyle.isGlowing()) {
            Color accent = dev.darkvisuals.client.managers.ThemeManager
                    .getInstance().getCurrentTheme().getAccentColor();

            drawGlowOutline(stack, x, y, width, height, radius,
                    new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), clampAlpha(110 * fade)),
                    clampAlpha(95 * fade),
                    Math.min(9f, Math.max(5f, radius + 3f)));

            drawLiquidGlass(stack, x, y, width, height, radius, fade);
        } else {

            drawBlurredRect(stack, x, y, width, height, radius, 6f,
                    new Color(0, 0, 0, clampAlpha(120 * fade)));
            drawRoundedRect(stack, x, y, width, height, radius,
                    new Color(0x0D, 0x0D, 0x0D, clampAlpha(217 * fade)));
            drawBorder(stack, x, y, width, height, radius, 0f, 1f,
                    new Color(255, 255, 255, clampAlpha(16 * fade)));
        }
    }

     public void drawHudText(PoseStack stack, Instance font, String text, float x, float y, Color color) {
        if (dev.darkvisuals.client.ui.hud.HudStyle.isGlowing() || dev.darkvisuals.client.ui.hud.HudStyle.isLiquidGlass()) {
            drawFont(stack, font, text, x + 0.5f, y + 0.5f,
                    new Color(0, 0, 0, Math.min(90, color.getAlpha())));
        }
        drawFont(stack, font, text, x, y, color);
    }

     public void drawHudPill(PoseStack stack, float x, float y, float w, float h, float radius, float fade) {
        if (dev.darkvisuals.client.ui.hud.HudStyle.isLiquidGlass()) {
            try {
                drawGlass(stack, x, y, w, h, fade, radius, glassTint(0.20f * fade), 5f, 2.5f, 2.8f, 2.0f);
                return;
            } catch (Throwable ignored) {}
        }
        if (dev.darkvisuals.client.ui.hud.HudStyle.isGlowing()) {
            drawRoundedRect(stack, x, y, w, h, radius, new Color(255, 255, 255, clampAlpha(20 * fade)));
            drawBorder(stack, x, y, w, h, radius, 0f, 1f, new Color(255, 255, 255, clampAlpha(50 * fade)));
        } else {
            drawRoundedRect(stack, x, y, w, h, radius, new Color(0, 0, 0, clampAlpha(90 * fade)));
        }
    }

     public void drawHudBarTrack(PoseStack stack, float x, float y, float w, float h, float radius, float fade) {
        if (dev.darkvisuals.client.ui.hud.HudStyle.isGlowing()) {
            drawRoundedRect(stack, x, y, w, h, radius, new Color(255, 255, 255, clampAlpha(40 * fade)));
        } else {
            drawRoundedRect(stack, x, y, w, h, radius, new Color(0, 0, 0, clampAlpha(110 * fade)));
        }
    }

    private int clampAlpha(float value) {
        return Math.max(0, Math.min(255, (int) value));
    }

    private static final int COLOR_CACHE_SIZE = 256;
    private static final Color[] COLOR_CACHE = new Color[COLOR_CACHE_SIZE];

    static {
        COLOR_CACHE[0] = new Color(0, true);
        COLOR_CACHE[1] = new Color(0xFFFFFFFF, true);
        COLOR_CACHE[2] = new Color(0xFF000000, true);
    }

    public static Color cachedColor(int argb) {
        int slot = (argb >>> 24) == 0 ? 0 : 1 + ((argb & 0x00FFFFFF) % (COLOR_CACHE_SIZE - 1));
        Color c = COLOR_CACHE[slot];
        if (c != null && c.getRGB() == argb) return c;
        c = new Color(argb, true);
        COLOR_CACHE[slot] = c;
        return c;
    }

    private int glassTint(float alpha01) {
        return (clampAlpha(alpha01 * 255f) << 24) | GLASS_TINT_RGB;
    }

    public void drawBorder(PoseStack stack, float x, float y, float width, float height, float radius, float internalSmoothness, float externalSmoothness, Color color) {

        BuiltBorder built = Builder.border()
                .size(new SizeState(width, height))
                .radius(new QuadRadiusState(radius))
                .smoothness(internalSmoothness, externalSmoothness)
                .color(new QuadColorState(color))
                .build();
        built.render(stack.last().pose(), x, y);
    }
    public void drawRoundedRect2(PoseStack stack, float x, float y, float width, float height, float radius1, float radius2, float radius3, float radius4, Color color) {
        BuiltRectangle built = Builder.rectangle()
                .size(new SizeState(width, height))
                .radius(new QuadRadiusState(radius1, radius2, radius3, radius4))
                .color(new QuadColorState(color))
                .build();
        built.render(stack.last().pose(), x, y);
    }

    public void drawStyledRect(PoseStack stack, float x, float y, float width, float height, float radius, Color color, int blurAlpha) {
        drawBlurredRect(stack, x, y, width, height, radius, 10f, new Color(255, 255, 255, blurAlpha));
        drawRoundedRect(stack, x, y, width, height, radius, color);
    }

    public void drawRect(PoseStack stack, float x, float y, float width, float height, Color color) {
        BuiltRectangle built = Builder.rectangle()
                .size(new SizeState(width, height))
                .radius(new QuadRadiusState(0))
                .color(new QuadColorState(color))
                .build();
        built.render(stack.last().pose(), x, y);
    }

    public void drawGradientRect(PoseStack stack, float x, float y, float width, float height, Color start, Color end, boolean horizontal) {
        QuadColorState quad;
        if (horizontal) {

            quad = new QuadColorState(start, end, end, start);
        } else {

            quad = new QuadColorState(start, start, end, end);
        }

        BuiltRectangle built = Builder.rectangle()
                .size(new SizeState(width, height))
                .radius(new QuadRadiusState(0))
                .color(quad)
                .build();
        built.render(stack.last().pose(), x, y);
    }

    public void drawFont(PoseStack stack, Instance instance, String text, float x, float y, Color color) {
        BuiltText built = Builder.text()
                .size(instance.size())
                .font(instance.font())
                .text(text)
                .thickness(0.05f)
                .color(color)
                .build();
        built.render(stack.last().pose(), x, y);
    }

    public void drawTexture(PoseStack stack, float x, float y, float width, float height, float radius, Identifier texture, Color color) {
        drawTexture(stack, x, y, width, height, radius, mc.getTextureManager().getTexture(texture), color);
    }

    public void drawTexture(PoseStack stack, float x, float y, float width, float height, float radius, AbstractTexture texture, Color color) {
        BuiltTexture built = Builder.texture()
                .size(new SizeState(width, height))
                .radius(new QuadRadiusState(radius))
                .texture(1f, 1f, 1f, 1f, texture)
                .color(new QuadColorState(color))
                .build();
        built.render(stack.last().pose(), x, y);
    }

    public void drawTexture(PoseStack stack, float x, float y, float width, float height, float radius, float u, float v, float textWidth, float texHeight, Identifier texture, Color color) {
        BuiltTexture built = Builder.texture()
                .size(new SizeState(width, height))
                .radius(new QuadRadiusState(radius))
                .texture(u, v, textWidth, texHeight, mc.getTextureManager().getTexture(texture))
                .color(new QuadColorState(color))
                .build();
        built.render(stack.last().pose(), x, y);
    }

    public void startScissor(GuiGraphics context, float x, float y, float width, float height) {
        context.enableScissor((int) x, (int) y, (int) (x + width), (int) (y + height));
    }

    public void stopScissor(GuiGraphics context) {
        context.disableScissor();
    }

    public AbstractTexture convert(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        NativeImage img = new NativeImage(width, height, false);
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) img.setPixel(x, y, image.getRGB(x, y));

        return new DynamicTexture(() -> "Dark Iridium migrated texture", img);
    }
    public void drawLine(PoseStack stack,
                         float x1, float y1,
                         float x2, float y2,
                         float width,
                         Color color) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float length = (float) Math.sqrt(dx * dx + dy * dy);

        if (length <= 0.5f) return;

        float angle = (float) Math.atan2(dy, dx);

        BuiltRectangle built = Builder.rectangle()
                .size(new SizeState(length, width))
                .radius(new QuadRadiusState(0))
                .color(new QuadColorState(color))
                .build();

        stack.pushPose();
        stack.translate(x1, y1, 0);
        stack.mulPose(com.mojang.math.Axis.ZP.rotation(angle));
        built.render(stack.last().pose(), 0, -width / 2f);
        stack.popPose();
    }

    public void drawGlow(PoseStack stack, float x, float y, float width, float height, float radius, Color color, float intensity, int layers) {
        float step = intensity / layers;
        float blurStep = radius / layers;

        for (int i = 0; i < layers; i++) {
            float alpha = step * (i + 1);
            float layerRadius = radius + blurStep * i;
            float offset = i * 2;

            drawBlurredRect(
                    stack,
                    x - offset,
                    y - offset,
                    width + offset * 2,
                    height + offset * 2,
                    layerRadius,
                    layerRadius,
                    new Color(color.getRed(), color.getGreen(), color.getBlue(), (int) alpha)
            );
        }
    }

    public void drawTextGlow(PoseStack stack, float x, float y, float width, float height, float radius, Color color, int glowAlpha, int layers) {
        for (int i = layers; i > 0; i--) {
            float factor = i / (float) layers;
            float offset = i * 1.5f;
            int alpha = (int) (glowAlpha * factor);
            drawBlurredRect(
                    stack,
                    x - offset,
                    y - offset,
                    width + offset * 2,
                    height + offset * 2,
                    radius + offset / 2f,
                    radius + offset / 2f,
                    new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha)
            );
        }
    }

    public void drawGlowOutline(PoseStack stack, float x, float y, float width, float height, float radius, Color glowColor, int intensity, float glowRadius) {
        drawBorder(
                stack,
                x - glowRadius,
                y - glowRadius,
                width + glowRadius * 2,
                height + glowRadius * 2,
                radius + glowRadius,
                1f,
                glowRadius,
                new Color(glowColor.getRed(), glowColor.getGreen(), glowColor.getBlue(), intensity)
        );
    }

     public void drawCornerOutline(PoseStack stack, float x, float y, float width, float height, float cornerSize, Color color) {
        float thickness = 2f;

        drawRect(stack, x, y, cornerSize, thickness, color);
        drawRect(stack, x, y, thickness, cornerSize, color);

        drawRect(stack, x + width - cornerSize, y, cornerSize, thickness, color);
        drawRect(stack, x + width - thickness, y, thickness, cornerSize, color);

        drawRect(stack, x, y + height - thickness, cornerSize, thickness, color);
        drawRect(stack, x, y + height - cornerSize, thickness, cornerSize, color);

        drawRect(stack, x + width - cornerSize, y + height - thickness, cornerSize, thickness, color);
        drawRect(stack, x + width - thickness, y + height - cornerSize, thickness, cornerSize, color);
    }

     public void drawRoundedCorner(PoseStack stack, float x, float y, float width, float height,
                                  float cornerSize, Color cornerColor, float thickness) {

        if (cornerColor.getAlpha() <= 0) return;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(cornerColor.getRed() / 255f, cornerColor.getGreen() / 255f,
                cornerColor.getBlue() / 255f, cornerColor.getAlpha() / 255f);

        org.joml.Matrix4f matrix = stack.last().pose();

        drawCornerElement(matrix, x, y, cornerSize, thickness, true, true);
        drawCornerElement(matrix, x + width - cornerSize, y, cornerSize, thickness, false, true);
        drawCornerElement(matrix, x, y + height - cornerSize, cornerSize, thickness, true, false);
        drawCornerElement(matrix, x + width - cornerSize, y + height - cornerSize, cornerSize, thickness, false, false);

        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
    }

     private void drawCornerElement(org.joml.Matrix4f matrix, float x, float y, float size, float thickness,
                                   boolean left, boolean top) {

        float hX = left ? x : x + size - thickness;
        float hY = top ? y : y + size - thickness;
        float hWidth = left ? size : thickness;
        float hHeight = thickness;

        drawQuad(matrix, hX, hY, hWidth, hHeight);

        float vX = left ? x : x + size - thickness;
        float vY = top ? y : y + size - thickness;
        float vWidth = thickness;
        float vHeight = left ? thickness : size;

        drawQuad(matrix, vX, vY, vWidth, vHeight);
    }

     private void drawQuad(org.joml.Matrix4f matrix, float x, float y, float width, float height) {
        BufferBuilder bufferBuilder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        bufferBuilder.addVertex(matrix, x, y, 0).setColor(1f, 1f, 1f, 1f);
        bufferBuilder.addVertex(matrix, x + width, y, 0).setColor(1f, 1f, 1f, 1f);
        bufferBuilder.addVertex(matrix, x + width, y + height, 0).setColor(1f, 1f, 1f, 1f);
        bufferBuilder.addVertex(matrix, x, y + height, 0).setColor(1f, 1f, 1f, 1f);

        BufferRenderer.drawWithGlobalProgram(bufferBuilder.build());
    }

     public void drawRoundedCorner(PoseStack stack, float x, float y, float width, float height,
                                  float cornerSize, Color cornerColor) {
        drawRoundedCorner(stack, x, y, width, height, cornerSize, cornerColor, 2f);
    }
}
