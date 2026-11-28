package dev.darkvisuals.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;

public class LegacyDeathScreen extends net.minecraft.client.gui.screens.DeathScreen {
    public LegacyDeathScreen(Component message,boolean hardcore) { super(message,hardcore,Minecraft.getInstance().player); }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice) { return mouseClicked(e.x(),e.y(),e.button()); }
    public boolean mouseClicked(double x,double y,int button) { return super.mouseClicked(new MouseButtonEvent(x,y,new MouseButtonInfo(button,0)),false); }
    @Override public boolean keyPressed(KeyEvent event) { return keyPressed(event.key(),event.scancode(),event.modifiers()); }
    public boolean keyPressed(int key,int scan,int modifiers) { return super.keyPressed(new KeyEvent(key,scan,modifiers)); }
}
