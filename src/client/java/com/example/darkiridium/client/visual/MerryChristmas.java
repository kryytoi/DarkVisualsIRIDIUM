package com.example.darkiridium.client.visual;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.feature.BaseFeature;
import com.example.darkiridium.client.feature.FeatureSetting;
import com.example.darkiridium.client.ui.GuiMesh;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

/**
 * Festive New Year & Christmas mode for the Main Menu and ClickGUI.
 */
public final class MerryChristmas extends BaseFeature {
    private static final MerryChristmas INSTANCE = new MerryChristmas();
    private static final Identifier BG_RESOURCE = Darkiridium.id("textures/gui/christmas_menu_bg.jpg");
    private static final Identifier BG_TEXTURE = Darkiridium.id("christmas_menu_bg_dynamic");
    private static final int[] GARLAND_COLORS = {0xFFF5C76B, 0xFFF28CA8, 0xFF83D9F5, 0xFF9AC5A7};

    private final FeatureSetting menuBackground = setting(FeatureSetting.bool("menu_background", "darkiridium.christmas.menu_background", true));
    private final FeatureSetting snowfall = setting(FeatureSetting.bool("snowfall", "darkiridium.christmas.snowfall", true));
    private final FeatureSetting garland = setting(FeatureSetting.bool("garland", "darkiridium.christmas.garland", true));

    private static boolean textureAttempted;
    private static boolean textureReady;
    private static int imageWidth = 1;
    private static int imageHeight = 1;

    private MerryChristmas() {
        super("merry-christmas", Category.VISUALS, false);
    }

    public static void register() {
        ClickGuiManager.get().register(INSTANCE);
    }

    public static boolean isActive() {
        return INSTANCE.isEnabled();
    }

    public static void toggleFromMenu() {
        try {
            ClickGuiManager.get().toggle(INSTANCE);
        } catch (IOException failure) {
            Darkiridium.LOGGER.warn("Could not toggle Merry Christmas mode", failure);
        }
    }

    public static boolean drawMainMenuBackground(GuiGraphics g, int width, int height, float alpha) {
        if (!INSTANCE.isEnabled() || !INSTANCE.menuBackground.bool()) return false;
        if (!ensureTexture()) return false;

        float screenAspect = width / (float) Math.max(1, height);
        float imgAspect = imageWidth / (float) Math.max(1, imageHeight);
        int drawW;
        int drawH;
        if (screenAspect > imgAspect) {
            drawW = width;
            drawH = Math.max(height, Math.round(width / imgAspect));
        } else {
            drawH = height;
            drawW = Math.max(width, Math.round(height * imgAspect));
        }
        int drawX = (width - drawW) / 2;
        int drawY = (height - drawH) / 2;

        g.blit(RenderPipelines.GUI_TEXTURED, BG_TEXTURE, drawX, drawY, 0, 0, drawW, drawH, drawW, drawH);

        // Subtle dark-violet scrim so left-aligned menu typography stays crisp and readable.
        int scrimAlpha = Math.round(0x88 * Math.clamp(alpha, 0f, 1f));
        int topColor = (scrimAlpha << 24) | 0x121019;
        int bottomColor = (Math.round(0xAA * Math.clamp(alpha, 0f, 1f)) << 24) | 0x121019;
        g.fillGradient(0, 0, width, height, topColor, bottomColor);
        return true;
    }

    public static void drawMainMenuOverlay(GuiGraphics g, int width, int height, float alpha) {
        if (!INSTANCE.isEnabled() || !INSTANCE.snowfall.bool() || width < 4 || height < 4) return;
        drawFestiveSnow(g, 0, 0, width, height, 42, alpha);
    }

    public static void drawClickGui(GuiGraphics g, int x, int y, int w, int h) {
        if (!INSTANCE.isEnabled() || w < 4 || h < 4) return;
        if (INSTANCE.snowfall.bool()) {
            drawFestiveSnow(g, x, y, w, h, 30, 1f);
        }
        if (INSTANCE.garland.bool()) {
            drawGarland(g, x + 12, x + w - 12, y + 3);
        }
    }

    private static void drawFestiveSnow(GuiGraphics g, int x, int y, int width, int height, int count, float alpha) {
        double time = System.nanoTime() / 1e9;
        var mesh = new GuiMesh(g, x, y, width, height);
        for (int i = 0; i < count; i++) {
            boolean sparkle = i % 6 == 0;
            float radius = sparkle ? (float) (1.2 + 1.1 * hash(i * 19 + 3)) : (float) (0.9 + 1.4 * hash(i * 11 + 40));
            float sx = x + (float) (frac(hash(i * 31 + 50) + Math.sin(time * 0.58 + i) * 0.022) * width);
            double progress = frac(hash(i * 81 + 23) + time * (0.024 + hash(i) * 0.045));
            float sy = y + (float) (height * progress);
            double fade = Math.min(1, Math.min(progress, 1 - progress) * 10) * alpha;
            if (sparkle) {
                double pulse = 0.55 + 0.45 * Math.sin(time * 3.4 + i * 1.7);
                int a = Math.clamp(Math.round(fade * pulse * 210), 0, 255);
                mesh.disc(sx, sy, radius, (a << 24) | 0xF5C76B);
            } else {
                int a = Math.clamp(Math.round(fade * (0.35 + hash(i * 47 + 2) * 0.45) * 255), 0, 255);
                mesh.disc(sx, sy, radius, (a << 24) | 0xF2EEFA);
            }
        }
        mesh.submit(g);
    }

    private static void drawGarland(GuiGraphics g, int x, int right, int y) {
        if (right <= x + 20) return;
        double time = System.nanoTime() / 1e9;
        var mesh = new GuiMesh(g, x - 4, y - 2, (right - x) + 8, 18);
        int bulbs = Math.max(6, (right - x) / 28);
        for (int i = 0; i <= bulbs; i++) {
            float t = i / (float) bulbs;
            float bx = x + t * (right - x);
            float sag = (float) Math.sin((t * 4 % 1.0) * Math.PI) * 5.0f;
            float by = y + 3 + sag;
            int base = GARLAND_COLORS[i % GARLAND_COLORS.length] & 0xFFFFFF;
            double twinkle = 0.45 + 0.55 * Math.sin(time * 2.8 + i * 1.3);
            int glowAlpha = Math.clamp(Math.round(twinkle * 75), 0, 255);
            int coreAlpha = Math.clamp(Math.round((0.65 + 0.35 * twinkle) * 240), 0, 255);
            mesh.disc(bx, by, 5.2f, (glowAlpha << 24) | base);
            mesh.disc(bx, by, 2.0f, (coreAlpha << 24) | base);
        }
        mesh.submit(g);
    }

    private static boolean ensureTexture() {
        if (textureAttempted) return textureReady;
        textureAttempted = true;
        Minecraft mc = Minecraft.getInstance();
        try {
            var resource = mc.getResourceManager().getResource(BG_RESOURCE);
            if (resource.isEmpty()) return false;
            try (InputStream stream = resource.get().open()) {
                BufferedImage decoded = ImageIO.read(stream);
                if (decoded == null) return false;
                imageWidth = decoded.getWidth();
                imageHeight = decoded.getHeight();
                NativeImage image = new NativeImage(imageWidth, imageHeight, false);
                for (int py = 0; py < imageHeight; py++) {
                    for (int px = 0; px < imageWidth; px++) {
                        image.setPixel(px, py, decoded.getRGB(px, py));
                    }
                }
                mc.getTextureManager().register(BG_TEXTURE, new DynamicTexture(() -> "Christmas Menu BG", image));
                textureReady = true;
                return true;
            }
        } catch (Exception failure) {
            Darkiridium.LOGGER.warn("Could not load Christmas main menu background", failure);
            return false;
        }
    }

    private static double hash(int i) {
        return frac(Math.sin(i * 82.719 + 0.07) * 14389.1297);
    }

    private static double frac(double n) {
        return n - Math.floor(n);
    }
}
