package com.example.darkiridium.client.hud;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.ui.IridiumUi;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import org.lwjgl.glfw.GLFW;

public final class HudEditorScreen extends Screen {
    private final Screen parent;
    private HudFeature.Element moving;
    private double offsetX,offsetY;
    private String error;
    public HudEditorScreen(Screen parent) { super(IridiumUi.tr("darkiridium.hud.editor")); this.parent=parent; }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float delta) {}
    @Override public void render(GuiGraphics g,int x,int y,float delta) {
        if(minecraft.player==null) { onClose(); return; }
        drawGrid(g);
        HudRenderer.render(g,delta,true);
        for(var rect:HudRenderer.bounds().values()) IridiumUi.outline(g,rect.x()-1,rect.y()-1,rect.width()+2,rect.height()+2,
                rect.contains(x,y)?ClickGuiManager.get().theme().accent():0x776F6D82);
        var label=IridiumUi.tr(error==null?"darkiridium.hud.editor.help":error);
        if (moving == null) {
            int rail = Math.min(width - 12, 304), railY = 6;
            IridiumUi.surface(g,(width-rail)/2,railY,rail,18,0xEE17171D);
            float scale = Math.min(.83f, (rail - 12f) / Math.max(1, IridiumUi.bounds(label).width()));
            IridiumUi.centered(g,label,width/2f,railY+5,scale,error==null?IridiumUi.TEXT:IridiumUi.ERROR);
            HudRenderer.showDetails(g,x,y);
        }
        super.render(g,x,y,delta);
    }
    private void drawGrid(GuiGraphics graphics) {
        graphics.fill(0, 0, width, height, 0x2408090D);
        for (int x = 8; x < width; x += 8) graphics.fill(x, 0, x + 1, height, x % 32 == 0 ? 0x286D7082 : 0x126D7082);
        for (int y = 8; y < height; y += 8) graphics.fill(0, y, width, y + 1, y % 32 == 0 ? 0x286D7082 : 0x126D7082);
        var rect = moving == null ? null : HudRenderer.bounds().get(moving);
        int centerX = width / 2, centerY = height / 2;
        int accent = ClickGuiManager.get().theme().accent();
        boolean alignedX = rect != null && Math.abs(rect.x() + rect.width() / 2.0 - width / 2.0) <= 1;
        boolean alignedY = rect != null && Math.abs(rect.y() + rect.height() / 2.0 - height / 2.0) <= 1;
        graphics.fill(centerX, 0, centerX + 1, height, IridiumUi.opacity(accent, alignedX ? .9f : .26f));
        graphics.fill(0, centerY, width, centerY + 1, IridiumUi.opacity(accent, alignedY ? .9f : .26f));
    }
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean doubleClick) {
        if(event.button()!=0) return super.mouseClicked(event,doubleClick);
        for(var element:HudFeature.Element.values()) {
            var rect=HudRenderer.bounds().get(element);
            if(rect!=null && rect.contains(event.x(),event.y())) {
                moving=element; offsetX=event.x()-rect.x(); offsetY=event.y()-rect.y(); return true;
            }
        }
        return super.mouseClicked(event,doubleClick);
    }
    @Override public boolean mouseDragged(MouseButtonEvent event,double dx,double dy) {
        if(moving==null) return super.mouseDragged(event,dx,dy);
        var rect=HudRenderer.bounds().get(moving);
        if(rect!=null) {
            boolean free = (event.buttonInfo().modifiers() & GLFW.GLFW_MOD_SHIFT) != 0;
            double x = HudMath.snap(event.x() - offsetX, width, rect.width(), free);
            double y = HudMath.snap(event.y() - offsetY, height, rect.height(), free);
            HudRenderer.FEATURE.position(moving, HudMath.normalized(x - 4, width - 8, rect.width()),
                    HudMath.normalized(y - 4, height - 8, rect.height()));
        }
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if(moving!=null) { moving=null; save(); return true; }
        return super.mouseReleased(event);
    }
    private boolean save() {
        try { ClickGuiManager.get().saveSettings(); error=null; return true; }
        catch(Exception failure) { error="darkiridium.clickgui.write_error"; Darkiridium.LOGGER.warn("Could not save HUD positions",failure); return false; }
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { if(save()) minecraft.setScreen(parent); }
}
