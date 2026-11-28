package com.example.darkiridium.client.ui;

import com.example.darkiridium.client.clickgui.GuiTheme;
import com.example.darkiridium.client.cosmetic.CosmeticMeshes;
import com.example.darkiridium.client.cosmetic.Wardrobe;
import com.example.darkiridium.client.render.SceneMesh;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.joml.Vector2f;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

final class WardrobeScreen extends AnimatedClickGuiScreen {
    private static final GuiTheme CATALOG = new GuiTheme("wardrobe", "Wardrobe",
            IridiumUi.ON_PRIMARY, IridiumUi.SURFACE, IridiumUi.TEXT, IridiumUi.MUTED, IridiumUi.ACCENT);
    private final Screen parent;
    private final ClickGuiList list = new ClickGuiList();
    private final Map<Wardrobe.Item, CosmeticPreview> models = new HashMap<>();
    private boolean seasonal;
    private boolean onPlayer;
    private float rotation = -.34f;
    private Wardrobe.Item selected;
    private ClickGuiLayout.Rect panel, preview;
    private ClickGuiButton action;
    private String error;
    private float unit;

    WardrobeScreen(Screen parent) {
        super(IridiumUi.tr("darkiridium.wardrobe.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        float w = Math.min(552, width - 16);
        float h = Math.min(344, height - 16);
        unit = Math.min(1.12f, Math.min(w / 480, h / 292));
        panel = new ClickGuiLayout.Rect((width - w) / 2, (height - h) / 2, w, h);
        motionBounds(panel);
        list.clear();
        var items = Wardrobe.CATALOG.stream().filter(i -> i.seasonal() == seasonal).toList();
        if (!items.contains(selected)) selected = items.getFirst();

        float inset = 20 * unit;
        float x = panel.x() + inset, y = panel.y() + 84 * unit;
        float listWidth = (w - inset * 2) * .40f;
        float previewX = x + listWidth + 16 * unit;
        list.configure(new ClickGuiLayout.Rect(x, y, listWidth, h - 104 * unit), items.size() * 28 * unit);
        preview = new ClickGuiLayout.Rect(previewX, y, panel.right() - inset - previewX, h - 144 * unit);

        float tabY = panel.y() + 48 * unit;
        float half = (listWidth - 4 * unit) / 2;
        addRenderableWidget(tab(x, tabY, half, "darkiridium.wardrobe.regular", () -> filter(false), () -> !seasonal));
        addRenderableWidget(tab(x + half + 4 * unit, tabY, half,
                "darkiridium.wardrobe.seasonal", () -> filter(true), () -> seasonal));
        addRenderableWidget(tab(panel.right() - inset - 64 * unit, panel.y() + 10 * unit, 64 * unit,
                "gui.back", this::onClose, () -> false));
        boolean canTryOn = minecraft.player != null;
        if (!canTryOn) onPlayer = false;
        float modeWidth = canTryOn ? (preview.width() - 4 * unit) / 2 : preview.width();
        addRenderableWidget(tab(preview.x(), tabY, modeWidth,
                "darkiridium.wardrobe.model", () -> onPlayer = false, () -> !onPlayer));
        if (canTryOn) addRenderableWidget(tab(preview.x() + modeWidth + 4 * unit, tabY, modeWidth,
                "darkiridium.wardrobe.avatar", () -> onPlayer = true, () -> onPlayer));

        for (int i = 0; i < items.size(); i++) {
            var item = items.get(i);
            var rect = new ClickGuiLayout.Rect(x, y + i * 28 * unit, listWidth - 6 * unit, 26 * unit);
            boolean equipped = Wardrobe.equipped(item);
            var entry = new ClickGuiButton(rect.ix(), rect.iy(), rect.iw(), rect.ih(), IridiumUi.tr(item.label()),
                    equipped ? "check" : null, () -> CATALOG, () -> selected == item, false, () -> {
                        selected = item;
                        action.setMessage(actionLabel());
                        error = null;
                    }).reference(rect, unit * 4, ClickGuiButton.Presentation.CATALOG_ITEM);
            if (equipped) entry.setTooltip(Tooltip.create(IridiumUi.tr("darkiridium.cosmetics.equipped")));
            addWidget(entry);
            list.add(entry);
        }
        var actionRect = new ClickGuiLayout.Rect(preview.x(), preview.bottom() + 8 * unit, preview.width(), 28 * unit);
        action = new ClickGuiButton(actionRect.ix(), actionRect.iy(), actionRect.iw(), actionRect.ih(), actionLabel(),
                null, () -> CATALOG, () -> !Wardrobe.equipped(selected), false, this::toggleEquipped)
                .reference(actionRect, unit * 4, ClickGuiButton.Presentation.CATALOG_ACTION);
        addRenderableWidget(action);
    }

    private Component actionLabel() {
        return IridiumUi.tr(Wardrobe.equipped(selected) ? "darkiridium.wardrobe.remove" : "darkiridium.wardrobe.equip");
    }

    private void toggleEquipped() {
        try {
            Wardrobe.toggle(selected);
            error = null;
            boolean hadFocus = action.isFocused();
            rebuildWidgets();
            if (hadFocus) setFocused(action);
        } catch (IOException failure) {
            error = "darkiridium.clickgui.write_error";
        }
    }

    private void filter(boolean choice) {
        if (seasonal == choice) return;
        seasonal = choice;
        error = null;
        list.reset();
        var label = IridiumUi.tr(choice ? "darkiridium.wardrobe.seasonal" : "darkiridium.wardrobe.regular").getString();
        boolean hadFocus = getFocused() != null;
        rebuildWidgets();
        if (hadFocus) children().stream().filter(ClickGuiButton.class::isInstance).map(ClickGuiButton.class::cast)
                .filter(widget -> widget.getMessage().getString().equals(label)).findFirst().ifPresent(this::setFocused);
    }

    private ClickGuiButton tab(float x, float y, float width, String key, Runnable press,
                               java.util.function.BooleanSupplier chosen) {
        var rect = new ClickGuiLayout.Rect(x, y, width, 24 * unit);
        return new ClickGuiButton(rect.ix(), rect.iy(), rect.iw(), rect.ih(), IridiumUi.tr(key), null, () -> CATALOG,
                chosen, false, press).reference(rect, unit * 4, ClickGuiButton.Presentation.CATALOG_TAB);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        renderFrame(g, mouseX, mouseY, (mx, my) -> {
            IridiumUi.surface(g, panel.ix(), panel.iy(), panel.iw(), panel.ih(), ClickGuiDrawing.color(CATALOG.background()));
            IridiumUi.outline(g, panel.ix(), panel.iy(), panel.iw(), panel.ih(), ClickGuiDrawing.color(CATALOG.outline()));
            IridiumUi.label(g, title, panel.x() + 20 * unit, panel.y() + 17 * unit, 1.45f * unit,
                    ClickGuiDrawing.color(IridiumUi.TEXT), IridiumUi.Face.BOLD);
            int lineY = Math.round(panel.y() + 40 * unit);
            g.fill(Math.round(panel.x() + 20 * unit), lineY, Math.round(panel.right() - 20 * unit), lineY + 1,
                    ClickGuiDrawing.color(CATALOG.outline()));
            IridiumUi.surface(g, preview.ix(), preview.iy(), preview.iw(), preview.ih(), ClickGuiDrawing.color(IridiumUi.TEXT));
            list.update();
            list.draw(g, mx, my, delta, 1, CATALOG);
            renderItem(g, mx, my);
            super.render(g, mx, my, delta);
        });
    }

    private void renderItem(GuiGraphics g, int mouseX, int mouseY) {
        float textX = preview.x() + 12 * unit;
        var label = IridiumUi.tr(selected.label());
        float scale = Math.min(1.17f * unit, (preview.width() - 24 * unit)
                / Math.max(1, IridiumUi.bounds(label, IridiumUi.Face.BOLD).width()));
        IridiumUi.label(g, label, textX, preview.y() + 12 * unit, scale,
                ClickGuiDrawing.color(IridiumUi.ON_PRIMARY), IridiumUi.Face.BOLD);
        boolean equipped = Wardrobe.equipped(selected);
        var status = IridiumUi.tr(equipped ? "darkiridium.cosmetics.equipped" : "darkiridium.cosmetics.try_on");
        int secondary = equipped ? IridiumUi.blend(IridiumUi.ON_PRIMARY, 0xFF000000 | SceneMesh.SAGE, .68f)
                : IridiumUi.blend(IridiumUi.ON_PRIMARY, IridiumUi.MUTED, .55f);
        IridiumUi.label(g, status, textX, preview.bottom() - 18 * unit, .88f * unit, ClickGuiDrawing.color(secondary));

        int x = Math.round(preview.x() + 4 * unit);
        int y = Math.round(preview.y() + 30 * unit);
        int right = Math.round(preview.right() - 4 * unit);
        int bottom = Math.round(preview.bottom() - 24 * unit);
        if (onPlayer && minecraft.player != null) {
            var a = g.pose().transformPosition(new Vector2f(x, y));
            var b = g.pose().transformPosition(new Vector2f(right, bottom));
            var pointer = g.pose().transformPosition(new Vector2f(mouseX, mouseY));
            Wardrobe.preview(selected, () -> InventoryScreen.renderEntityInInventoryFollowsMouse(g,
                    Math.round(a.x), Math.round(a.y), Math.round(b.x), Math.round(b.y),
                    Math.max(1, Math.round((b.y - a.y) * .36f)), 0,
                    selected.body() ? a.x - 130 : pointer.x, pointer.y, minecraft.player));
        } else {
            float target = -.34f;
            if (mouseX >= x && mouseX < right && mouseY >= y && mouseY < bottom)
                target += ((mouseX - x) / (float) (right - x) - .5f) * 1.25f;
            rotation += (target - rotation) * .16f;
            var model = models.computeIfAbsent(selected, item -> {
                var built = CosmeticMeshes.item(item);
                return new CosmeticPreview(built.solid(), built.glass());
            });
            model.draw(g, x, y, right - x, bottom - y, rotation, selected.body());
        }
        if (error != null) IridiumUi.label(g, IridiumUi.tr(error), preview.x(), panel.bottom() - 16 * unit,
                .72f * unit, ClickGuiDrawing.color(IridiumUi.ERROR));
    }

    @Override
    protected boolean scrollLocal(double x, double y, double horizontal, double vertical) {
        if (list.contains(x, y) && list.canScroll()) {
            list.move(-vertical * 42 * unit);
            return true;
        }
        return super.scrollLocal(x, y, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_PAGE_UP || event.key() == GLFW.GLFW_KEY_PAGE_DOWN) {
            list.move((event.key() == GLFW.GLFW_KEY_PAGE_DOWN ? 1 : -1) * 126 * unit);
            return true;
        }
        var before = getFocused();
        boolean handled = super.keyPressed(event);
        if (getFocused() != before) list.reveal(getFocused());
        return handled;
    }

    @Override
    protected void afterClose() { minecraft.setScreen(parent); }
}
