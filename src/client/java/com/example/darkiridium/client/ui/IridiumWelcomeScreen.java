package com.example.darkiridium.client.ui;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.clickgui.ClickGuiKeybind;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Path;

public final class IridiumWelcomeScreen extends Screen {
    private static final float SETUP_START = 1.45f;
    private static final int NOTICE_LINE_HEIGHT = 12;
    private final Screen menu;
    private long lastFrame;
    private float elapsed;
    private boolean captureKey, saveFailed, setupVisible;
    private int left, panelTop, contentWidth, noticeY;
    private float noticeScale;
    private IridiumButton keyButton, languageButton, fontButton, finishButton;

    IridiumWelcomeScreen(Screen menu) {
        super(IridiumUi.tr("darkiridium.welcome.greeting"));
        this.menu = menu;
    }

    private static Path marker() {
        return FabricLoader.getInstance().getConfigDir().resolve("darkiridium/welcome-complete");
    }

    public static boolean completed() { return Files.isRegularFile(marker()); }

    @Override protected void init() {
        contentWidth = Math.max(25, Math.min(380, width - 24));
        left = (width - contentWidth) / 2;
        int buttonHeight = height >= 250 ? 28 : height >= 172 ? 21 : 16;
        int gap = height >= 250 ? 8 : 4;
        noticeScale = height >= 235 ? 1 : height >= 172 ? .86f : .7f;
        int noticeWidth = noticeWidth();
        int noticeHeight = (int) Math.ceil(font.split(IridiumUi.tr("darkiridium.welcome.notice"), noticeWidth).size() * NOTICE_LINE_HEIGHT * noticeScale);
        int headingHeight = height >= 250 ? 35 : 25;
        int panelHeight = headingHeight + 4 * buttonHeight + 4 * gap + noticeHeight + 14;
        panelTop = Math.max(6, Math.min(height - panelHeight - 6, (height - panelHeight) / 2 + 20));
        keyButton = control(panelTop + headingHeight, buttonHeight, keyLabel(), "settings", IridiumButton.Tone.SURFACE, () -> {
            captureKey = true;
            keyButton.setMessage(IridiumUi.tr("darkiridium.welcome.press_key"));
        });
        languageButton = control(keyButton.getY() + buttonHeight + gap, buttonHeight, languageLabel(), "world", IridiumButton.Tone.SURFACE,
                () -> minecraft.setScreen(new LanguageSelectScreen(this, minecraft.options, minecraft.getLanguageManager())));
        fontButton = control(languageButton.getY() + buttonHeight + gap,buttonHeight,IridiumUi.tr("darkiridium.font.title"),
                "type",IridiumButton.Tone.SURFACE,()->minecraft.setScreen(new UiFontScreen(this)));
        noticeY = fontButton.getY() + buttonHeight + gap + 2;
        finishButton = control(noticeY + noticeHeight + gap + 2, buttonHeight, IridiumUi.tr("darkiridium.welcome.skip"),
                "check", IridiumButton.Tone.PRIMARY, this::finish);
        updateControls(setupVisible ? 1 : 0);
    }

    private int noticeWidth() { return Math.max(1, (int) ((contentWidth - 24) / noticeScale)); }

    private IridiumButton control(int y, int height, Component label, String icon, IridiumButton.Tone tone, Runnable action) {
        return addRenderableWidget(new IridiumButton(left + 12, y, Math.max(1, contentWidth - 24), height, label, icon, tone, action));
    }

    private Component keyLabel() { return IridiumUi.tr("darkiridium.welcome.bind", ClickGuiKeybind.keyName()); }
    private Component languageLabel() {
        var languages = minecraft.getLanguageManager();
        var language = languages.getLanguages().get(languages.getSelected());
        return IridiumUi.tr("darkiridium.welcome.language", language == null ? languages.getSelected() : language.toComponent());
    }
    private void updateControls(float progress) {
        updateControl(keyButton, progress);
        updateControl(languageButton, progress);
        updateControl(fontButton, progress);
        updateControl(finishButton, progress);
    }
    private void updateControl(IridiumButton button, float progress) {
        button.visible = progress > 0;
        button.active = progress >= 1;
        button.setAlpha(progress);
    }
    public float elapsedSeconds() { return elapsed; }
    @Override public boolean keyPressed(KeyEvent event) {
        if (captureKey) {
            captureKey = false;
            if (event.key() != GLFW.GLFW_KEY_ESCAPE) ClickGuiKeybind.assign(event, minecraft.options);
            keyButton.setMessage(keyLabel());
            return true;
        }
        return super.keyPressed(event);
    }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        IridiumUi.background(graphics,width,height);
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        if (minecraft.getOverlay() != null) { lastFrame = 0; return; }
        long now = System.nanoTime();
        if (lastFrame != 0) elapsed += Math.min((now - lastFrame) * 1e-9f, .1f);
        lastFrame = now;
        float setup = transition((elapsed - SETUP_START) / .72f);
        setupVisible |= setup >= 1;
        drawGreeting(graphics, transition((elapsed - 1.23f) / .89f));
        updateControls(setup);
        if (setup <= 0) return;
        float lift = (1 - setup) * 12;
        graphics.pose().pushMatrix();
        graphics.pose().translate(0, lift);
        try {
            int bottom = finishButton.getY() + finishButton.getHeight() + 12;
            IridiumUi.surface(graphics, left, panelTop, contentWidth, bottom - panelTop, IridiumUi.opacity(IridiumUi.SURFACE, setup));
            IridiumUi.outline(graphics, left, panelTop, contentWidth, bottom - panelTop, IridiumUi.opacity(IridiumUi.OUTLINE, setup));
            var invite = IridiumUi.tr("darkiridium.welcome.invite");
            float fit = Math.min(1.18f, (contentWidth - 24f) / Math.max(1, IridiumUi.bounds(invite,IridiumUi.Face.BOLD).width()));
            IridiumUi.label(graphics, invite, left + 12, panelTop + 12, fit, IridiumUi.opacity(IridiumUi.TEXT, setup),IridiumUi.Face.BOLD);
            var notice = IridiumUi.tr("darkiridium.welcome.notice");
            graphics.pose().pushMatrix();
            graphics.pose().translate(left + 12, noticeY);
            graphics.pose().scale(noticeScale, noticeScale);
            int y = 0;
            for (var text : font.split(notice, noticeWidth())) {
                graphics.drawString(font, text, 0, y, IridiumUi.opacity(IridiumUi.SECONDARY, setup), false);
                y += NOTICE_LINE_HEIGHT;
            }
            graphics.pose().popMatrix();
            if (saveFailed) IridiumUi.centered(graphics, IridiumUi.tr("darkiridium.clickgui.write_error"), width / 2f, bottom + 4, .8f, IridiumUi.ERROR);
            super.render(graphics, mouseX, Math.round(mouseY - lift), delta);
        } finally { graphics.pose().popMatrix(); }
    }

    private void drawGreeting(GuiGraphics graphics, float setup) {
        var greeting = IridiumUi.tr("darkiridium.welcome.greeting");
        var face = IridiumUi.Face.DISPLAY;
        var ink = IridiumUi.bounds(greeting, face);
        float scale = Math.min(2.1f - setup * .93f, (width - 28f) / Math.max(1, ink.width()));
        float y = height * .45f - ink.height() * scale / 2;
        float compactOpacity = Math.clamp((panelTop - 9) / Math.max(1, ink.height() * scale), 0, 1);
        y += (Math.max(6, panelTop - ink.height() * scale - 14) - y) * setup;
        float x = width / 2f - (ink.left() + ink.width() / 2) * scale;
        float advance = 0;
        int i = 0;
        String word = greeting.getString();
        for (int offset = 0; offset < word.length(); i++) {
            int codePoint = word.codePointAt(offset);
            offset += Character.charCount(codePoint);
            float rise = transition((elapsed - .08f - i * .082f) / .62f);
            int alpha = IridiumUi.opacity(IridiumUi.TEXT, rise * (1 - setup * (1 - compactOpacity)));
            if ((alpha >>> 24) > 0) {
                graphics.pose().pushMatrix();
                graphics.pose().translate(x + advance * scale, y - ink.top() * scale + (1 - rise) * 15);
                graphics.pose().scale(scale, scale);
                graphics.drawString(font, IridiumUi.styled(IridiumUi.text(Character.toString(codePoint)), face), 0, 0, alpha, false);
                graphics.pose().popMatrix();
            }
            advance += IridiumUi.advance(codePoint, face);
        }
    }

    private static float transition(float t) {
        t = Math.clamp(t, 0, 1);
        return t * t * t * (t * (6 * t - 15) + 10);
    }

    private void finish() {
        try {
            Path path = marker();
            Files.createDirectories(path.getParent());
            try { Files.createFile(path); }
            catch (FileAlreadyExistsException existing) { if (!Files.isRegularFile(path)) throw existing; }
            minecraft.setScreen(menu);
        } catch (IOException failure) {
            saveFailed = true;
            Darkiridium.LOGGER.warn("Could not save completion of first-run setup", failure);
        }
    }
}
