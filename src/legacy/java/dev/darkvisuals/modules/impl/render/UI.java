package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.client.events.impl.EventTick;
import meteordevelopment.orbit.EventHandler;
import com.example.darkiridium.client.ui.ClickGuiScreen;

/** The current Dark Iridium GUI replaces the former Dark Visuals GUI. */
public final class UI extends Module {
    public UI() { super("UI",Category.Render,"darkiridium.clickgui.settings"); }
    @Override public void onEnable() {
        if(fullNullCheck()) return;
        super.onEnable(); mc.setScreen(new ClickGuiScreen());
    }
    @EventHandler public void tick(EventTick event) { if(!(mc.screen instanceof ClickGuiScreen)) super.onDisable(); }
    @Override public void onDisable() { super.onDisable(); if(mc.screen instanceof ClickGuiScreen screen) screen.onClose(); }
}
