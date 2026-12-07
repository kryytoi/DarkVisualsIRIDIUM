package com.example.darkiridium.client.ui;

import com.example.darkiridium.client.account.AccountManager;
import com.example.darkiridium.client.performance.SodiumInstaller;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.PlayerSkin;
import org.lwjgl.glfw.GLFW;

import java.util.Objects;
import java.util.function.Supplier;

import static com.example.darkiridium.client.ui.IridiumUi.Face.MENU_BODY;
import static com.example.darkiridium.client.ui.IridiumUi.Face.MENU_HEADING;

public final class DarkIridiumMainMenu extends Screen {
    private static final Component EDITION = IridiumUi.text("Minecraft 1.21.11 / Fabric");
    private static final Component VERSION = IridiumUi.text("Dark Iridium 1.0.0");
    private MainMenuStyle.Layout layout;
    private IridiumButton pressedAction;
    private QuickResume.Target resumeTarget;
    private boolean resumeRequested;
    private long firstFrame;
    private long lastFrame;
    private float pointerX;
    private float pointerY;
    private float idlePhase;
    private float impulse;
    private String skinKey;
    private Supplier<PlayerSkin> skinLookup;
    private int profileX, profileY, profileWidth, profileHeight;
    private boolean profileHovered;
    private int galleryX, galleryY, galleryWidth, galleryHeight;
    private boolean galleryHovered;
    private int xmasX, xmasY, xmasWidth, xmasHeight;
    private boolean xmasHovered;

    public DarkIridiumMainMenu() {
        super(IridiumUi.text("Dark Iridium"));
    }

    @Override
    protected void init() {
        AccountManager.get().initialize();
        pressedAction = null;
        if (!resumeRequested) {
            resumeRequested = true;
            resumeTarget = QuickResume.cached().orElse(null);
            QuickResume.loadAsync(minecraft, resolved -> {
                if (minecraft.screen != this) return;
                QuickResume.Target next = resolved.orElse(null);
                if (!Objects.equals(resumeTarget, next)) {
                    resumeTarget = next;
                    rebuildWidgets();
                }
            });
        }

        boolean hasResume = resumeTarget != null;
        int offset = hasResume ? 1 : 0;
        int totalActions = 7 + offset;
        int secondaryStart = 3 + offset;
        int exitStart = 6 + offset;
        layout = MainMenuStyle.layout(width, height, totalActions, secondaryStart, exitStart);

        if (hasResume) {
            IridiumButton resume = addAction(0, IridiumUi.tr("darkiridium.menu.continue", resumeTarget.label()),
                    resumeTarget.isServer() ? "servers" : "world", IridiumButton.Tone.PRIMARY,
                    () -> QuickResume.launch(this, minecraft, resumeTarget));
            resume.setTooltip(Tooltip.create(IridiumUi.tr(
                    resumeTarget.isServer() ? "darkiridium.menu.continue.server" : "darkiridium.menu.continue.world",
                    resumeTarget.label())));
        }

        addAction(offset, IridiumUi.tr("menu.singleplayer"), "world",
                hasResume ? IridiumButton.Tone.SURFACE : IridiumButton.Tone.PRIMARY,
                () -> minecraft.setScreen(new SelectWorldScreen(this)));
        IridiumButton multiplayer = addAction(offset + 1, IridiumUi.tr("menu.multiplayer"), "servers",
                IridiumButton.Tone.SURFACE, () -> minecraft.setScreen(new JoinMultiplayerScreen(this)));
        multiplayer.active = minecraft.allowsMultiplayer();
        if (!multiplayer.active) multiplayer.setTooltip(Tooltip.create(IridiumUi.tr("title.multiplayer.disabled")));
        addAction(offset + 2, IridiumUi.tr("darkiridium.accounts.switch"), "account", IridiumButton.Tone.SURFACE,
                () -> minecraft.setScreen(new AccountScreen(this)));

        addAction(secondaryStart, IridiumUi.tr("darkiridium.wardrobe.title"), "glasses", IridiumButton.Tone.QUIET,
                () -> minecraft.setScreen(new WardrobeScreen(this)));
        addAction(secondaryStart + 1, IridiumUi.tr("menu.options"), "settings", IridiumButton.Tone.QUIET,
                () -> minecraft.setScreen(new CrystalSettingsScreen(this)));
        addAction(secondaryStart + 2, IridiumUi.tr("darkiridium.font.title"), "type", IridiumButton.Tone.QUIET,
                () -> minecraft.setScreen(new UiFontScreen(this)));

        addAction(exitStart, IridiumUi.tr("menu.quit"), "quit", IridiumButton.Tone.DANGER, minecraft::stop);
    }

    private IridiumButton addAction(int index, Component label, String icon, IridiumButton.Tone tone, Runnable action) {
        return addRenderableWidget(new IridiumButton(layout.left(), layout.actionY(index), layout.width(), layout.row(),
                label, icon, tone, action).inMainMenu());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean handled = super.mouseClicked(event, doubleClick);
        if (handled && event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT && getFocused() instanceof IridiumButton action) {
            pressedAction = action;
            return true;
        }
        if (handled || event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return handled;

        if (layout.showScene()) {
            var bounds = sceneBounds();
            CrystalPalette swatch = swatchAt(bounds, event.x(), event.y());
            if (swatch != null) {
                CrystalPalette.select(swatch);
                impulse = 1f;
                playChime();
                return true;
            }
            if (event.x() >= bounds.x() && Math.hypot(event.x() - bounds.centerX(), event.y() - bounds.centerY())
                    <= bounds.size() * 1.45f) {
                CrystalPalette.cycle();
                impulse = 1f;
                playChime();
                return true;
            }
        }

        if (profileWidth > 0 && inside(event.x(), event.y(), profileX, profileY, profileWidth, profileHeight)) {
            playChime();
            minecraft.setScreen(new AccountScreen(this));
            return true;
        }
        if (galleryWidth > 0 && inside(event.x(), event.y(), galleryX, galleryY, galleryWidth, galleryHeight)) {
            playChime();
            minecraft.setScreen(new ScreenshotGalleryScreen(this));
            return true;
        }
        if (xmasWidth > 0 && inside(event.x(), event.y(), xmasX, xmasY, xmasWidth, xmasHeight)) {
            com.example.darkiridium.client.visual.MerryChristmas.toggleFromMenu();
            impulse = 1f;
            playChime();
            return true;
        }
        return false;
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
        idlePhase += elapsed;
        impulse = Math.max(0f, impulse - elapsed * 2.4f);

        if (!com.example.darkiridium.client.visual.MerryChristmas.drawMainMenuBackground(graphics, width, height, alpha)) {
            graphics.fillGradient(0, 0, width, height, MainMenuStyle.BACKGROUND_TOP, MainMenuStyle.BACKGROUND);
        }
        if (layout.showScene()) {
            var bounds = sceneBounds();
            boolean overScene = mouseX >= bounds.x() && mouseX < width && mouseY >= 0 && mouseY < height;
            float targetX = overScene ? (mouseX - bounds.centerX()) / Math.max(1f, bounds.width()) : 0;
            float targetY = overScene ? (mouseY - bounds.centerY()) / Math.max(1f, height) : 0;
            float follow = 1 - (float) Math.exp(-elapsed * 11);
            pointerX += (targetX - pointerX) * follow;
            pointerY += (targetY - pointerY) * follow;
            CrystalScene.render(graphics, bounds, pointerX, pointerY, idlePhase, impulse);
            renderSwatches(graphics, bounds, mouseX, mouseY, alpha);
        }

        renderHeading(graphics, alpha);
        renderDividers(graphics, alpha);
        fadeWidgets(alpha);
        super.render(graphics, mouseX, mouseY, delta);
        renderFooter(graphics, mouseX, mouseY, alpha);
        renderChristmasToggle(graphics, mouseX, mouseY, alpha);
        com.example.darkiridium.client.visual.MerryChristmas.drawMainMenuOverlay(graphics, width, height, alpha);
    }

    private void renderChristmasToggle(GuiGraphics graphics, int mouseX, int mouseY, float alpha) {
        boolean active = com.example.darkiridium.client.visual.MerryChristmas.isActive();
        Component label = IridiumUi.tr("darkiridium.christmas.menu_chip");
        float size = height >= 300 ? .75f : .66f;
        float textW = IridiumUi.bounds(label, MENU_BODY).width() * size;
        int rightMargin = layout.showScene() ? layout.left() : 12;
        xmasWidth = Math.round(textW + 16);
        xmasHeight = height >= 300 ? 16 : 13;
        xmasX = width - rightMargin - xmasWidth;
        xmasY = Math.max(8, layout.top());
        xmasHovered = inside(mouseX, mouseY, xmasX, xmasY, xmasWidth, xmasHeight);
        int bg = active ? IridiumUi.blend(MainMenuStyle.SURFACE, 0xFFF5C76B, .22f)
                : xmasHovered ? MainMenuStyle.RAISED : MainMenuStyle.SURFACE;
        int border = active ? 0xFFF5C76B : xmasHovered ? MainMenuStyle.CONTROL_BORDER : MainMenuStyle.DIVIDER;
        IridiumUi.surface(graphics, xmasX, xmasY, xmasWidth, xmasHeight, IridiumUi.opacity(bg, alpha * .92f));
        IridiumUi.outline(graphics, xmasX, xmasY, xmasWidth, xmasHeight, IridiumUi.opacity(border, alpha));
        int ink = active ? 0xFFF5C76B : xmasHovered ? MainMenuStyle.TEXT : MainMenuStyle.SECONDARY;
        IridiumUi.label(graphics, label, xmasX + 8, xmasY + (xmasHeight - 7) / 2f, size, IridiumUi.opacity(ink, alpha), MENU_BODY);
    }

    private CrystalScene.SceneBounds sceneBounds() {
        return CrystalScene.bounds(width, height, layout.left() + layout.width() + 24);
    }

    private void renderDividers(GuiGraphics graphics, float alpha) {
        if (layout.gap() < 4) return;
        int color = IridiumUi.opacity(MainMenuStyle.DIVIDER, alpha * .55f);
        int left = layout.left();
        int right = left + layout.width();
        if (layout.secondaryStart() > 0) {
            int y = layout.dividerY(layout.secondaryStart());
            graphics.fill(left, y, right, y + 1, color);
        }
        if (layout.exitStart() > 0) {
            int y = layout.dividerY(layout.exitStart());
            graphics.fill(left, y, right, y + 1, color);
        }
    }

    private void renderSwatches(GuiGraphics graphics, CrystalScene.SceneBounds bounds, int mouseX, int mouseY, float alpha) {
        SwatchLayout swatches = swatchLayout(bounds);
        if (!swatches.visible()) return;
        CrystalPalette selected = CrystalPalette.selected();
        CrystalPalette hovered = null;
        CrystalPalette[] palettes = CrystalPalette.values();
        for (int i = 0; i < palettes.length; i++) {
            CrystalPalette palette = palettes[i];
            int sx = swatches.itemX(i);
            int sy = swatches.y();
            int size = swatches.size();
            boolean isSelected = palette == selected;
            boolean isHovered = inside(mouseX, mouseY, sx - 2, sy - 2, size + 4, size + 4);
            if (isHovered) hovered = palette;
            if (isSelected) {
                IridiumUi.outline(graphics, sx - 2, sy - 2, size + 4, size + 4,
                        IridiumUi.opacity(MainMenuStyle.VIOLET, alpha));
            }
            IridiumUi.surface(graphics, sx, sy, size, size, IridiumUi.opacity(palette.body(), alpha));
            if (!isSelected) {
                int border = isHovered ? MainMenuStyle.CONTROL_BORDER : MainMenuStyle.DIVIDER;
                IridiumUi.outline(graphics, sx, sy, size, size, IridiumUi.opacity(border, alpha));
            }
        }
        if (hovered != null && swatches.y() + swatches.size() + 14 < layout.footer()) {
            Component name = IridiumUi.tr("darkiridium.crystal.palette." + hovered.id());
            float labelScale = height >= 300 ? .72f : .64f;
            float labelWidth = IridiumUi.bounds(name, MENU_BODY).width() * labelScale;
            IridiumUi.label(graphics, name, bounds.centerX() - labelWidth / 2f,
                    swatches.y() + swatches.size() + 5, labelScale,
                    IridiumUi.opacity(MainMenuStyle.SECONDARY, alpha), MENU_BODY);
        }
    }

    private CrystalPalette swatchAt(CrystalScene.SceneBounds bounds, double mouseX, double mouseY) {
        SwatchLayout swatches = swatchLayout(bounds);
        if (!swatches.visible()) return null;
        CrystalPalette[] palettes = CrystalPalette.values();
        for (int i = 0; i < palettes.length; i++) {
            int sx = swatches.itemX(i);
            if (inside(mouseX, mouseY, sx - 3, swatches.y() - 3, swatches.size() + 6, swatches.size() + 6)) {
                return palettes[i];
            }
        }
        return null;
    }

    private SwatchLayout swatchLayout(CrystalScene.SceneBounds bounds) {
        int size = height >= 300 ? 12 : 10;
        int gap = height >= 300 ? 8 : 6;
        int count = CrystalPalette.values().length;
        int totalWidth = count * size + (count - 1) * gap;
        int y = Math.min(layout.footer() - size - 6, Math.round(bounds.centerY() + bounds.size() * 1.46f));
        boolean visible = bounds.width() >= totalWidth + 24
                && y >= Math.round(bounds.centerY() + bounds.size() * 1.12f)
                && y + size < layout.footer() - 4;
        int startX = Math.round(bounds.centerX() - totalWidth / 2f);
        return new SwatchLayout(startX, y, size, gap, visible);
    }

    private record SwatchLayout(int startX, int y, int size, int gap, boolean visible) {
        int itemX(int index) { return startX + index * (size + gap); }
    }

    private void renderHeading(GuiGraphics graphics, float alpha) {
        int logo = layout.logo();
        int titleOffset = logo + 10;
        var ink = IridiumUi.bounds(title, MENU_HEADING);
        float scale = Math.min(height >= 300 ? 1.86f : 1.43f,
                Math.max(1, layout.width() - titleOffset) / Math.max(1, ink.width()));
        CrystalPalette palette = CrystalPalette.selected();
        float logoPulse = .45f + .25f * (float) Math.sin(idlePhase * 1.4f);
        int logoTint = IridiumUi.blend(palette.body(), palette.highlight(), logoPulse);
        IridiumUi.menuLogo(graphics, layout.left(), layout.top(), logo, IridiumUi.opacity(logoTint, alpha));
        IridiumUi.shimmerLabel(graphics, "Dark ", "Iridium", layout.left() + titleOffset,
                layout.top() + (logo - ink.height() * scale) / 2, scale,
                MainMenuStyle.TEXT, palette, idlePhase, alpha, MENU_HEADING);
        float editionScale = Math.min(height >= 300 ? .85f : .73f,
                layout.width() / Math.max(1, IridiumUi.bounds(EDITION, MENU_BODY).width()));
        IridiumUi.label(graphics, EDITION, layout.left(), layout.top() + logo + 8, editionScale,
                IridiumUi.opacity(MainMenuStyle.SECONDARY, alpha), MENU_BODY);
    }

    private void renderFooter(GuiGraphics graphics, int mouseX, int mouseY, float alpha) {
        var manager = AccountManager.get();
        var profile = IridiumUi.text(manager.isOffline() ? minecraft.getUser().getName() : manager.launcherName());
        var status = IridiumUi.tr(manager.isOffline() ? "darkiridium.menu.profile.offline" : "darkiridium.menu.profile.launcher");
        float size = height >= 300 ? .75f : .66f;
        int left = layout.left(), y = layout.footer();
        int rightMargin = layout.showScene() ? left : 12;
        int headSize = height >= 300 ? 10 : 8;

        float versionWidth = IridiumUi.bounds(VERSION, MENU_BODY).width() * size;
        float versionX = width - rightMargin - versionWidth;

        Component galleryLabel = IridiumUi.tr("darkiridium.screenshots.short");
        float galleryLabelW = IridiumUi.bounds(galleryLabel, MENU_BODY).width() * size;
        int gPad = 14;
        galleryWidth = Math.round(galleryLabelW + gPad + 8);
        galleryHeight = headSize + 5;
        galleryX = Math.round(versionX - 10 - galleryWidth);
        galleryY = y - 3;

        float statusWidth = IridiumUi.bounds(status, MENU_BODY).width() * size;
        float profileRoom = Math.max(1, galleryX - left - statusWidth - 42);
        float profileRawWidth = IridiumUi.bounds(profile, MENU_BODY).width();
        float profileScale = Math.min(size, profileRoom / Math.max(1, profileRawWidth));
        float profileDrawnWidth = profileRawWidth * profileScale;
        float statusX = left + 24 + profileDrawnWidth;

        profileX = left - 5;
        profileY = y - 3;
        profileWidth = Math.round(statusX + statusWidth - left + 10);
        profileHeight = headSize + 5;
        profileHovered = inside(mouseX, mouseY, profileX, profileY, profileWidth, profileHeight);
        if (profileHovered) {
            IridiumUi.surface(graphics, profileX, profileY, profileWidth, profileHeight,
                    IridiumUi.opacity(MainMenuStyle.SURFACE, alpha));
            IridiumUi.outline(graphics, profileX, profileY, profileWidth, profileHeight,
                    IridiumUi.opacity(MainMenuStyle.DIVIDER, alpha));
        }

        int primary = IridiumUi.opacity(MainMenuStyle.TEXT, alpha);
        int secondary = IridiumUi.opacity(profileHovered ? MainMenuStyle.TEXT : MainMenuStyle.SECONDARY, alpha);
        renderPlayerHead(graphics, left, y - 1, headSize, alpha);
        IridiumUi.label(graphics, profile, left + 16, y, profileScale, primary, MENU_BODY);
        IridiumUi.label(graphics, status, statusX, y, size, secondary, MENU_BODY);

        if (SodiumInstaller.isRestartRequired()) {
            Component ready = IridiumUi.tr("darkiridium.menu.sodium_ready");
            float readyWidth = IridiumUi.bounds(ready, MENU_BODY).width() * size;
            int badgeIcon = headSize - 1;
            float readyX = galleryX - 12 - readyWidth;
            float iconX = readyX - badgeIcon - 4;
            if (iconX >= profileX + profileWidth + 12) {
                int success = IridiumUi.opacity(MainMenuStyle.SUCCESS, alpha);
                IridiumUi.icon(graphics, "check", Math.round(iconX), y, badgeIcon, success);
                IridiumUi.label(graphics, ready, readyX, y, size, success, MENU_BODY);
            }
        }

        if (galleryX >= profileX + profileWidth + 8) {
            galleryHovered = inside(mouseX, mouseY, galleryX, galleryY, galleryWidth, galleryHeight);
            if (galleryHovered) {
                IridiumUi.surface(graphics, galleryX, galleryY, galleryWidth, galleryHeight,
                        IridiumUi.opacity(MainMenuStyle.SURFACE, alpha));
                IridiumUi.outline(graphics, galleryX, galleryY, galleryWidth, galleryHeight,
                        IridiumUi.opacity(MainMenuStyle.DIVIDER, alpha));
            }
            int gColor = IridiumUi.opacity(galleryHovered ? MainMenuStyle.TEXT : MainMenuStyle.SECONDARY, alpha);
            IridiumUi.icon(graphics, "layers", galleryX + 4, y, headSize - 1, gColor);
            IridiumUi.label(graphics, galleryLabel, galleryX + headSize + 6, y, size, gColor, MENU_BODY);
        } else {
            galleryWidth = 0;
            galleryHovered = false;
        }

        IridiumUi.label(graphics, VERSION, versionX, y, size, IridiumUi.opacity(MainMenuStyle.SECONDARY, alpha), MENU_BODY);
    }

    private void renderPlayerHead(GuiGraphics graphics, int x, int y, int size, float alpha) {
        GameProfile gameProfile = minecraft.getGameProfile();
        String key = gameProfile.id() + ":" + gameProfile.name();
        if (!key.equals(skinKey)) {
            skinKey = key;
            skinLookup = minecraft.getSkinManager() != null
                    ? minecraft.getSkinManager().createLookup(gameProfile, true)
                    : () -> DefaultPlayerSkin.get(gameProfile);
        }
        PlayerSkin skin = skinLookup.get();
        if (skin != null) {
            PlayerFaceRenderer.draw(graphics, skin, x, y, size, IridiumUi.opacity(0xFFFFFFFF, alpha));
        } else {
            IridiumUi.icon(graphics, "account", x, y, size, IridiumUi.opacity(MainMenuStyle.SECONDARY, alpha));
        }
    }

    private void playChime() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 0.82f, 0.18f));
    }

    private static boolean inside(double px, double py, int x, int y, int w, int h) {
        return px >= x && px < x + w && py >= y && py < y + h;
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
