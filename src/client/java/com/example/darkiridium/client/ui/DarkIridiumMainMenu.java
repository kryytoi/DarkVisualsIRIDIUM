package com.example.darkiridium.client.ui;

import com.example.darkiridium.client.account.AccountManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import static com.example.darkiridium.client.ui.IridiumUi.Face.MENU_BODY;
import static com.example.darkiridium.client.ui.IridiumUi.Face.MENU_HEADING;

public final class DarkIridiumMainMenu extends Screen {
    private static final Component EDITION = IridiumUi.text("Minecraft 1.21.11 / Fabric");
    private static final Component VERSION = IridiumUi.text("Dark Iridium 1.0.0");
    private MainMenuStyle.Layout layout;
    private IridiumButton pressedAction;
    private long firstFrame;
    private long lastFrame;
    private float pointerX;
    private float pointerY;

    public DarkIridiumMainMenu() {
        super(IridiumUi.text("Dark Iridium"));
    }

    @Override
    protected void init() {
        AccountManager.get().initialize();
        pressedAction = null;
        layout = MainMenuStyle.layout(width, height);
        addAction(0, "menu.singleplayer", "world", IridiumButton.Tone.PRIMARY,
                () -> minecraft.setScreen(new SelectWorldScreen(this)));
        IridiumButton multiplayer = addAction(1, "menu.multiplayer", "servers", IridiumButton.Tone.SURFACE,
                () -> minecraft.setScreen(new JoinMultiplayerScreen(this)));
        multiplayer.active = minecraft.allowsMultiplayer();
        if (!multiplayer.active) multiplayer.setTooltip(Tooltip.create(IridiumUi.tr("title.multiplayer.disabled")));
        addAction(2, "darkiridium.accounts.switch", "account", IridiumButton.Tone.SURFACE,
                () -> minecraft.setScreen(new AccountScreen(this)));
        addAction(3, "menu.options", "settings", IridiumButton.Tone.QUIET,
                () -> minecraft.setScreen(new CrystalSettingsScreen(this)));
        addAction(4, "darkiridium.font.title", "type", IridiumButton.Tone.QUIET,
                () -> minecraft.setScreen(new UiFontScreen(this)));
        addAction(5, "menu.quit", "quit", IridiumButton.Tone.QUIET, minecraft::stop);
    }

    private IridiumButton addAction(int index, String key, String icon, IridiumButton.Tone tone, Runnable action) {
        return addRenderableWidget(new IridiumButton(layout.left(), layout.actionY(index), layout.width(), layout.row(),
                IridiumUi.tr(key), icon, tone, action).inMainMenu());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean handled = super.mouseClicked(event, doubleClick);
        if (handled && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && getFocused() instanceof IridiumButton action)
            pressedAction = action;
        return handled;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (pressedAction == null || event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return super.mouseReleased(event);
        var action = pressedAction;
        pressedAction = null;
        setDragging(false);
        return action.mouseReleased(event);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        if (firstFrame == 0) firstFrame = now;
        float elapsed = lastFrame == 0 ? 0 : Math.min((now - lastFrame) / 1_000_000_000f, .05f);
        lastFrame = now;
        float progress = Math.min(1, (now - firstFrame) / 220_000_000f);
        float remaining = 1 - progress;
        float alpha = 1 - remaining * remaining * remaining;

        graphics.fillGradient(0, 0, width, height, MainMenuStyle.BACKGROUND_TOP, MainMenuStyle.BACKGROUND);
        int sceneLeft = layout.left() + layout.width() + 24;
        if (width - sceneLeft >= 64) {
            var bounds = CrystalScene.bounds(width, height, sceneLeft);
            boolean overScene = mouseX >= sceneLeft && mouseX < width && mouseY >= 0 && mouseY < height;
            float targetX = overScene ? (mouseX - bounds.centerX()) / bounds.width() : 0;
            float targetY = overScene ? (mouseY - bounds.centerY()) / height : 0;
            float follow = 1 - (float) Math.exp(-elapsed * 11);
            pointerX += (targetX - pointerX) * follow;
            pointerY += (targetY - pointerY) * follow;
            CrystalScene.render(graphics, bounds, pointerX, pointerY);
        }

        renderHeading(graphics, alpha);
        fadeWidgets(alpha);
        super.render(graphics, mouseX, mouseY, delta);
        renderFooter(graphics, alpha);
    }

    private void renderHeading(GuiGraphics graphics, float alpha) {
        int logo = layout.logo();
        int titleOffset = logo + 10;
        var ink = IridiumUi.bounds(title, MENU_HEADING);
        float scale = Math.min(height >= 300 ? 1.86f : 1.43f,
                Math.max(1, layout.width() - titleOffset) / Math.max(1, ink.width()));
        IridiumUi.menuLogo(graphics, layout.left(), layout.top(), logo, IridiumUi.opacity(MainMenuStyle.VIOLET, alpha));
        IridiumUi.label(graphics, title, layout.left() + titleOffset,
                layout.top() + (logo - ink.height() * scale) / 2, scale,
                IridiumUi.opacity(MainMenuStyle.TEXT, alpha), MENU_HEADING);
        float editionScale = Math.min(height >= 300 ? .85f : .73f,
                layout.width() / Math.max(1, IridiumUi.bounds(EDITION, MENU_BODY).width()));
        IridiumUi.label(graphics, EDITION, layout.left(), layout.top() + logo + 8, editionScale,
                IridiumUi.opacity(MainMenuStyle.SECONDARY, alpha), MENU_BODY);
    }

    private void renderFooter(GuiGraphics graphics, float alpha) {
        var manager = AccountManager.get();
        var profile = IridiumUi.text(manager.isOffline() ? minecraft.getUser().getName() : manager.launcherName());
        var status = IridiumUi.tr(manager.isOffline() ? "darkiridium.menu.profile.offline" : "darkiridium.menu.profile.launcher");
        float size = height >= 300 ? .75f : .66f;
        int left = layout.left(), y = layout.footer();
        int primary = IridiumUi.opacity(MainMenuStyle.TEXT, alpha);
        int secondary = IridiumUi.opacity(MainMenuStyle.SECONDARY, alpha);
        IridiumUi.icon(graphics, "account", left, y - 1, 10, secondary);
        float versionWidth = IridiumUi.bounds(VERSION, MENU_BODY).width() * size;
        float versionX = width - left - versionWidth;
        float statusWidth = IridiumUi.bounds(status, MENU_BODY).width() * size;
        float profileRoom = Math.max(1, versionX - left - statusWidth - 36);
        float profileScale = Math.min(size, profileRoom / Math.max(1, IridiumUi.bounds(profile, MENU_BODY).width()));
        IridiumUi.label(graphics, profile, left + 16, y, profileScale, primary, MENU_BODY);
        IridiumUi.label(graphics, status, left + 24 + IridiumUi.bounds(profile, MENU_BODY).width() * profileScale,
                y, size, secondary, MENU_BODY);
        IridiumUi.label(graphics, VERSION, versionX, y, size, secondary, MENU_BODY);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        // The menu supplies its own background instead of the vanilla panorama.
    }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public boolean isPauseScreen() { return false; }
}
