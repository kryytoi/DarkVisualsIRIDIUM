package com.example.darkiridium.client.ui;

import com.example.darkiridium.Darkiridium;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/** In-game screenshot browser with preview, deletion, folder opening and clipboard image copy. */
public final class ScreenshotGalleryScreen extends Screen {
    private static final Identifier PREVIEW_TEXTURE = Darkiridium.id("screenshot_preview");
    private final Screen parent;
    private final SmoothScroll scroll = new SmoothScroll();
    private final List<Path> files = new ArrayList<>();
    private int selected = -1;
    private boolean textured;
    private int texW, texH;
    private String statusKey;
    private boolean statusError;
    private int left, top, panelW, panelH, listX, listY, listW, listH, previewX, previewY, previewW, previewH;
    private int rowH = 22;
    private IridiumButton copyButton, folderButton, deleteButton;

    public ScreenshotGalleryScreen(Screen parent) {
        super(IridiumUi.tr("darkiridium.screenshots.title"));
        this.parent = parent;
    }

    static List<Path> listScreenshots(Path directory) {
        if (directory == null || !Files.isDirectory(directory)) return List.of();
        try (var stream = Files.list(directory)) {
            return stream.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
                    .sorted(Comparator.comparingLong(ScreenshotGalleryScreen::modifiedMillis).reversed())
                    .toList();
        } catch (IOException failure) {
            Darkiridium.LOGGER.warn("Could not list screenshots", failure);
            return List.of();
        }
    }

    private static long modifiedMillis(Path path) {
        try { return Files.getLastModifiedTime(path).toMillis(); }
        catch (IOException e) { return 0L; }
    }

    private Path screenshotsDir() {
        return minecraft.gameDirectory.toPath().resolve("screenshots");
    }

    @Override
    protected void init() {
        panelW = Math.min(540, width - 24);
        panelH = Math.min(340, height - 24);
        left = (width - panelW) / 2;
        top = (height - panelH) / 2;
        listX = left + 14;
        listY = top + 44;
        listW = Math.max(110, Math.round((panelW - 40) * 0.36f));
        listH = panelH - 94;
        previewX = listX + listW + 12;
        previewY = listY;
        previewW = left + panelW - 14 - previewX;
        previewH = listH;

        reloadFiles();

        int btnY = top + panelH - 36;
        int btnW = Math.max(58, (panelW - 44) / 4);
        int gap = 6;
        copyButton = addRenderableWidget(new IridiumButton(left + 14, btnY, btnW, 24,
                IridiumUi.tr("darkiridium.screenshots.copy"), "check", IridiumButton.Tone.PRIMARY, this::copySelected));
        folderButton = addRenderableWidget(new IridiumButton(left + 14 + btnW + gap, btnY, btnW, 24,
                IridiumUi.tr("darkiridium.screenshots.folder"), "layers", IridiumButton.Tone.SURFACE, this::openFolder));
        deleteButton = addRenderableWidget(new IridiumButton(left + 14 + (btnW + gap) * 2, btnY, btnW, 24,
                IridiumUi.tr("darkiridium.clickgui.delete"), "delete", IridiumButton.Tone.DANGER, this::deleteSelected));
        addRenderableWidget(new IridiumButton(left + panelW - 14 - btnW, btnY, btnW, 24,
                IridiumUi.tr("gui.back"), "back", IridiumButton.Tone.QUIET, this::onClose));

        updateButtons();
    }

    private void reloadFiles() {
        Path previous = selected >= 0 && selected < files.size() ? files.get(selected) : null;
        files.clear();
        files.addAll(listScreenshots(screenshotsDir()));
        if (files.isEmpty()) {
            selected = -1;
            releasePreview();
        } else {
            int restored = previous == null ? -1 : files.indexOf(previous);
            select(restored >= 0 ? restored : 0);
        }
        scroll.resize(files.size() * rowH, listH);
    }

    private void select(int index) {
        if (index < 0 || index >= files.size()) {
            selected = -1;
            releasePreview();
            updateButtons();
            return;
        }
        selected = index;
        statusKey = null;
        releasePreview();
        Path file = files.get(index);
        try (InputStream in = Files.newInputStream(file)) {
            NativeImage image = NativeImage.read(in);
            texW = image.getWidth();
            texH = image.getHeight();
            minecraft.getTextureManager().register(PREVIEW_TEXTURE, new DynamicTexture(() -> "Iridium Screenshot", image));
            textured = true;
        } catch (Exception failure) {
            Darkiridium.LOGGER.warn("Could not load screenshot preview {}", file, failure);
        }
        updateButtons();
    }

    private void updateButtons() {
        boolean hasSelection = selected >= 0 && selected < files.size();
        if (copyButton != null) copyButton.active = hasSelection;
        if (deleteButton != null) deleteButton.active = hasSelection;
    }

    private void copySelected() {
        if (selected < 0 || selected >= files.size()) return;
        Path file = files.get(selected).toAbsolutePath().normalize();
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.contains("win")) {
            CompletableFuture.runAsync(() -> copyOnWindows(file)).whenComplete((ignored, error) -> minecraft.execute(() -> {
                statusError = error != null;
                statusKey = error != null ? "darkiridium.screenshots.copy_error" : "darkiridium.screenshots.copied";
            }));
        } else {
            minecraft.keyboardHandler.setClipboard(file.toString());
            statusError = false;
            statusKey = "darkiridium.screenshots.copied";
        }
    }

    private static void copyOnWindows(Path file) {
        try {
            String escaped = file.toString().replace("'", "''");
            String script = "Add-Type -AssemblyName System.Windows.Forms,System.Drawing; "
                    + "$img = [System.Drawing.Image]::FromFile('" + escaped + "'); "
                    + "try { [System.Windows.Forms.Clipboard]::SetImage($img) } finally { $img.Dispose() }";
            Process process = new ProcessBuilder("powershell", "-NoProfile", "-STA", "-Command", script)
                    .redirectErrorStream(true)
                    .start();
            int code = process.waitFor();
            if (code != 0) throw new IllegalStateException("Clipboard exit " + code);
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }

    private void openFolder() {
        try {
            Path dir = screenshotsDir();
            Files.createDirectories(dir);
            Util.getPlatform().openPath(dir);
        } catch (IOException failure) {
            statusError = true;
            statusKey = "darkiridium.clickgui.read_error";
        }
    }

    private void deleteSelected() {
        if (selected < 0 || selected >= files.size()) return;
        try {
            Files.deleteIfExists(files.get(selected));
            statusError = false;
            statusKey = "darkiridium.clickgui.deleted";
            reloadFiles();
        } catch (IOException failure) {
            statusError = true;
            statusKey = "darkiridium.clickgui.write_error";
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0xCC0D0B12);
        var mesh = new GuiMesh(graphics, left - 2, top - 2, panelW + 4, panelH + 4);
        mesh.roundedRect(left, top, panelW, panelH, 8f, MainMenuStyle.BACKGROUND);
        mesh.roundedOutline(left, top, panelW, panelH, 8f, 1f, MainMenuStyle.DIVIDER);
        mesh.roundedRect(listX, listY, listW, listH, 6f, MainMenuStyle.SURFACE);
        mesh.roundedOutline(listX, listY, listW, listH, 6f, 1f, MainMenuStyle.DIVIDER);
        mesh.roundedRect(previewX, previewY, previewW, previewH, 6f, MainMenuStyle.SURFACE);
        mesh.roundedOutline(previewX, previewY, previewW, previewH, 6f, 1f, MainMenuStyle.DIVIDER);
        mesh.submit(graphics);

        IridiumUi.label(graphics, title, left + 16, top + 14, 1.25f, MainMenuStyle.TEXT, IridiumUi.Face.MENU_HEADING);
        Component meta = statusKey != null ? IridiumUi.tr(statusKey)
                : IridiumUi.tr("darkiridium.screenshots.count", files.size());
        int metaColor = statusKey != null ? (statusError ? MainMenuStyle.ERROR : MainMenuStyle.SUCCESS) : MainMenuStyle.SECONDARY;
        float metaW = IridiumUi.bounds(meta).width() * .82f;
        IridiumUi.label(graphics, meta, left + panelW - 16 - metaW, top + 17, .82f, metaColor);

        int offset = Math.round(scroll.update());
        graphics.enableScissor(listX + 2, listY + 2, listX + listW - 2, listY + listH - 2);
        try {
            if (files.isEmpty()) {
                ClickGuiScreen.fit(graphics, IridiumUi.tr("darkiridium.screenshots.empty"),
                        listX + 10, listY + listH / 2f - 6, .82f, listW - 20, MainMenuStyle.SECONDARY);
            } else {
                for (int i = 0; i < files.size(); i++) {
                    int ry = listY + 4 + i * rowH - offset;
                    if (ry + rowH < listY || ry > listY + listH) continue;
                    boolean isSelected = i == selected;
                    boolean hovered = mouseX >= listX + 4 && mouseX < listX + listW - 4 && mouseY >= ry && mouseY < ry + rowH - 2;
                    if (isSelected || hovered) {
                        var rowMesh = new GuiMesh(graphics, listX + 2, ry - 1, listW - 4, rowH);
                        rowMesh.roundedRect(listX + 4, ry, listW - 8, rowH - 2, 4f,
                                isSelected ? MainMenuStyle.RAISED : IridiumUi.opacity(MainMenuStyle.RAISED, .55f));
                        if (isSelected) rowMesh.roundedOutline(listX + 4, ry, listW - 8, rowH - 2, 4f, 1f, MainMenuStyle.VIOLET);
                        rowMesh.submit(graphics);
                    }
                    String name = files.get(i).getFileName().toString();
                    ClickGuiScreen.fit(graphics, IridiumUi.text(name), listX + 10, ry + 6, .80f, listW - 20,
                            isSelected ? MainMenuStyle.TEXT : MainMenuStyle.SECONDARY);
                }
            }
        } finally {
            graphics.disableScissor();
        }

        if (textured && texW > 0 && texH > 0) {
            int pad = 8;
            float availW = Math.max(1, previewW - pad * 2);
            float availH = Math.max(1, previewH - pad * 2);
            float scale = Math.min(availW / texW, availH / texH);
            int dw = Math.max(1, Math.round(texW * scale));
            int dh = Math.max(1, Math.round(texH * scale));
            int dx = previewX + (previewW - dw) / 2;
            int dy = previewY + (previewH - dh) / 2;
            graphics.blit(RenderPipelines.GUI_TEXTURED, PREVIEW_TEXTURE, dx, dy, 0, 0, dw, dh,
                    texW, texH, texW, texH);
        } else if (files.isEmpty()) {
            ClickGuiScreen.fit(graphics, IridiumUi.tr("darkiridium.screenshots.empty"),
                    previewX + 16, previewY + previewH / 2f - 6, .9f, previewW - 32, MainMenuStyle.SECONDARY);
        }

        super.render(graphics, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT
                && event.x() >= listX && event.x() < listX + listW && event.y() >= listY && event.y() < listY + listH) {
            int index = (int) ((event.y() - listY - 4 + scroll.position()) / rowH);
            if (index >= 0 && index < files.size()) {
                select(index);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (mouseX >= listX && mouseX < listX + listW && mouseY >= listY && mouseY < listY + listH) {
            scroll.move(-vertical * rowH * 2);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_UP && selected > 0) { select(selected - 1); return true; }
        if (event.key() == GLFW.GLFW_KEY_DOWN && selected + 1 < files.size()) { select(selected + 1); return true; }
        return super.keyPressed(event);
    }

    private void releasePreview() {
        if (textured) {
            minecraft.getTextureManager().release(PREVIEW_TEXTURE);
            textured = false;
        }
    }

    @Override
    public void removed() {
        releasePreview();
        super.removed();
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) { }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void onClose() { minecraft.setScreen(parent); }
}
