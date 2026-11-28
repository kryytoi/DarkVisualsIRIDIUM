package com.example.darkiridium.client.feature;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import java.io.IOException;

public final class FeatureBinds {
    private FeatureBinds() {}
    public static Component keyName(int code) {
        return code<0 ? Component.literal("BIND") : InputConstants.Type.KEYSYM.getOrCreate(code).getDisplayName();
    }
    public static void key(int action,KeyEvent event) {
        var client=Minecraft.getInstance();
        if(action!=GLFW.GLFW_PRESS || client.player==null || client.level==null || client.screen!=null || client.getOverlay()!=null) return;
        var manager=ClickGuiManager.get();
        for(var feature:manager.features().features()) {
            if(manager.bind(feature)!=event.key()) continue;
            try { manager.toggleFromBind(feature); }
            catch(IOException|RuntimeException failure) { Darkiridium.LOGGER.warn("Could not toggle bound feature {}",feature.id(),failure); }
        }
    }
}
