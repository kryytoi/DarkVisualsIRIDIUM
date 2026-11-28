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
    private record Field(EditBox input, String label, int y) {}
    private final ClickGuiScreen parent;
    private final ClickGuiScreen.Tab mode;
    private final List<Field> fields = new ArrayList<>();
    private int left, top, panelWidth, panelHeight, fieldHeight, labelWidth;
    private String error;

    ClickGuiEditScreen(ClickGuiScreen parent, ClickGuiScreen.Tab mode) {
        super(IridiumUi.tr("darkiridium.clickgui.create." + mode.name().toLowerCase(Locale.ROOT)));
        this.parent = parent; this.mode = mode;
    }
    @Override protected void init() {
        List<String> previous = fields.stream().map(field -> field.input().getValue()).toList();
        fields.clear();
        boolean compact = height < 220;
        panelWidth = Math.min(360, width - 24);
        fieldHeight = compact ? 20 : 28;
        int count = mode == ClickGuiScreen.Tab.THEMES ? 3 : 1;
        int gap = compact ? 4 : 8, header = compact ? 28 : 44, buttonHeight = compact ? 24 : 28;
        panelHeight = header + count * fieldHeight + (count - 1) * gap + 20 + buttonHeight + 12;
        left = (width - panelWidth) / 2; top = (height - panelHeight) / 2;
        labelWidth = Math.min(88, (panelWidth - 24) / 3);
        String[] labels = {"name", "accent", "background"};
        String[] defaults = {"", String.format("#%06X", parent.manager().theme().accent() & 0xFFFFFF),
                String.format("#%06X", parent.manager().theme().background() & 0xFFFFFF)};
        for (int index = 0; index < count; index++) {
            int y = top + header + index * (fieldHeight + gap);
            var ink = IridiumUi.bounds(IridiumUi.text("Ag"));
            var input = addRenderableWidget(new EditBox(IridiumUi.inputFont(), left + 24 + labelWidth - Math.round(ink.left()),
                    Math.round(y + (fieldHeight - ink.height()) / 2 - ink.top()), panelWidth - labelWidth - 48, 14,
                    IridiumUi.tr("darkiridium.clickgui.field." + labels[index])));
            input.setBordered(false); input.setTextShadow(false); input.setMaxLength(index == 0 ? 32 : 7);
            input.setTextColor(parent.manager().theme().text());
            input.setValue(index < previous.size() ? previous.get(index) : defaults[index]);
            fields.add(new Field(input, labels[index], y));
        }
        int buttonY = top + panelHeight - 12 - buttonHeight;
        int buttonWidth = (panelWidth - 32) / 2;
        addRenderableWidget(new ClickGuiButton(left + 12, buttonY, buttonWidth, buttonHeight,
                IridiumUi.tr("gui.cancel"), "back", parent.manager()::theme, () -> false, false, this::onClose));
        addRenderableWidget(new ClickGuiButton(left + panelWidth - 12 - buttonWidth, buttonY, buttonWidth, buttonHeight,
                IridiumUi.tr("darkiridium.clickgui.save"), "check", parent.manager()::theme, () -> false, false, this::save));
    }
    @Override protected void setInitialFocus() { if (!fields.isEmpty()) setInitialFocus(fields.getFirst().input()); }
    private void save() {
        String name = fields.getFirst().input().getValue().strip();
        if (name.isBlank() || (mode == ClickGuiScreen.Tab.CONFIGS && !ClickGuiStore.validName(name))) {
            error = "darkiridium.clickgui.invalid_name"; return;
        }
        boolean success;
        switch (mode) {
            case CONFIGS -> success = parent.perform(() -> parent.manager().saveConfig(name), "darkiridium.clickgui.saved");
            case THEMES -> {
                GuiTheme theme;
                try { theme = GuiTheme.custom(name, fields.get(1).input().getValue(), fields.get(2).input().getValue()); }
                catch (IllegalArgumentException failure) { error = "darkiridium.clickgui.invalid_color"; return; }
                success = parent.perform(() -> parent.manager().addTheme(theme), "darkiridium.clickgui.saved");
            }
            case MARKERS -> {
                String world = MarkerWorld.current(minecraft);
                if (world == null || minecraft.player == null) { error = "darkiridium.clickgui.world_required"; return; }
                var position = minecraft.player.blockPosition();
                var marker = WorldMarker.create(name, world, MarkerWorld.dimension(minecraft), position.getX(), position.getY(),
                        position.getZ(), parent.manager().theme().accent());
                success = parent.perform(() -> parent.manager().addMarker(marker), "darkiridium.clickgui.saved");
            }
            default -> throw new IllegalStateException("This tab does not create items");
        }
        if (success) onClose(); else error = "darkiridium.clickgui.write_error";
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        var theme = parent.manager().theme();
        graphics.fill(0, 0, width, height, 0xAA060609);
        IridiumUi.surface(graphics, left, top, panelWidth, panelHeight, theme.background());
        IridiumUi.outline(graphics, left, top, panelWidth, panelHeight, IridiumUi.opacity(theme.text(), 0.12f));
        ClickGuiScreen.fit(graphics, title, left + 12, top + (height < 220 ? 8 : 16), 1.1f, panelWidth - 24, theme.text());
        for (Field field : fields) {
            field.input().setTextColor(theme.text());
            IridiumUi.surface(graphics, left + 12, field.y(), panelWidth - 24, fieldHeight, theme.surface());
            if (field.input().isFocused()) IridiumUi.outline(graphics, left + 12, field.y(), panelWidth - 24, fieldHeight, theme.accent());
            var label = IridiumUi.tr("darkiridium.clickgui.field." + field.label());
            float scale = Math.min(0.8f, labelWidth / Math.max(1, IridiumUi.bounds(label).width()));
            IridiumUi.label(graphics, label, left + 20, field.y() + (fieldHeight - IridiumUi.bounds(label).height() * scale) / 2,
                    scale, theme.secondary());
        }
        if (error != null) ClickGuiScreen.fit(graphics, IridiumUi.tr(error), left + 12,
                fields.getLast().y() + fieldHeight + 6, 0.7f, panelWidth - 24, theme.accent());
        super.render(graphics, mouseX, mouseY, delta);
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if (ClickGuiKeybind.matches(event)) { parent.closeFromChild(); return true; }
        if (fields.stream().anyMatch(field -> field.input().isFocused())
                && (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)) { save(); return true; }
        return super.keyPressed(event);
    }
    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (ClickGuiKeybind.matches(event)) { parent.closeFromChild(); return true; }
        if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) for (Field field : fields) {
            if (event.x() >= left + 12 && event.x() <= left + panelWidth - 12
                    && event.y() >= field.y() && event.y() <= field.y() + fieldHeight) {
                setFocused(field.input()); field.input().onClick(event, doubleClick); return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean isInGameUi() { return true; }
    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) { }
    @Override public void onClose() { minecraft.setScreen(parent); }
}
