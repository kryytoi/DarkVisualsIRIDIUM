package com.example.darkiridium.client.ui;

import com.example.darkiridium.client.clickgui.GuiTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

final class ClickGuiButton extends Button {
    enum Presentation { TAB, ICON, ROW, CATALOG_ITEM, CATALOG_TAB, CATALOG_ACTION }
    private final Supplier<GuiTheme> theme;
    private final BooleanSupplier selected;
    private final String icon;
    private final boolean danger;
    private float hover;
    private long lastFrame;
    private ClickGuiLayout.Rect referenceBounds;
    private ClickGuiLayout.Rect clip;
    private float referenceScale;
    private Presentation presentation;

    ClickGuiButton(int x, int y, int width, int height, Component label, String icon, Supplier<GuiTheme> theme,
                   BooleanSupplier selected, boolean danger, Runnable action) {
        super(x, y, width, height, IridiumUi.styled(label), button -> action.run(), DEFAULT_NARRATION);
        this.icon = icon; this.theme = theme; this.selected = selected; this.danger = danger;
    }
    ClickGuiButton reference(ClickGuiLayout.Rect bounds, float scale, Presentation presentation) {
        this.referenceBounds = bounds; this.referenceScale = scale; this.presentation = presentation;
        setMessage(ClickGuiText.styled(getMessage(), ClickGuiText.Face.REGULAR));
        return this;
    }
    ClickGuiLayout.Rect bounds() { return referenceBounds; }
    void clipTo(ClickGuiLayout.Rect clip) { this.clip = clip; }
    void moveToY(float y) {
        if (y == referenceBounds.y()) return;
        referenceBounds = new ClickGuiLayout.Rect(referenceBounds.x(), y, referenceBounds.width(), referenceBounds.height());
        setY(referenceBounds.iy());
    }
    @Override public boolean isMouseOver(double x, double y) {
        return (clip == null || x >= clip.x() && x < clip.right() && y >= clip.y() && y < clip.bottom())
                && super.isMouseOver(x, y);
    }
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        return (clip == null || isMouseOver(event.x(), event.y())) && super.mouseClicked(event, doubleClick);
    }
    @Override public void playDownSound(SoundManager soundManager) {
        soundManager.play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 0.82f, 0.18f));
    }
    @Override protected void renderContents(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float elapsed = lastFrame == 0 ? 0 : Math.min((now - lastFrame) / 1_000_000_000f, 0.05f);
        lastFrame = now;
        hover += ((active && isHoveredOrFocused() ? 1 : 0) - hover) * Math.min(1, elapsed * 16);
        if (referenceBounds != null) {
            float previous=ClickGuiDrawing.opacity(); ClickGuiDrawing.opacity(previous*alpha);
            try { renderReference(graphics); } finally { ClickGuiDrawing.opacity(previous); }
            return;
        }
        GuiTheme colors = theme.get();
        int foreground = !active ? colors.secondary() : danger ? 0xFFE9989E : colors.text();
        int background = GuiTheme.blend(colors.background(), colors.surface(), selected.getAsBoolean() ? 1 : 0.55f + hover * 0.45f);
        IridiumUi.surface(graphics, getX(), getY(), width, height, IridiumUi.opacity(background, alpha));
        if (selected.getAsBoolean()) graphics.fill(getX() + 2, getY() + 7, getX() + 4, getY() + height - 7, colors.accent());
        if (active && isFocused()) IridiumUi.outline(graphics, getX(), getY(), width, height, colors.accent());
        boolean iconOnly = width <= 32;
        if (icon != null) IridiumUi.icon(graphics, icon, getX() + (iconOnly ? (width - 14) / 2 : 10),
                getY() + (height - 14) / 2, 14, foreground);
        if (!iconOnly) {
            var ink = IridiumUi.bounds(getMessage());
            int inset = icon == null ? 8 : 32;
            float scale = Math.min(0.95f, (width - inset - 8f) / Math.max(1, ink.width()));
            float textX = icon == null ? getX() + (width - ink.width() * scale) / 2 : getX() + inset;
            IridiumUi.label(graphics, getMessage(), textX, getY() + (height - ink.height() * scale) / 2,
                    scale, IridiumUi.opacity(foreground, alpha));
        }
    }
    private void renderReference(GuiGraphics graphics) {
        var colors = theme.get(); var rect = referenceBounds; float unit = referenceScale / 4;
        boolean chosen = selected.getAsBoolean();
        if (presentation == Presentation.CATALOG_ITEM || presentation == Presentation.CATALOG_TAB
                || presentation == Presentation.CATALOG_ACTION) {
            renderCatalog(graphics, colors, rect, unit, chosen);
            return;
        }
        int foreground = !active ? colors.hint() : danger ? 0xFFE9989E
                : presentation == Presentation.TAB ? (chosen ? colors.accent() : colors.secondary())
                : presentation == Presentation.ICON ? colors.keyText() : colors.text();
        int outline = active && isFocused() ? colors.accent() : colors.outline();
        if (presentation == Presentation.TAB) {
            int fill = IridiumUi.opacity(colors.selection(), hover * 0.25f);
            ClickGuiDrawing.rounded(graphics, rect, referenceScale, "tab", fill, isFocused() ? outline : 0);
        } else ClickGuiDrawing.rounded(graphics, rect, referenceScale, "control",
                chosen ? colors.selection() : GuiTheme.blend(colors.surface(), colors.selection(), hover * 0.25f), outline);
        float iconSize = (presentation == Presentation.TAB || "logout".equals(icon) ? 36 : 32) * unit;
        if ("settings".equals(icon)) iconSize = Math.min(rect.height() * .72f, Math.max(10, 44 * unit));
        if (icon != null) ClickGuiDrawing.icon(graphics, icon,
                presentation == Presentation.ICON ? rect.x() + (rect.width() - iconSize) / 2 : rect.x() + 28 * unit,
                rect.y() + (rect.height() - iconSize) / 2, iconSize, foreground);
        if (presentation != Presentation.ICON) {
            var face = chosen ? ClickGuiText.Face.MEDIUM : ClickGuiText.Face.REGULAR;
            float fontSize = 28 * unit, textX = rect.x() + (icon == null ? 28 : 80) * unit;
            float allowed = rect.right() - textX - 24 * unit;
            fontSize = Math.min(fontSize, allowed * 11 / Math.max(1, ClickGuiText.bounds(getMessage(), face).width()));
            ClickGuiText.inLine(graphics, getMessage(), textX, rect.y(), rect.height(), fontSize, face, foreground);
        }
    }

    private void renderCatalog(GuiGraphics graphics, GuiTheme colors, ClickGuiLayout.Rect rect, float unit, boolean chosen) {
        boolean item = presentation == Presentation.CATALOG_ITEM;
        boolean primary = presentation == Presentation.CATALOG_ACTION && chosen;
        int fill = primary ? IridiumUi.blend(IridiumUi.PRIMARY, IridiumUi.TEXT, hover * .18f)
                : chosen ? colors.selection() : IridiumUi.blend(colors.background(), colors.surface(), hover);
        int outline = isFocused() ? IridiumUi.FOCUS : item || primary ? 0 : colors.outline();
        IridiumUi.surface(graphics, rect.ix(), rect.iy(), rect.iw(), rect.ih(), ClickGuiDrawing.color(fill));
        if (outline != 0)
            IridiumUi.outline(graphics, rect.ix(), rect.iy(), rect.iw(), rect.ih(), ClickGuiDrawing.color(outline));
        if (item && chosen) {
            int x = Math.round(rect.x() + 2 * unit);
            graphics.fill(x, Math.round(rect.y() + 5 * unit), x + Math.max(1, Math.round(2 * unit)),
                    Math.round(rect.bottom() - 5 * unit), ClickGuiDrawing.color(IridiumUi.ACCENT));
        }
        int text = primary ? IridiumUi.ON_PRIMARY : colors.text();
        var ink = IridiumUi.bounds(getMessage());
        float scale = Math.min(unit, Math.max(1, rect.width() - (icon == null ? 20 : 36) * unit) / Math.max(1, ink.width()));
        float x = item ? rect.x() + 10 * unit : rect.x() + (rect.width() - ink.width() * scale) / 2f;
        IridiumUi.label(graphics, getMessage(), x, rect.y() + (rect.height() - ink.height() * scale) / 2f,
                scale, ClickGuiDrawing.color(text));
        if (icon != null) ClickGuiDrawing.icon(graphics, icon, rect.right() - 22 * unit,
                rect.y() + (rect.height() - 12 * unit) / 2, 12 * unit,
                IridiumUi.blend(IridiumUi.TEXT, 0xFF788C5D, .7f));
    }
}
