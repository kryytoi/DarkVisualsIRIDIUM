package dev.darkvisuals.modules.impl.render;

import com.mojang.blaze3d.platform.NativeImage;
import dev.darkvisuals.client.events.impl.EventTick;
import dev.darkvisuals.client.managers.ThemeManager;
import dev.darkvisuals.client.util.renderer.GlintPalette;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.ColorSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.awt.Color;

/**
 * Custom Enchant Color — перекрашивает фиолетовое свечение зачарований (глинт)
 * в свой цвет или в цвет активной темы.
 *
 * Реализация: ванильный цвет глинта зашит в ПИКСЕЛИ текстуры
 * assets/minecraft/textures/misc/enchanted_glint_*.png (шейдер умножает её на белый).
 * Поэтому мы регистрируем под ванильными Identifier'ами свою перекрашенную копию.
 *
 * Дополнительно:
 *  — «Скорость анимации» — прокрутка текстуры глинта по горизонтали
 *    (симуляция движения блика быстрее/медленнее ванильной);
 *  — «Насыщенность» — усиление насыщенности цвета зачарования.
 */
public class CustomEnchantColor extends Module {

    private static final int VANILLA_MARK = 0x7F00FF00; // маркер "сейчас стоит ванильная текстура"

    private final BooleanSetting useTheme = new BooleanSetting("Цвет темы", false);
    private final ColorSetting color = new ColorSetting("Цвет зачарования", new Color(140, 60, 255).getRGB());
    private final NumberSetting speed = new NumberSetting("Скорость анимации", 1.0f, 0.0f, 3.0f, 0.05f);
    private final NumberSetting saturation = new NumberSetting("Насыщенность", 1.0f, 0.0f, 2.0f, 0.05f);

    private static volatile boolean scheduled = false;
    private static int appliedRgb = VANILLA_MARK;
    private static float appliedSat = -1f;
    private int tickCounter = 0;

    /** живые текстуры глинта (item/entity) + их базовые изображения */
    private static BufferedImage baseItem, baseEntity;
    private static float maxItemLuma, maxEntityLuma;
    private static NativeImage imgItem, imgEntity;
    private static DynamicTexture texItem, texEntity;
    private static boolean registered = false;

    private double scrollPos = 0.0;
    private int lastShift = -1;
    private boolean halloweenOverride;

    public CustomEnchantColor() {
        super("CustomEnchantColor", Category.Render, "Свой цвет зачарования предметов (глинт: свой или из темы)");
        getSettings().add(useTheme);
        getSettings().add(color);
        getSettings().add(speed);
        getSettings().add(saturation);
        color.onAction(this::scheduleApply); // сброс цвета — мгновенное применение
    }

    @Override
    public void onEnable() {
        super.onEnable();
        GlintPalette.setActive(true);
        scheduleApply();
    }

    @Override
    public void onDisable() {
        super.onDisable();
        GlintPalette.setActive(false);
        // onTick no longer runs after unsubscribing, so restoration must happen here.
        Minecraft.getInstance().execute(() -> {
            if (!isToggled() && applyVanilla()) {
                scheduled = false;
                appliedRgb = VANILLA_MARK;
                appliedSat = -1;
                lastShift = -1;
            }
        });
    }

    private void scheduleApply() { scheduled = true; }

    /** Temporary override: it must never overwrite the user's saved enchantment settings. */
    public void applyHalloweenPreset() {
        halloweenOverride = true;
        scheduleApply();
    }

    public void clearHalloweenPreset() {
        halloweenOverride = false;
        scheduleApply();
    }

    public int getRawColor() { return color.getValue() == null ? 0x8C3CFF : (color.getValue() & 0x00FFFFFF); }
    public boolean isUseTheme() { return useTheme.getValue(); }
    public float getSpeedValue() { return speed.getValue(); }
    public float getSaturationValue() { return saturation.getValue(); }

    public void restorePreset(boolean useThemeValue, int rgb, float speedValue, float saturationValue) {
        halloweenOverride = false;
        useTheme.setValue(useThemeValue);
        color.setValue(rgb);
        speed.setValue(speedValue);
        saturation.setValue(saturationValue);
        scheduleApply();
    }

    @EventHandler
    public void onTick(EventTick e) {
        tickCounter++;
        boolean timer = tickCounter >= 120; // раз в ~6с — переживает F3+T и смену ресурспака
        if (timer) tickCounter = 0;

        ensureBases();

        if (!isToggled()) {
            if (scheduled || appliedRgb != VANILLA_MARK) {
                scheduled = false;
                if (applyVanilla()) {
                    appliedRgb = VANILLA_MARK;
                    registered = false;
                    lastShift = -1;
                }
            }
            return;
        }

        int want = currentColor();
        float sat = halloweenOverride ? 1.7f : clamp(saturation == null ? 1.0f : saturation.getValue(), 0.0f, 2.0f);

        if (scheduled || timer || want != appliedRgb || sat != appliedSat) {
            scheduled = false;
            if (retint(want, sat)) {
                appliedRgb = want;
                appliedSat = sat;
            }
        }

        // прокрутка глинта (скорость анимации)
        float spd = halloweenOverride ? 3.0f : clamp(speed == null ? 1.0f : speed.getValue(), 0.0f, 3.0f);
        if (spd < 0.01f || !registered) {
            scrollPos = 0.0;
            if (spd < 0.01f) {
                if (lastShift != 0) {
                    lastShift = 0;
                    retint(appliedRgb, appliedSat);
                }
            }
            return;
        }

        scrollPos += spd * 1.1; // ~1 столбец текстуры за тик при скорости 1.0
        if (baseItem != null) {
            int shift = mod((int) scrollPos, baseItem.getWidth());
            if (shift != lastShift) {
                lastShift = shift;
                redrawShift(shift);
            }
        }
    }

    private int currentColor() {
        if (halloweenOverride) return 0xFF8A1E;
        if (useTheme.getValue()) {
            try {
                Color c = ThemeManager.getInstance().getCurrentTheme().getAccentColor();
                if (c != null) return c.getRGB() & 0x00FFFFFF;
            } catch (Throwable ignored) {}
        }
        Integer v = color.getValue();
        return v == null ? new Color(140, 60, 255).getRGB() & 0x00FFFFFF : (v & 0x00FFFFFF);
    }

    // ---------------------------------------------------------------- ядро

    /** Загружает ванильные PNG один раз. */
    private static void ensureBases() {
        if (baseItem != null && baseEntity != null) return;
        try {
            if (baseItem == null) {
                try (var in = ItemRenderer.class.getResourceAsStream("/assets/minecraft/textures/misc/enchanted_glint_item.png")) {
                    if (in != null) baseItem = ImageIO.read(in);
                }
                if (baseItem != null) maxItemLuma = GlintPalette.maxLuminance(baseItem);
            }
            if (baseEntity == null) {
                try (var in = ItemRenderer.class.getResourceAsStream("/assets/minecraft/textures/misc/enchanted_glint_entity.png")) {
                    if (in != null) baseEntity = ImageIO.read(in);
                }
                if (baseEntity != null) maxEntityLuma = GlintPalette.maxLuminance(baseEntity);
            }
        } catch (Throwable ignored) {}
    }

    /** Перекрашивает (и при необходимости регистрирует) обе текстуры глинта. */
    private boolean retint(int rgb, float sat) {
        try {
            ensureBases();
            if (baseItem == null || baseEntity == null) return false;
            Minecraft mc = Minecraft.getInstance();
            TextureManager tm = mc.getTextureManager();

            int tint = saturate(rgb, sat);

            if (!registered) {
                imgItem = new NativeImage(baseItem.getWidth(), baseItem.getHeight(), true);
                imgEntity = new NativeImage(baseEntity.getWidth(), baseEntity.getHeight(), true);
                texItem = new DynamicTexture(() -> "Dark Iridium migrated texture", imgItem);
                texEntity = new DynamicTexture(() -> "Dark Iridium migrated texture", imgEntity);
                texItem.upload();
                texEntity.upload();
                tm.register(ItemRenderer.ENCHANTED_GLINT_ITEM, texItem);
                tm.register(ItemRenderer.ENCHANTED_GLINT_ARMOR, texEntity);
                registered = true;
                lastShift = -1; // перерисовать с текущим сдвигом
            }

            int shift = 0;
            if (lastShift >= 0) shift = lastShift;

            paint(imgItem, baseItem, tint, shift, maxItemLuma);
            paint(imgEntity, baseEntity, tint, shift, maxEntityLuma);
            texItem.upload();
            texEntity.upload();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Перерисовка со сдвигом столбцов (анимация скорости). */
    private void redrawShift(int shift) {
        try {
            if (!registered || imgItem == null) return;
            int tint = saturate(appliedRgb, clamp(appliedSat < 0 ? 1.0f : appliedSat, 0.0f, 2.0f));
            paint(imgItem, baseItem, tint, shift, maxItemLuma);
            paint(imgEntity, baseEntity, tint, baseEntity == null ? shift : mod(shift, baseEntity.getWidth()), maxEntityLuma);
            texItem.upload();
            texEntity.upload();
        } catch (Throwable ignored) {}
    }

    /** Заполняет NativeImage перекрашенными пикселями с горизонтальным сдвигом. */
    private static void paint(NativeImage img, BufferedImage base, int tint, int shift, float maximum) {
        int w = base.getWidth(), h = base.getHeight();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = base.getRGB(mod(x + shift, w), y);
                img.setPixel(x, y, GlintPalette.tintPixel(c, tint, maximum));
            }
        }
    }

    /** Усиливает/ослабляет насыщенность цвета (HSB, S × satBoost). */
    private static int saturate(int rgb, float satBoost) {
        if (Math.abs(satBoost - 1.0f) < 0.02f) return rgb & 0x00FFFFFF;
        Color c = new Color(rgb & 0x00FFFFFF);
        float[] hsb = Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);
        hsb[1] = Math.min(1.0f, hsb[1] * satBoost);
        return Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]) & 0x00FFFFFF;
    }

    private static int mod(int v, int m) {
        return ((v % m) + m) % m;
    }

    private static float clamp(float v, float min, float max) {
        return v < min ? min : Math.min(max, v);
    }

    private static boolean applyVanilla() {
        try {
            ensureBases();
            if (baseItem == null || baseEntity == null) return false;
            BufferedImage icon = baseItem, en = baseEntity;
            Minecraft mc = Minecraft.getInstance();
            TextureManager tm = mc.getTextureManager();
            DynamicTexture t1 = new DynamicTexture(() -> "Dark Iridium migrated texture", image(icon));
            DynamicTexture t2 = new DynamicTexture(() -> "Dark Iridium migrated texture", image(en));
            t1.upload();
            t2.upload();
            tm.register(ItemRenderer.ENCHANTED_GLINT_ITEM, t1);
            tm.register(ItemRenderer.ENCHANTED_GLINT_ARMOR, t2);
            registered = false;
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static NativeImage image(BufferedImage src) {
        NativeImage img = new NativeImage(src.getWidth(), src.getHeight(), true);
        for (int y = 0; y < src.getHeight(); y++) {
            for (int x = 0; x < src.getWidth(); x++) {
                img.setPixel(x, y, src.getRGB(x, y));
            }
        }
        return img;
    }
}
