package com.example.darkiridium.client.ui;

import com.example.darkiridium.client.feature.ClientFeature;
import com.example.darkiridium.client.feature.FeatureSetting;
import com.google.gson.JsonPrimitive;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;

/** Swatch palette for colour settings, with a free-form HEX field as a fallback. */
final class ColorPaletteScreen extends AnimatedClickGuiScreen {
    static final int[] PALETTE = {
            0xFFB397F5, 0xFF9AC5A7, 0xFFF2A1B7, 0xFFB9AEC9, 0xFFF2EEFA,
            0xFFFFD479, 0xFFD97757, 0xFFA94C63, 0xFFD6B970, 0xFFE8E6DC,
            0xFF6A9BCC, 0xFFA8D9EC, 0xFF788C5D, 0xFF52775C, 0xFF282136,
            0xFF141413, 0xFF443954, 0xFF7E6F92, 0xFFB0AEA5, 0xFFFAF9F5
    };
    private static final int COLUMNS = 5, SWATCH = 52, GAP = 12;

    private final FeatureSettingsScreen settings;
    private final ClickGuiScreen gui;
    private final ClientFeature feature;
    private final FeatureSetting setting;
    private ClickGuiLayout.Rect bounds;
    private EditBox field;
    private float scale;
    private String invalid;

    ColorPaletteScreen(FeatureSettingsScreen settings, ClickGuiScreen gui, ClientFeature feature, FeatureSetting setting) {
        super(IridiumUi.tr(setting.label()));
        this.settings = settings;
        this.gui = gui;
        this.feature = feature;
        this.setting = setting;
    }

    @Override protected void init() {
        float w = Math.min(380, Math.min(width * .82f, height * .82f * 380 / 330));
        scale = w / 380;
        bounds = new ClickGuiLayout.Rect((width - w) / 2, (height - 330 * scale) / 2, w, 330 * scale);
        motionBounds(bounds);
        field = addRenderableWidget(new EditBox(minecraft.font, bounds.ix() + Math.round(16 * scale),
                bounds.iy() + Math.round(214 * scale), Math.round(238 * scale), Math.round(23 * scale), title));
        field.setMaxLength(9);
        field.setValue(hex(setting.color()));
        field.setResponder(value -> invalid = null);
        setInitialFocus(field);
        control(16, 254, 170, IridiumUi.tr("darkiridium.palette.apply"), this::applyHex);
        control(194, 254, 170, IridiumUi.tr("gui.cancel"), this::onClose);
    }

    private void control(int x, int y, int w, net.minecraft.network.chat.Component label, Runnable action) {
        var rect = new ClickGuiLayout.Rect(bounds.x() + x * scale, bounds.y() + y * scale, w * scale, 25 * scale);
        addRenderableWidget(new ClickGuiButton(rect.ix(), rect.iy(), rect.iw(), rect.ih(), label, null,
                gui.manager()::theme, () -> false, false, action)
                .reference(rect, scale * 1.6f, ClickGuiButton.Presentation.ROW));
    }

    private static String hex(int argb) { return String.format("#%06X", argb & 0xFFFFFF); }

    private ClickGuiLayout.Rect swatch(int index) {
        int col = index % COLUMNS, row = index / COLUMNS;
        return new ClickGuiLayout.Rect(bounds.x() + (20 + col * (SWATCH + GAP)) * scale,
                bounds.y() + (92 + row * (SWATCH + GAP)) * scale, SWATCH * scale, SWATCH * scale);
    }

    private void apply(int argb) {
        try {
            gui.manager().setSetting(feature, setting, new JsonPrimitive(argb | 0xFF000000));
            onClose();
        } catch (IOException | RuntimeException failure) {
            invalid = "darkiridium.clickgui.write_error";
        }
    }

    private void applyHex() {
        String value = field.getValue().strip().replaceFirst("^#", "");
        if (!value.matches("[0-9a-fA-F]{6}")) {
            invalid = "darkiridium.feature.invalid_value";
            return;
        }
        apply(0xFF000000 | (int) Long.parseLong(value, 16));
    }

    @Override protected boolean clickLocal(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (super.clickLocal(event, doubleClick)) return true;
        if (event.button() != 0) return false;
        for (int i = 0; i < PALETTE.length; i++) {
            var rect = swatch(i);
            if (event.x() >= rect.x() && event.x() <= rect.right() && event.y() >= rect.y() && event.y() <= rect.bottom()) {
                apply(PALETTE[i]);
                return true;
            }
        }
        return false;
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
            applyHex();
            return true;
        }
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        renderFrame(graphics, mouseX, mouseY, (mx, my) -> {
            var theme = gui.manager().theme();
            ClickGuiDrawing.rounded(graphics, bounds, scale, "window", theme.background(), theme.frameOutline());
            ClickGuiText.label(graphics, title, bounds.x() + 16 * scale, bounds.y() + 18 * scale,
                    11 * scale, ClickGuiText.Face.SEMIBOLD, theme.text());
            ClickGuiText.label(graphics, IridiumUi.tr("darkiridium.palette.current"),
                    bounds.x() + 18 * scale, bounds.y() + 64 * scale, 8 * scale,
                    ClickGuiText.Face.REGULAR, theme.secondary());
            int current = setting.color() | 0xFF000000;
            var preview = new ClickGuiLayout.Rect(bounds.x() + 150 * scale, bounds.y() + 60 * scale, 28 * scale, 18 * scale);
            ClickGuiDrawing.rounded(graphics, preview, scale, "control", current, theme.outline());
            ClickGuiText.label(graphics, IridiumUi.text(hex(current)), bounds.x() + 186 * scale,
                    bounds.y() + 64 * scale, 8 * scale, ClickGuiText.Face.MONO, theme.text());
            for (int i = 0; i < PALETTE.length; i++) {
                var rect = swatch(i);
                ClickGuiDrawing.rounded(graphics, rect, scale * 1.4f, "control", PALETTE[i],
                        (PALETTE[i] | 0xFF000000) == current ? theme.accent() : theme.outline());
            }
            ClickGuiText.label(graphics, IridiumUi.tr("darkiridium.palette.custom"),
                    bounds.x() + 18 * scale, bounds.y() + 196 * scale, 8 * scale,
                    ClickGuiText.Face.REGULAR, theme.secondary());
            if (invalid != null) ClickGuiText.label(graphics, IridiumUi.tr(invalid),
                    bounds.x() + 18 * scale, bounds.y() + 296 * scale, 8 * scale,
                    ClickGuiText.Face.REGULAR, IridiumUi.ERROR);
            super.render(graphics, mx, my, delta);
        });
    }

    @Override protected void afterClose() { minecraft.setScreen(settings); }
}
