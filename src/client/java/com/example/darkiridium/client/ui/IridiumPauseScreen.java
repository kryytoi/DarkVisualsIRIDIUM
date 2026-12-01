package com.example.darkiridium.client.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;

public final class IridiumPauseScreen extends PauseScreen {
    private int left, top, panelWidth, panelHeight;

    public IridiumPauseScreen() { super(true); }

    @Override protected void init() {
        super.init();
        var actions = new ArrayList<Button>();
        for (GuiEventListener child : children()) {
            if (child instanceof Button action && action.visible) actions.add(action);
        }
        if (actions.isEmpty()) return;
        actions.forEach(this::removeWidget);

        Button resume = actions.removeFirst();
        Button leave = actions.stream().filter(action -> key(action).matches("menu\\.(disconnect|returnToMenu)")).findFirst().orElse(null);
        if (leave != null) actions.remove(leave);

        panelWidth = Math.min(344, width - 16);
        int padding = 16, gap = 8;
        int columns = panelWidth >= 224 ? 2 : 1;
        int extraRows = 1;
        int rows = (actions.size() + extraRows + columns - 1) / columns;
        int header = height >= 244 ? 72 : 48;
        int actionHeight = Math.clamp((height - header - 32 - gap * rows) / Math.max(2, rows + 2), 14, 26);
        panelHeight = header + actionHeight * (1 + rows + (leave == null ? 0 : 1)) + gap * (rows + 1) + padding;
        left = (width - panelWidth) / 2;
        top = Math.max(4, (height - panelHeight) / 2);
        int x = left + padding, y = top + header, usable = panelWidth - 2 * padding;
        int columnWidth = (usable - (columns - 1) * gap) / columns;
        addAction(resume, x, y, usable, actionHeight, "right", IridiumButton.Tone.PRIMARY);
        y += actionHeight + gap;
        for (int i = 0; i < actions.size(); i++) {
            Button action = actions.get(i);
            String icon = switch (key(action)) {
                case "menu.options" -> "settings";
                case "menu.shareToLan", "menu.playerReporting" -> "servers";
                default -> "right";
            };
            addAction(action, x + (i % columns) * (columnWidth + gap), y + (i / columns) * (actionHeight + gap),
                    columnWidth, actionHeight, icon, IridiumButton.Tone.SURFACE);
        }
        int galleryIndex = actions.size();
        addRenderableWidget(new IridiumButton(x + (galleryIndex % columns) * (columnWidth + gap),
                y + (galleryIndex / columns) * (actionHeight + gap), columnWidth, actionHeight,
                IridiumUi.tr("darkiridium.screenshots.title"), "layers", IridiumButton.Tone.SURFACE,
                () -> minecraft.setScreen(new ScreenshotGalleryScreen(this))));
        if (leave != null) addAction(leave, x, y + rows * (actionHeight + gap), usable, actionHeight,
                "quit", IridiumButton.Tone.DANGER);
    }

    private static String key(Button action) {
        return action.getMessage().getContents() instanceof TranslatableContents content ? content.getKey() : "";
    }

    private void addAction(Button action, int x, int y, int width, int height, String icon, IridiumButton.Tone tone) {
        var button = new IridiumButton(x, y, width, height, action.getMessage(), icon, tone, () -> {
            if (action.active) action.onPress(new KeyEvent(GLFW.GLFW_KEY_ENTER, 0, 0));
        });
        button.active = action.active;
        addRenderableWidget(button);
    }

    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0xA008080C);
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        IridiumUi.surface(graphics, left, top, panelWidth, panelHeight, 0xFF121217);
        IridiumUi.outline(graphics, left, top, panelWidth, panelHeight, 0xFF2D2C34);
        int logoSize = height >= 244 ? 28 : 20;
        IridiumUi.logo(graphics, left + 16, top + 12, logoSize);
        IridiumUi.label(graphics, IridiumUi.tr("darkiridium.pause.title"), left + logoSize + 26, top + 17,
                height >= 244 ? 1.55f : 1.18f, IridiumUi.TEXT);
        if (height >= 244) IridiumUi.label(graphics, IridiumUi.text("Dark Iridium"), left + 16, top + 48,
                .85f, IridiumUi.SECONDARY);
        for (GuiEventListener child : children()) {
            if (child instanceof IridiumButton button) button.render(graphics, mouseX, mouseY, delta);
        }
    }
}
