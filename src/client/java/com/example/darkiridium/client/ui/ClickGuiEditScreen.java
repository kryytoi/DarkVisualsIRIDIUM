package com.example.darkiridium.client.ui;

import com.example.darkiridium.client.clickgui.ClickGuiKeybind;
import com.example.darkiridium.client.clickgui.ClickGuiStore;
import com.example.darkiridium.client.clickgui.GuiTheme;
import com.example.darkiridium.client.clickgui.MarkerWorld;
import com.example.darkiridium.client.clickgui.WorldMarker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class ClickGuiEditScreen extends Screen {
    private record Field(EditBox input, String label, int x, int y, int w, int h) {}

    private static final int[] ACCENT_PRESETS = {
            0xFFB397F5, 0xFF83D9F5, 0xFFD97757, 0xFF9AC5A7,
            0xFFF2A1B7, 0xFFE8C170, 0xFF7E8CF5, 0xFFF2EEFA
    };
    private static final int[] BACKGROUND_PRESETS = {
            0xFF121019, 0xFF141413, 0xFF0F171D, 0xFF191522,
            0xFF14191F, 0xFF1B1917, 0xFF24212E, 0xFFF1F1F4
    };

    private final ClickGuiScreen parent;
    private final ClickGuiScreen.Tab mode;
    private final List<Field> fields = new ArrayList<>();
    private final float[][] hsb = {new float[3], new float[3]};
    private final int[] themeColors = new int[2];
    private boolean colorsInitialized;
    private int activeTarget; // 0 = accent, 1 = background
    private int dragMode; // 0 = none, 1 = SV, 2 = Hue
    private boolean syncingHex;

    private int left, top, panelWidth, panelHeight, fieldHeight, labelWidth;
    private int pickerY, svX, svY, svSize, hueX, hueW, swatchX, swatchSize, swatchGap;
    private int previewX, previewY, previewW, previewH;
    private String error;

    ClickGuiEditScreen(ClickGuiScreen parent, ClickGuiScreen.Tab mode) {
        super(IridiumUi.tr("darkiridium.clickgui.create." + mode.name().toLowerCase(Locale.ROOT)));
        this.parent = parent;
        this.mode = mode;
    }

    @Override
    protected void init() {
        List<String> previous = fields.stream().map(field -> field.input().getValue()).toList();
        fields.clear();
        boolean compact = height < 265;
        boolean themeMode = mode == ClickGuiScreen.Tab.THEMES;

        if (themeMode && !colorsInitialized) {
            themeColors[0] = parent.manager().theme().accent();
            themeColors[1] = parent.manager().theme().background();
            hsb[0] = GuiTheme.rgbToHsb(themeColors[0]);
            hsb[1] = GuiTheme.rgbToHsb(themeColors[1]);
            colorsInitialized = true;
        }

        panelWidth = Math.min(themeMode ? 388 : 360, width - 20);
        fieldHeight = compact ? 22 : 26;
        int gap = compact ? 5 : 8;
        int header = compact ? 26 : 38;
        int buttonHeight = compact ? 22 : 28;
        left = (width - panelWidth) / 2;

        if (!themeMode) {
            panelHeight = header + fieldHeight + 20 + buttonHeight + 12;
            top = (height - panelHeight) / 2;
            labelWidth = Math.min(88, (panelWidth - 24) / 3);
            int y = top + header;
            var ink = IridiumUi.bounds(IridiumUi.text("Ag"));
            var input = addRenderableWidget(new EditBox(IridiumUi.inputFont(),
                    left + 24 + labelWidth - Math.round(ink.left()),
                    Math.round(y + (fieldHeight - ink.height()) / 2 - ink.top()),
                    panelWidth - labelWidth - 48, 14,
                    IridiumUi.tr("darkiridium.clickgui.field.name")));
            input.setBordered(false);
            input.setTextShadow(false);
            input.setMaxLength(32);
            input.setTextColor(parent.manager().theme().text());
            input.setValue(!previous.isEmpty() ? previous.getFirst() : "");
            fields.add(new Field(input, "name", left + 12, y, panelWidth - 24, fieldHeight));
        } else {
            svSize = compact ? 74 : Math.min(108, Math.max(78, height - 188));
            int pickerHeight = svSize;
            panelHeight = header + fieldHeight + gap + fieldHeight + gap + pickerHeight + 18 + buttonHeight + 12;
            top = Math.max(6, (height - panelHeight) / 2);

            int nameY = top + header;
            labelWidth = Math.min(82, (panelWidth - 24) / 3);
            var ink = IridiumUi.bounds(IridiumUi.text("Ag"));
            var nameBox = addRenderableWidget(new EditBox(IridiumUi.inputFont(),
                    left + 24 + labelWidth - Math.round(ink.left()),
                    Math.round(nameY + (fieldHeight - ink.height()) / 2 - ink.top()),
                    panelWidth - labelWidth - 48, 14,
                    IridiumUi.tr("darkiridium.clickgui.field.name")));
            nameBox.setBordered(false);
            nameBox.setTextShadow(false);
            nameBox.setMaxLength(32);
            nameBox.setTextColor(parent.manager().theme().text());
            nameBox.setValue(!previous.isEmpty() ? previous.getFirst() : "");
            fields.add(new Field(nameBox, "name", left + 12, nameY, panelWidth - 24, fieldHeight));

            int targetY = nameY + fieldHeight + gap;
            int halfW = (panelWidth - 24 - gap) / 2;
            String[] colorLabels = {"accent", "background"};
            for (int i = 0; i < 2; i++) {
                int idx = i;
                int cardX = left + 12 + i * (halfW + gap);
                int boxX = cardX + halfW - 60;
                var hexBox = addRenderableWidget(new EditBox(IridiumUi.inputFont(),
                        boxX - Math.round(ink.left()),
                        Math.round(targetY + (fieldHeight - ink.height()) / 2 - ink.top()),
                        54, 14,
                        IridiumUi.tr("darkiridium.clickgui.field." + colorLabels[i])));
                hexBox.setBordered(false);
                hexBox.setTextShadow(false);
                hexBox.setMaxLength(7);
                hexBox.setTextColor(parent.manager().theme().text());
                hexBox.setValue(GuiTheme.toHex(themeColors[i]));
                hexBox.setResponder(val -> onHexEdited(idx, val));
                fields.add(new Field(hexBox, colorLabels[i], cardX, targetY, halfW, fieldHeight));
            }

            pickerY = targetY + fieldHeight + gap;
            svX = left + 12;
            svY = pickerY;
            hueW = compact ? 12 : 14;
            hueX = svX + svSize + gap;
            swatchX = hueX + hueW + gap + 2;
            int rightRoom = (left + panelWidth - 12) - swatchX;
            swatchGap = compact ? 4 : 5;
            swatchSize = Math.min(compact ? 16 : 20, Math.max(12, (rightRoom - swatchGap * 3) / 4));
            previewX = swatchX;
            previewY = pickerY + 2 * swatchSize + swatchGap + (compact ? 6 : 8);
            previewW = Math.max(40, rightRoom);
            previewH = Math.max(0, (svY + svSize) - previewY);
        }

        int buttonY = top + panelHeight - 12 - buttonHeight;
        int buttonWidth = (panelWidth - 32) / 2;
        addRenderableWidget(new ClickGuiButton(left + 12, buttonY, buttonWidth, buttonHeight,
                IridiumUi.tr("gui.cancel"), "back", parent.manager()::theme, () -> false, false, this::onClose));
        addRenderableWidget(new ClickGuiButton(left + panelWidth - 12 - buttonWidth, buttonY, buttonWidth, buttonHeight,
                IridiumUi.tr("darkiridium.clickgui.save"), "check", parent.manager()::theme, () -> false, false, this::save));
    }

    private void onHexEdited(int targetIndex, String hex) {
        if (syncingHex) return;
        try {
            int parsed = GuiTheme.parseColor(hex.strip());
            themeColors[targetIndex] = parsed;
            hsb[targetIndex] = GuiTheme.rgbToHsb(parsed);
            error = null;
        } catch (IllegalArgumentException ignored) {
        }
    }

    private void applyActiveHsb() {
        int rgb = GuiTheme.hsbToRgb(hsb[activeTarget][0], hsb[activeTarget][1], hsb[activeTarget][2]);
        themeColors[activeTarget] = rgb;
        syncingHex = true;
        try {
            fields.get(1 + activeTarget).input().setValue(GuiTheme.toHex(rgb));
        } finally {
            syncingHex = false;
        }
        error = null;
    }

    @Override
    protected void setInitialFocus() {
        if (!fields.isEmpty()) setInitialFocus(fields.getFirst().input());
    }

    private void save() {
        String name = fields.getFirst().input().getValue().strip();
        if (name.isBlank() || (mode == ClickGuiScreen.Tab.CONFIGS && !ClickGuiStore.validName(name))) {
            error = "darkiridium.clickgui.invalid_name";
            return;
        }
        boolean success;
        switch (mode) {
            case CONFIGS -> success = parent.perform(() -> parent.manager().saveConfig(name), "darkiridium.clickgui.saved");
            case THEMES -> {
                GuiTheme theme;
                try {
                    theme = GuiTheme.custom(name, fields.get(1).input().getValue().strip(), fields.get(2).input().getValue().strip());
                } catch (IllegalArgumentException failure) {
                    error = "darkiridium.clickgui.invalid_color";
                    return;
                }
                success = parent.perform(() -> parent.manager().addTheme(theme), "darkiridium.clickgui.saved");
            }
            case MARKERS -> {
                String world = MarkerWorld.current(minecraft);
                if (world == null || minecraft.player == null) {
                    error = "darkiridium.clickgui.world_required";
                    return;
                }
                var position = minecraft.player.blockPosition();
                var marker = WorldMarker.create(name, world, MarkerWorld.dimension(minecraft), position.getX(), position.getY(),
                        position.getZ(), parent.manager().theme().accent());
                success = parent.perform(() -> parent.manager().addMarker(marker), "darkiridium.clickgui.saved");
            }
            default -> throw new IllegalStateException("This tab does not create items");
        }
        if (success) onClose();
        else error = "darkiridium.clickgui.write_error";
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        var theme = parent.manager().theme();
        graphics.fill(0, 0, width, height, 0xAA060609);
        var panelMesh = new GuiMesh(graphics, left - 2, top - 2, panelWidth + 4, panelHeight + 4);
        panelMesh.roundedRect(left, top, panelWidth, panelHeight, 8f, theme.background());
        panelMesh.roundedOutline(left, top, panelWidth, panelHeight, 8f, 1f, theme.frameOutline());
        panelMesh.submit(graphics);

        ClickGuiScreen.fit(graphics, title, left + 12, top + (height < 265 ? 8 : 13), 1.08f, panelWidth - 24, theme.text());

        if (mode != ClickGuiScreen.Tab.THEMES) {
            Field nameField = fields.getFirst();
            nameField.input().setTextColor(theme.text());
            IridiumUi.surface(graphics, nameField.x(), nameField.y(), nameField.w(), nameField.h(), theme.surface());
            if (nameField.input().isFocused()) {
                IridiumUi.outline(graphics, nameField.x(), nameField.y(), nameField.w(), nameField.h(), theme.accent());
            }
            var label = IridiumUi.tr("darkiridium.clickgui.field." + nameField.label());
            float scale = Math.min(0.8f, labelWidth / Math.max(1, IridiumUi.bounds(label).width()));
            IridiumUi.label(graphics, label, nameField.x() + 8,
                    nameField.y() + (nameField.h() - IridiumUi.bounds(label).height() * scale) / 2,
                    scale, theme.secondary());
        } else {
            renderThemeEditor(graphics, theme);
        }

        if (error != null) {
            int errY = mode == ClickGuiScreen.Tab.THEMES ? svY + svSize + 5 : fields.getLast().y() + fieldHeight + 6;
            ClickGuiScreen.fit(graphics, IridiumUi.tr(error), left + 12, errY, 0.72f, panelWidth - 24, IridiumUi.ERROR);
        }
        super.render(graphics, mouseX, mouseY, delta);
    }

    private void renderThemeEditor(GuiGraphics graphics, GuiTheme theme) {
        Field nameField = fields.getFirst();
        nameField.input().setTextColor(theme.text());
        var fieldMesh = new GuiMesh(graphics, left, top, panelWidth, panelHeight);
        fieldMesh.roundedRect(nameField.x(), nameField.y(), nameField.w(), nameField.h(), 5f, theme.surface());
        fieldMesh.roundedOutline(nameField.x(), nameField.y(), nameField.w(), nameField.h(), 5f, 1f,
                nameField.input().isFocused() ? theme.accent() : theme.outline());
        fieldMesh.submit(graphics);

        var nameLabel = IridiumUi.tr("darkiridium.clickgui.field.name");
        float nameScale = Math.min(0.8f, labelWidth / Math.max(1, IridiumUi.bounds(nameLabel).width()));
        IridiumUi.label(graphics, nameLabel, nameField.x() + 8,
                nameField.y() + (nameField.h() - IridiumUi.bounds(nameLabel).height() * nameScale) / 2,
                nameScale, theme.secondary());

        for (int i = 0; i < 2; i++) {
            Field card = fields.get(1 + i);
            card.input().setTextColor(theme.text());
            boolean selected = activeTarget == i;
            var cardMesh = new GuiMesh(graphics, card.x() - 2, card.y() - 2, card.w() + 4, card.h() + 4);
            cardMesh.roundedRect(card.x(), card.y(), card.w(), card.h(), 5f,
                    selected ? GuiTheme.blend(theme.surface(), theme.accent(), 0.14f) : theme.surface());
            cardMesh.roundedOutline(card.x(), card.y(), card.w(), card.h(), 5f, 1f,
                    selected || card.input().isFocused() ? theme.accent() : theme.outline());
            int swatchSizeSmall = Math.max(10, card.h() - 10);
            int sx = card.x() + 6;
            int sy = card.y() + (card.h() - swatchSizeSmall) / 2;
            cardMesh.roundedRect(sx, sy, swatchSizeSmall, swatchSizeSmall, 3f, themeColors[i]);
            cardMesh.roundedOutline(sx, sy, swatchSizeSmall, swatchSizeSmall, 3f, 1f, theme.outline());
            cardMesh.submit(graphics);

            var lbl = IridiumUi.tr("darkiridium.clickgui.field." + card.label());
            float lblSpace = Math.max(12, card.w() - swatchSizeSmall - 76);
            float lblScale = Math.min(0.76f, lblSpace / Math.max(1, IridiumUi.bounds(lbl).width()));
            IridiumUi.label(graphics, lbl, sx + swatchSizeSmall + 6,
                    card.y() + (card.h() - IridiumUi.bounds(lbl).height() * lblScale) / 2,
                    lblScale, selected ? theme.text() : theme.secondary());
        }

        renderColorPicker(graphics, theme);
    }

    private void renderColorPicker(GuiGraphics graphics, GuiTheme theme) {
        float[] currentHsb = hsb[activeTarget];
        int pureHue = GuiTheme.hsbToRgb(currentHsb[0], 1f, 1f);

        var mesh = new GuiMesh(graphics, left, pickerY - 2, panelWidth, svSize + 4);
        // 2D Saturation / Value gradient square
        mesh.quad(svX, svY, svX, svY + svSize, svX + svSize, svY + svSize, svX + svSize, svY,
                0xFFFFFFFF, 0xFF000000, 0xFF000000, pureHue);
        mesh.roundedOutline(svX, svY, svSize, svSize, 2f, 1f, theme.outline());

        // SV cursor
        float cx = svX + currentHsb[1] * svSize;
        float cy = svY + (1f - currentHsb[2]) * svSize;
        mesh.roundedOutline(cx - 3.5f, cy - 3.5f, 7f, 7f, 3.5f, 1.5f, 0xFF121019);
        mesh.roundedOutline(cx - 2.5f, cy - 2.5f, 5f, 5f, 2.5f, 1.2f, 0xFFFFFFFF);

        // Vertical Hue spectrum bar (6 segments)
        int[] spectrum = {0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000};
        float segH = svSize / 6f;
        for (int s = 0; s < 6; s++) {
            float y0 = hueY(s, segH);
            float y1 = hueY(s + 1, segH);
            mesh.quad(hueX, y0, hueX, y1, hueX + hueW, y1, hueX + hueW, y0,
                    spectrum[s], spectrum[s + 1], spectrum[s + 1], spectrum[s]);
        }
        mesh.roundedOutline(hueX, svY, hueW, svSize, 2f, 1f, theme.outline());

        float hueIndicatorY = svY + (currentHsb[0] / 360f) * svSize;
        mesh.roundedRect(hueX - 1.5f, hueIndicatorY - 2f, hueW + 3f, 4f, 1.5f, 0xFFFFFFFF);
        mesh.roundedOutline(hueX - 1.5f, hueIndicatorY - 2f, hueW + 3f, 4f, 1.5f, 1f, 0xFF121019);

        // Curated swatches
        int[] presets = activeTarget == 0 ? ACCENT_PRESETS : BACKGROUND_PRESETS;
        for (int i = 0; i < presets.length; i++) {
            int col = i % 4, row = i / 4;
            int sx = swatchX + col * (swatchSize + swatchGap);
            int sy = pickerY + row * (swatchSize + swatchGap);
            boolean activeSwatch = (presets[i] & 0xFFFFFF) == (themeColors[activeTarget] & 0xFFFFFF);
            mesh.roundedRect(sx, sy, swatchSize, swatchSize, 4f, presets[i]);
            mesh.roundedOutline(sx, sy, swatchSize, swatchSize, 4f, activeSwatch ? 1.5f : 1f,
                    activeSwatch ? theme.accent() : theme.outline());
        }

        // Live theme preview card
        if (previewH >= 28) {
            GuiTheme preview = previewTheme();
            mesh.roundedRect(previewX, previewY, previewW, previewH, 5f, preview.background());
            mesh.roundedOutline(previewX, previewY, previewW, previewH, 5f, 1f, preview.outline());
            int chipW = Math.max(24, previewW - 12);
            int chipH = Math.max(12, Math.min(18, previewH - 12));
            int chipY = previewY + (previewH - chipH) / 2;
            mesh.roundedRect(previewX + 6, chipY, chipW, chipH, 4f, preview.surface());
            int pillW = Math.min(28, Math.max(14, chipW / 3));
            mesh.roundedRect(previewX + 6 + chipW - pillW - 3, chipY + 3, pillW, chipH - 6, 3f, preview.accent());
        }
        mesh.submit(graphics);

        if (previewH >= 28) {
            GuiTheme preview = previewTheme();
            var sample = IridiumUi.text("Aa");
            IridiumUi.label(graphics, sample, previewX + 11, previewY + (previewH - IridiumUi.bounds(sample).height() * .78f) / 2,
                    .78f, preview.text());
        }
    }

    private GuiTheme previewTheme() {
        return GuiTheme.custom("preview", GuiTheme.toHex(themeColors[0]), GuiTheme.toHex(themeColors[1]));
    }

    private float hueY(int segment, float segH) {
        return svY + segment * segH;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (ClickGuiKeybind.matches(event)) {
            parent.closeFromChild();
            return true;
        }
        if (fields.stream().anyMatch(field -> field.input().isFocused())
                && (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)) {
            save();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (ClickGuiKeybind.matches(event)) {
            parent.closeFromChild();
            return true;
        }
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (mode == ClickGuiScreen.Tab.THEMES) {
                if (inside(event.x(), event.y(), svX, svY, svSize, svSize)) {
                    dragMode = 1;
                    updateSv(event.x(), event.y());
                    return true;
                }
                if (inside(event.x(), event.y(), hueX - 2, svY, hueW + 4, svSize)) {
                    dragMode = 2;
                    updateHue(event.y());
                    return true;
                }
                int[] presets = activeTarget == 0 ? ACCENT_PRESETS : BACKGROUND_PRESETS;
                for (int i = 0; i < presets.length; i++) {
                    int col = i % 4, row = i / 4;
                    int sx = swatchX + col * (swatchSize + swatchGap);
                    int sy = pickerY + row * (swatchSize + swatchGap);
                    if (inside(event.x(), event.y(), sx, sy, swatchSize, swatchSize)) {
                        themeColors[activeTarget] = presets[i];
                        hsb[activeTarget] = GuiTheme.rgbToHsb(presets[i]);
                        applyActiveHsb();
                        return true;
                    }
                }
                for (int i = 0; i < 2; i++) {
                    Field card = fields.get(1 + i);
                    if (inside(event.x(), event.y(), card.x(), card.y(), card.w(), card.h())) {
                        activeTarget = i;
                        setFocused(card.input());
                        card.input().onClick(event, doubleClick);
                        return true;
                    }
                }
            }
            Field nameField = fields.getFirst();
            if (inside(event.x(), event.y(), nameField.x(), nameField.y(), nameField.w(), nameField.h())) {
                setFocused(nameField.input());
                nameField.input().onClick(event, doubleClick);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragMode == 1) {
            updateSv(event.x(), event.y());
            return true;
        }
        if (dragMode == 2) {
            updateHue(event.y());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragMode != 0) {
            dragMode = 0;
            return true;
        }
        return super.mouseReleased(event);
    }

    private void updateSv(double mouseX, double mouseY) {
        hsb[activeTarget][1] = Math.clamp((float) ((mouseX - svX) / Math.max(1, svSize)), 0f, 1f);
        hsb[activeTarget][2] = 1f - Math.clamp((float) ((mouseY - svY) / Math.max(1, svSize)), 0f, 1f);
        applyActiveHsb();
    }

    private void updateHue(double mouseY) {
        float t = Math.clamp((float) ((mouseY - svY) / Math.max(1, svSize)), 0f, 0.999f);
        hsb[activeTarget][0] = t * 360f;
        applyActiveHsb();
    }

    private static boolean inside(double px, double py, int x, int y, int w, int h) {
        return px >= x && px < x + w && py >= y && py < y + h;
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public boolean isInGameUi() { return true; }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) { }

    @Override
    public void onClose() { minecraft.setScreen(parent); }
}
