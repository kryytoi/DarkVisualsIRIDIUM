package com.example.darkiridium.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.sounds.SoundManager;
import org.lwjgl.glfw.GLFW;

/** Keeps vanilla activation and narration, replacing its click with one quiet amethyst chime. */
public final class IridiumButton extends Button {
    public enum Tone { PRIMARY, SURFACE, QUIET, DANGER }
    private final String icon;
    private final Tone tone;
    private float hover;
    private long lastFrame;
    private boolean iconOnly;
    private boolean mainMenu;
    private boolean armed;
    private float press;

    public IridiumButton(int x, int y, int width, int height, Component label, String icon,
                         Tone tone, Runnable action) {
        super(x, y, width, height, IridiumUi.styled(label), button -> action.run(), DEFAULT_NARRATION);
        this.icon = icon;
        this.tone = tone;
    }

    public IridiumButton iconOnly(Component accessibleLabel) {
        iconOnly = true;
        setMessage(IridiumUi.styled(accessibleLabel));
        return this;
    }

    public String icon() { return icon; }

    IridiumButton inMainMenu() {
        mainMenu = true;
        return this;
    }

    @Override
    public void playDownSound(SoundManager soundManager) {
        soundManager.play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 0.82f, 0.18f));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!mainMenu) return super.mouseClicked(event, doubleClick);
        if (!active || event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT || !isMouseOver(event.x(), event.y())) return false;
        armed = true;
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (!mainMenu) return super.mouseReleased(event);
        if (!armed || event.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        armed = false;
        if (active && isMouseOver(event.x(), event.y())) {
            playDownSound(Minecraft.getInstance().getSoundManager());
            onPress(event);
        }
        return true;
    }

    @Override
    protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float elapsed = lastFrame == 0 ? 0 : Math.min((now - lastFrame) / 1_000_000_000f, 0.05f);
        lastFrame = now;
        float target = active && isHoveredOrFocused() ? 1 : 0;
        if (mainMenu) {
            hover += ((active && isHovered() ? 1 : 0) - hover) * (1 - (float) Math.exp(-elapsed * 23));
            renderMainMenu(graphics, elapsed);
            return;
        }
        hover += (target - hover) * Math.min(1, elapsed * 16);
        int surface = IridiumUi.SURFACE;
        int raised = IridiumUi.SURFACE_HIGH;
        int primary = IridiumUi.PRIMARY;
        int base = tone == Tone.PRIMARY ? primary : surface;
        int over = tone == Tone.PRIMARY ? IridiumUi.blend(primary, IridiumUi.TEXT, .18f) : raised;
        int foreground = tone == Tone.PRIMARY ? IridiumUi.ON_PRIMARY
                : tone == Tone.DANGER ? IridiumUi.ERROR : IridiumUi.TEXT;
        if (!active) foreground = IridiumUi.MUTED;
        int background = !active ? surface : IridiumUi.blend(base, over, hover);
        if (tone == Tone.QUIET) background = IridiumUi.opacity(raised, active ? hover : 0);
        IridiumUi.surface(graphics, getX(), getY(), width, height, IridiumUi.opacity(background, alpha));
        if (tone == Tone.SURFACE) {
            IridiumUi.outline(graphics, getX(), getY(), width, height,
                    IridiumUi.opacity(IridiumUi.OUTLINE, alpha * (0.4f + hover * 0.6f)));
        }
        if (tone == Tone.DANGER) {
            IridiumUi.outline(graphics, getX(), getY(), width, height,
                    IridiumUi.opacity(IridiumUi.blend(IridiumUi.OUTLINE, IridiumUi.ERROR, hover * 0.5f), alpha));
        }
        if (active && isFocused()) {
            IridiumUi.outline(graphics, getX() - 2, getY() - 2, width + 4, height + 4,
                    IridiumUi.opacity(IridiumUi.FOCUS, alpha));
        }
        foreground = IridiumUi.opacity(foreground, alpha);
        int iconSize = Math.min(16, height - 2);
        if (iconOnly || getMessage().getString().isEmpty()) {
            IridiumUi.icon(graphics, icon, getX() + (width - iconSize) / 2,
                    getY() + (height - iconSize) / 2, iconSize, foreground);
        } else {
            var ink = IridiumUi.bounds(getMessage());
            float scale = Math.clamp((width - 48f) / Math.max(1, ink.width()), 0.65f, 1f);
            IridiumUi.icon(graphics, icon, getX() + 12, getY() + (height - iconSize) / 2, iconSize, foreground);
            IridiumUi.label(graphics, getMessage(), getX() + 36, getY() + (height - ink.height() * scale) / 2f,
                    scale, foreground);
        }
    }

    private void renderMainMenu(GuiGraphics graphics, float elapsed) {
        boolean primary = tone == Tone.PRIMARY;
        boolean quiet = tone == Tone.QUIET;
        boolean danger = tone == Tone.DANGER;
        boolean held = armed && active && isHovered();
        press += ((held ? 1 : 0) - press) * (1 - (float) Math.exp(-elapsed * 30));

        boolean keyboardFocus = isFocused() && active && !Minecraft.getInstance().getLastInputType().isMouse();
        float highlight = keyboardFocus ? 1 : hover;
        int base = primary ? IridiumUi.blend(MainMenuStyle.RAISED, MainMenuStyle.VIOLET, .73f)
                : (quiet || danger) ? MainMenuStyle.SURFACE : MainMenuStyle.RAISED;
        int over = primary ? MainMenuStyle.VIOLET
                : danger ? IridiumUi.blend(MainMenuStyle.SURFACE, MainMenuStyle.ERROR, .16f)
                : IridiumUi.blend(MainMenuStyle.RAISED, MainMenuStyle.VIOLET, .12f);
        int fill = IridiumUi.blend(IridiumUi.blend(base, over, highlight), MainMenuStyle.BACKGROUND, .21f * press);
        int ink = !active ? IridiumUi.blend(MainMenuStyle.SECONDARY, MainMenuStyle.BACKGROUND, .35f)
                : primary ? MainMenuStyle.BACKGROUND
                : danger ? IridiumUi.blend(MainMenuStyle.SECONDARY, MainMenuStyle.ERROR, highlight)
                : IridiumUi.blend(quiet ? MainMenuStyle.SECONDARY : MainMenuStyle.TEXT, MainMenuStyle.TEXT, highlight);
        int x = getX(), y = getY();
        float cx = x + width / 2f, cy = y + height / 2f;
        graphics.pose().pushMatrix();
        graphics.pose().translate(cx, cy);
        graphics.pose().scale(1 - .025f * press);
        graphics.pose().translate(-cx, -cy);
        IridiumUi.surface(graphics, x, y, width, height, IridiumUi.opacity(fill, alpha));
        if (!primary) {
            int border = danger ? IridiumUi.blend(MainMenuStyle.DIVIDER, MainMenuStyle.ERROR, .45f * highlight)
                    : MainMenuStyle.DIVIDER;
            IridiumUi.outline(graphics, x, y, width, height,
                    IridiumUi.opacity(border, alpha * (.22f + .33f * highlight)));
        }
        int iconSize = Math.min(14, height - 3);
        int padding = height < 22 ? 8 : 12;
        int textX = x + padding + iconSize + 10;
        int foreground = IridiumUi.opacity(ink, alpha);
        IridiumUi.icon(graphics, icon, x + padding, y + (height - iconSize) / 2, iconSize, foreground);
        var face = primary ? IridiumUi.Face.MENU_HEADING : IridiumUi.Face.MENU_BODY;
        var bounds = IridiumUi.bounds(getMessage(), face);
        float scale = Math.min(height >= 26 ? 1.03f : .91f,
                Math.max(1, width - (textX - x) - padding) / Math.max(1, bounds.width()));
        IridiumUi.label(graphics, getMessage(), textX, y + (height - bounds.height() * scale) / 2, scale, foreground, face);
        graphics.pose().popMatrix();

        if (keyboardFocus) {
            IridiumUi.outline(graphics, x - 2, y - 2, width + 4, height + 4,
                    IridiumUi.opacity(MainMenuStyle.VIOLET, alpha));
        }
    }
}
