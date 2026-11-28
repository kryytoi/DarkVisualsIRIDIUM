package com.example.darkiridium.client.ui;

import com.example.darkiridium.client.clickgui.ClickGuiKeybind;
import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.clickgui.GuiStyle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

abstract class AnimatedClickGuiScreen extends Screen {
    @FunctionalInterface protected interface Frame { void draw(int mouseX,int mouseY); }
    private final ClickGuiMotion motion=new ClickGuiMotion();
    private ClickGuiLayout.Rect window;
    private float animationScale=1,lift,alpha;
    protected AnimatedClickGuiScreen(Component title) { super(title); }
    protected void motionBounds(ClickGuiLayout.Rect bounds) { window=bounds; }
    protected float windowOpacity() { return alpha; }
    protected void renderFrame(GuiGraphics graphics,int mouseX,int mouseY,Frame draw) {
        long now=System.nanoTime(); alpha=motion.value(now);
        if(motion.finished(now)) { afterClose(); return; }
        animationScale=.96f+.04f*alpha; lift=window.height()*.025f*(1-alpha);
        var manager=ClickGuiManager.get();
        if(manager.style()==GuiStyle.DEFAULT) graphics.fill(0,0,width,height,IridiumUi.opacity(0xFF060609,alpha*.18f));
        float cx=window.x()+window.width()/2,cy=window.y()+window.height()/2;
        graphics.pose().pushMatrix();
        graphics.pose().translate(cx,cy+lift); graphics.pose().scale(animationScale,animationScale); graphics.pose().translate(-cx,-cy);
        ClickGuiDrawing.begin(manager.style(),alpha);
        try { draw.draw(Math.round(localX(mouseX)),Math.round(localY(mouseY))); }
        finally { ClickGuiDrawing.end(); graphics.pose().popMatrix(); }
    }
    private float localX(double x) { float cx=window.x()+window.width()/2; return (float)((x-cx)/animationScale+cx); }
    private float localY(double y) { float cy=window.y()+window.height()/2; return (float)((y-cy-lift)/animationScale+cy); }
    private MouseButtonEvent local(MouseButtonEvent event) { return new MouseButtonEvent(localX(event.x()),localY(event.y()),event.buttonInfo()); }
    @Override public void onClose() { motion.close(System.nanoTime()); clearFocus(); }
    protected void afterClose() { com.example.darkiridium.client.render.GlassPipeline.close(); minecraft.setScreen(null); }
    @Override public boolean keyPressed(KeyEvent event) {
        if(motion.closing()) return true;
        if(ClickGuiKeybind.matches(event) || event.key()==GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        return super.keyPressed(event);
    }
    @Override public final boolean mouseClicked(MouseButtonEvent event,boolean doubleClick) {
        if(motion.closing()) return true;
        if(ClickGuiKeybind.matches(event)) { onClose(); return true; }
        return clickLocal(local(event),doubleClick);
    }
    protected boolean clickLocal(MouseButtonEvent event,boolean doubleClick) { return super.mouseClicked(event,doubleClick); }
    @Override public boolean mouseDragged(MouseButtonEvent event,double dx,double dy) {
        return motion.closing() || super.mouseDragged(local(event),dx/animationScale,dy/animationScale);
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) { return super.mouseReleased(local(event)); }
    @Override public final boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        return motion.closing() || scrollLocal(localX(x),localY(y),horizontal,vertical);
    }
    protected boolean scrollLocal(double x,double y,double horizontal,double vertical) { return super.mouseScrolled(x,y,horizontal,vertical); }
    @Override public void renderBackground(GuiGraphics graphics,int mouseX,int mouseY,float delta) {}
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean isInGameUi() { return true; }
}
