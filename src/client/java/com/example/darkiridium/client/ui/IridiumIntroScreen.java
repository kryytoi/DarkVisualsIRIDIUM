package com.example.darkiridium.client.ui;

import com.example.darkiridium.Darkiridium;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import org.lwjgl.glfw.GLFW;

/** A single startup reveal; time begins only after Minecraft's resource-loading overlay clears. */
public final class IridiumIntroScreen extends Screen {
    private static boolean started;
    private final Screen destination;
    private long lastFrame;
    private float elapsed;
    private boolean finished;
    private static final float DURATION = 4.8f;

    private IridiumIntroScreen(Screen destination) {
        super(IridiumUi.text("Dark Iridium"));
        this.destination = destination;
    }

    public static Screen initialMenu() {
        Screen menu = new DarkIridiumMainMenu();
        if (started) return menu;
        started = true;
        if (!IridiumWelcomeScreen.completed()) return new IridiumWelcomeScreen(menu);
        return new IridiumIntroScreen(menu);
    }

    public float elapsedSeconds() {
        return elapsed;
    }

    @Override
    public void tick() {
        if (elapsed >= DURATION) finish();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        IridiumUi.background(graphics,width,height);
        if (minecraft.getOverlay() != null) {
            lastFrame = 0;
            return;
        }
        long now = System.nanoTime();
        if (lastFrame != 0) elapsed += Math.min((now - lastFrame) / 1_000_000_000f, 0.10f);
        lastFrame = now;
        float time = elapsed;
        float opacity = 1 - ease(Math.clamp((time - 4.0f) / 0.8f, 0, 1));
        float settle = ease(Math.clamp(time / 2.8f, 0, 1));
        int size = Math.round(Math.min(height * 0.50f, width * 0.34f) * (1.22f - settle * 0.22f));
        int x = (width - size) / 2, y = Math.round(height * 0.43f - size / 2f);
        float outlineAlpha = ease(Math.clamp((time - 0.15f) / 0.9f, 0, 1)) * opacity;
        graphics.blit(RenderPipelines.GUI_TEXTURED, Darkiridium.id("textures/gui/logo_outline.png"),
                x, y, 0, 0, size, size, 320, 320, 320, 320,
                IridiumUi.opacity(IridiumUi.ACCENT, outlineAlpha * 0.8f));
        float reveal = ease(Math.clamp((time - 1.0f) / 1.65f, 0, 1));
        int revealTop = y + Math.round(size * (1 - reveal));
        if (reveal > 0) {
            graphics.enableScissor(x - 2, revealTop, x + size + 2, y + size + 2);
            IridiumUi.logo(graphics, x, y, size, IridiumUi.opacity(IridiumUi.TEXT, opacity));
            graphics.disableScissor();
        }
        float textAlpha = ease(Math.clamp((time - 2.5f) / 0.6f, 0, 1)) * opacity;
        float textScale=height<240?1.5f:2f;
        IridiumUi.label(graphics,title,(width-IridiumUi.bounds(title,IridiumUi.Face.BOLD).width()*textScale)/2,
                y+size+20,textScale,IridiumUi.opacity(IridiumUi.TEXT,textAlpha),IridiumUi.Face.BOLD);
        IridiumUi.centered(graphics, IridiumUi.tr("darkiridium.intro.skip"), width / 2f,
                height - 24, 0.75f, IridiumUi.opacity(IridiumUi.MUTED, opacity * 0.7f));
    }

    public static float ease(float progress) {
        float inverse = 1 - progress;
        return 1 - inverse * inverse * inverse;
    }

    private void finish() {
        if (finished) return;
        finished = true;
        minecraft.setScreen(destination);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_ENTER
                || event.key() == GLFW.GLFW_KEY_SPACE) {
            finish();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        finish();
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        // The reveal renders its own opaque backdrop.
    }

    @Override
    public void onClose() { finish(); }

    @Override
    public boolean isPauseScreen() { return false; }
}
