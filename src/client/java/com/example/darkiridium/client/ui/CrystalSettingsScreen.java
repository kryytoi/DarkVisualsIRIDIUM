package com.example.darkiridium.client.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;

public final class CrystalSettingsScreen extends Screen {
    private final Screen parent;
    private int left, top, panelWidth, headerHeight, buttonHeight, buttonCount;
    private long lastFrame;
    private float pointerX, pointerY;

    public CrystalSettingsScreen(Screen parent) {
        super(IridiumUi.tr("darkiridium.crystal.settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        boolean preview = width >= 480;
        panelWidth = preview ? 224 : Math.min(280, width - 32);
        left = preview ? Math.max(24, Math.round(width * 0.075f / 4) * 4) : (width - panelWidth) / 2;
        headerHeight = height < 240 ? 68 : 80;
        buttonHeight = height < 240 ? 24 : 32;
        buttonCount = parent instanceof OptionsScreen ? 2 : 3;
        int blockHeight = headerHeight + buttonCount * buttonHeight + (buttonCount - 1) * 8;
        top = Math.max(8, ((height - blockHeight) / 8) * 4);
        addRenderableWidget(new IridiumButton(left, top + headerHeight, panelWidth, buttonHeight,
                IridiumUi.tr("darkiridium.crystal.palette.current",
                        IridiumUi.tr("darkiridium.crystal.palette." + CrystalPalette.selected().id())),
                "settings", IridiumButton.Tone.SURFACE, () -> {
                    CrystalPalette.cycle();
                    rebuildWidgets();
                }));
        if (!(parent instanceof OptionsScreen)) {
            addRenderableWidget(new IridiumButton(left, top + headerHeight + buttonHeight + 8,
                    panelWidth, buttonHeight, IridiumUi.tr("darkiridium.crystal.minecraft"),
                    "world", IridiumButton.Tone.PRIMARY,
                    () -> minecraft.setScreen(new OptionsScreen(this, minecraft.options))));
        }
        addRenderableWidget(new IridiumButton(left, top + headerHeight + (buttonCount - 1) * (buttonHeight + 8),
                panelWidth, buttonHeight, IridiumUi.tr("gui.back"), "back", IridiumButton.Tone.QUIET, this::onClose));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float elapsed = lastFrame == 0 ? 0 : Math.min((now - lastFrame) / 1_000_000_000f, 0.05f);
        lastFrame = now;
        graphics.fillGradient(0, 0, width, height, MainMenuStyle.BACKGROUND_TOP, MainMenuStyle.BACKGROUND);
        if (width >= 480) {
            var bounds = CrystalScene.bounds(width, height, left + panelWidth + 24);
            float follow = 1 - (float) Math.exp(-elapsed * 6);
            float targetX = Math.clamp((mouseX - bounds.centerX()) / Math.max(1f, bounds.width()), -0.5f, 0.5f);
            float targetY = Math.clamp((mouseY - bounds.centerY()) / Math.max(1f, height), -0.5f, 0.5f);
            pointerX += (targetX - pointerX) * follow;
            pointerY += (targetY - pointerY) * follow;
            CrystalScene.render(graphics, bounds, pointerX, pointerY);
        }
        IridiumUi.logo(graphics, left, top, 24);
        IridiumUi.label(graphics, title, left + 36,
                top + (24 - IridiumUi.bounds(title).height() * 1.1f) / 2, 1.1f, IridiumUi.TEXT);
        String error = CrystalPalette.error();
        if (error == null) {
            IridiumUi.label(graphics, IridiumUi.tr("darkiridium.crystal.description"), left,
                    top + 40, 0.85f, IridiumUi.SECONDARY);
        } else {
            var message = IridiumUi.tr(error);
            graphics.pose().pushMatrix();
            graphics.pose().translate(left, top + 40 - IridiumUi.bounds(message).top() * 0.75f);
            graphics.pose().scale(0.75f, 0.75f);
            graphics.drawWordWrap(font, message, 0, 0, Math.round(panelWidth / 0.75f), IridiumUi.ERROR, false);
            graphics.pose().popMatrix();
        }
        super.render(graphics, mouseX, mouseY, delta);
        IridiumUi.surface(graphics, left + panelWidth - 24,
                top + headerHeight + (buttonHeight - 12) / 2, 12, 12, CrystalPalette.selected().body());
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        // The preview uses the same opaque scene as the main menu.
    }

    @Override
    public void onClose() { minecraft.setScreen(parent); }
}
