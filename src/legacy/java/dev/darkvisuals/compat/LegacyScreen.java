package dev.darkvisuals.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;

public abstract class LegacyScreen extends net.minecraft.client.gui.screens.Screen {
    protected LegacyScreen(Component title) { super(title); }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean doubleClick) { return mouseClicked(e.x(),e.y(),e.button()); }
    public boolean mouseClicked(double x,double y,int button) { return super.mouseClicked(mouse(x,y,button),false); }
    @Override public boolean mouseReleased(MouseButtonEvent e) { return mouseReleased(e.x(),e.y(),e.button()); }
    public boolean mouseReleased(double x,double y,int button) { return super.mouseReleased(mouse(x,y,button)); }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy) { return mouseDragged(e.x(),e.y(),e.button(),dx,dy); }
    public boolean mouseDragged(double x,double y,int button,double dx,double dy) { return super.mouseDragged(mouse(x,y,button),dx,dy); }
    @Override public boolean keyPressed(KeyEvent e) { return keyPressed(e.key(),e.scancode(),e.modifiers()); }
    public boolean keyPressed(int key,int scan,int mods) { return super.keyPressed(new KeyEvent(key,scan,mods)); }
    @Override public boolean keyReleased(KeyEvent e) { return keyReleased(e.key(),e.scancode(),e.modifiers()); }
    public boolean keyReleased(int key,int scan,int mods) { return super.keyReleased(new KeyEvent(key,scan,mods)); }
    @Override public boolean charTyped(CharacterEvent e) { return e.codepoint()<=Character.MAX_VALUE?charTyped((char)e.codepoint(),e.modifiers()):super.charTyped(e); }
    public boolean charTyped(char character,int mods) { return super.charTyped(new CharacterEvent(character,mods)); }
    @Override public void resize(int width,int height) { resize(Minecraft.getInstance(),width,height); }
    public void resize(Minecraft client,int width,int height) { super.resize(width,height); }
    private static MouseButtonEvent mouse(double x,double y,int button) { return new MouseButtonEvent(x,y,new MouseButtonInfo(button,0)); }
}
