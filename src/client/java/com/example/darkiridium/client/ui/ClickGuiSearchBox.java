package com.example.darkiridium.client.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import java.util.function.IntSupplier;

/** Scales vanilla editing/cursor behavior and hit testing together with the reference layout. */
final class ClickGuiSearchBox extends EditBox {
    private final float fontScale, textX, textY, inputWidth;
    private final Component hint;
    private final IntSupplier hintColor;

    ClickGuiSearchBox(ClickGuiLayout layout, Component hint, IntSupplier hintColor) {
        super(ClickGuiText.inputFont(), Math.round(layout.rx(144)), Math.round(layout.search().y()),
                Math.round(layout.p(2206)), layout.search().ih(), ClickGuiText.styled(hint, ClickGuiText.Face.REGULAR));
        this.fontScale = layout.p(28) / 11;
        this.textX = layout.rx(144); this.inputWidth = layout.p(2206);
        var capitals = ClickGuiText.bounds(Component.literal("H"), ClickGuiText.Face.REGULAR);
        float top = layout.search().y() + (layout.search().height() - capitals.height() * fontScale) / 2;
        this.textY = top - capitals.top() * fontScale;
        this.hint = hint; this.hintColor = hintColor;
        setBordered(false); setTextShadow(false); setMaxLength(64);
    }
    @Override public int getInnerWidth() { return Math.max(1, Math.round(inputWidth / fontScale)); }
    private void local(Runnable action) {
        int x = getX(), y = getY(), w = width, h = height;
        try { setX(0); setY(0); width = getInnerWidth(); height = 14; action.run(); }
        finally { setX(x); setY(y); width = w; height = h; }
    }
    @Override public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        graphics.pose().pushMatrix(); graphics.pose().translate(textX, textY); graphics.pose().scale(fontScale, fontScale);
        try { local(() -> super.renderWidget(graphics, Math.round((mouseX-textX)/fontScale), Math.round((mouseY-textY)/fontScale), delta)); }
        finally { graphics.pose().popMatrix(); }
        if (getValue().isEmpty() && !isFocused()) {
            var ink = ClickGuiText.bounds(hint, ClickGuiText.Face.REGULAR);
            ClickGuiText.label(graphics, hint, textX, textY + ink.top() * fontScale, fontScale * 11,
                    ClickGuiText.Face.REGULAR, hintColor.getAsInt());
        }
    }
    private MouseButtonEvent localEvent(MouseButtonEvent event) {
        return new MouseButtonEvent((event.x()-textX)/fontScale, (event.y()-textY)/fontScale, event.buttonInfo());
    }
    @Override public void onClick(MouseButtonEvent event, boolean doubleClick) { local(() -> super.onClick(localEvent(event), doubleClick)); }
    @Override protected void onDrag(MouseButtonEvent event, double dx, double dy) {
        local(() -> super.onDrag(localEvent(event), dx/fontScale, dy/fontScale));
    }
}
