package com.example.darkiridium.client.ui;

import dev.darkvisuals.client.managers.FriendsManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;

/** Add-friend dialog opened from the Friends ClickGUI tab. */
final class FriendAddScreen extends AnimatedClickGuiScreen {
    private final ClickGuiScreen parent;
    private final String prefill;
    private ClickGuiLayout.Rect bounds;
    private EditBox field;
    private float scale;
    private boolean invalid;

    FriendAddScreen(ClickGuiScreen parent) { this(parent, ""); }

    FriendAddScreen(ClickGuiScreen parent, String prefill) {
        super(IridiumUi.tr("darkiridium.friends.add"));
        this.parent = parent;
        this.prefill = prefill;
    }

    @Override protected void init() {
        float w = Math.min(320, Math.min(width * .8f, height * .8f * 320 / 160));
        scale = w / 320;
        bounds = new ClickGuiLayout.Rect((width - w) / 2, (height - 160 * scale) / 2, w, 160 * scale);
        motionBounds(bounds);
        field = addRenderableWidget(new EditBox(minecraft.font, bounds.ix() + Math.round(16 * scale),
                bounds.iy() + Math.round(53 * scale), Math.round(288 * scale), Math.round(23 * scale), title));
        field.setMaxLength(16);
        field.setValue(prefill);
        field.setResponder(value -> invalid = false);
        setInitialFocus(field);
        button(16, 100, 138, IridiumUi.tr("gui.done"), this::submit);
        button(166, 100, 138, IridiumUi.tr("gui.cancel"), this::onClose);
    }

    private void button(int x, int y, int w, net.minecraft.network.chat.Component label, Runnable action) {
        var rect = new ClickGuiLayout.Rect(bounds.x() + x * scale, bounds.y() + y * scale, w * scale, 25 * scale);
        addRenderableWidget(new ClickGuiButton(rect.ix(), rect.iy(), rect.iw(), rect.ih(), label, null,
                parent.manager()::theme, () -> false, false, action)
                .reference(rect, scale * 1.6f, ClickGuiButton.Presentation.ROW));
    }

    private void submit() {
        String name = field.getValue().strip();
        if (!name.matches("[A-Za-z0-9_]{1,16}")) {
            invalid = true;
            return;
        }
        FriendsManager.addFriend(name);
        parent.refreshVisuals();
        onClose();
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
            submit();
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
            var theme = parent.manager().theme();
            ClickGuiDrawing.rounded(graphics, bounds, scale, "window", theme.background(), theme.frameOutline());
            ClickGuiText.label(graphics, title, bounds.x() + 16 * scale, bounds.y() + 22 * scale,
                    11 * scale, ClickGuiText.Face.SEMIBOLD, theme.text());
            ClickGuiText.label(graphics, IridiumUi.tr("darkiridium.friends.nickname"),
                    bounds.x() + 16 * scale, bounds.y() + 38 * scale, 8 * scale,
                    ClickGuiText.Face.REGULAR, theme.secondary());
            if (invalid) ClickGuiText.label(graphics, IridiumUi.tr("darkiridium.friends.invalid"),
                    bounds.x() + 16 * scale, bounds.y() + 84 * scale, 8 * scale,
                    ClickGuiText.Face.REGULAR, IridiumUi.ERROR);
            super.render(graphics, mx, my, delta);
        });
    }

    @Override protected void afterClose() { minecraft.setScreen(parent); }
}
