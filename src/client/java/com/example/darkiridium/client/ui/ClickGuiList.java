package com.example.darkiridium.client.ui;

import com.example.darkiridium.client.clickgui.GuiTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import java.util.ArrayList;
import java.util.List;

final class ClickGuiList {
    private record Entry(ClickGuiButton button, ClickGuiLayout.Rect base) {}

    private final List<Entry> entries = new ArrayList<>();
    private final SmoothScroll scroll = new SmoothScroll();
    private ClickGuiLayout.Rect bounds;

    void clear() { entries.clear(); }
    void reset() { scroll.reset(); }
    void configure(ClickGuiLayout.Rect bounds, float contentHeight) {
        this.bounds = bounds;
        scroll.resize(contentHeight, bounds.height());
    }
    void add(ClickGuiButton button) {
        entries.add(new Entry(button, button.bounds()));
        button.clipTo(bounds);
    }
    boolean canScroll() { return scroll.limit() > 0; }
    boolean contains(double x, double y) {
        return bounds != null && x >= bounds.x() && x < bounds.right() && y >= bounds.y() && y < bounds.bottom();
    }
    void move(double distance) { scroll.move(distance); }
    float update() {
        float offset = scroll.update();
        for (var entry : entries) entry.button().moveToY(entry.base().y() - offset);
        return offset;
    }
    void reveal(GuiEventListener widget) {
        for (var entry : entries) {
            if (entry.button() != widget) continue;
            scroll.reveal(entry.base().y() - bounds.y(), entry.base().bottom() - bounds.y(), bounds.height());
            return;
        }
    }
    void beginClip(GuiGraphics graphics) {
        graphics.enableScissor(bounds.ix(), bounds.iy(), Math.round(bounds.right()), Math.round(bounds.bottom()));
    }
    void draw(GuiGraphics graphics, int x, int y, float delta, float alpha, GuiTheme theme) {
        beginClip(graphics);
        try {
            for (var entry : entries) {
                var button = entry.button();
                var rect = button.bounds();
                if (rect.bottom() <= bounds.y() || rect.y() >= bounds.bottom()) continue;
                button.setAlpha(alpha);
                button.render(graphics, x, y, delta);
            }
            if (canScroll()) {
                float height = bounds.height(), thumb = Math.min(height, Math.max(10, height * height / (float) (scroll.limit() + height)));
                int top = (int) Math.round(bounds.y() + (height - thumb) * scroll.position() / scroll.limit());
                int right = Math.round(bounds.right());
                graphics.fill(right - 2, bounds.iy(), right, Math.round(bounds.bottom()), ClickGuiDrawing.color(theme.outline()));
                graphics.fill(right - 2, top, right, top + Math.round(thumb), ClickGuiDrawing.color(theme.hint()));
            }
        } finally { graphics.disableScissor(); }
    }
}
