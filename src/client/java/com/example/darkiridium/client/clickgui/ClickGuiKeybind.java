package com.example.darkiridium.client.clickgui;

import com.example.darkiridium.Darkiridium;
import com.example.darkiridium.client.ui.ClickGuiScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class ClickGuiKeybind {
    private static KeyMapping binding;
    private ClickGuiKeybind() {}
    public static void register() {
        binding = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.darkiridium.clickgui", InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT, KeyMapping.Category.register(Darkiridium.id("client"))));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            boolean pressed = false;
            while (binding.consumeClick()) pressed = true;
            if (pressed && client.level != null && client.player != null && client.screen == null && client.getOverlay() == null)
                client.setScreen(new ClickGuiScreen());
        });
    }
    public static boolean matches(KeyEvent event) { return binding != null && binding.matches(event); }
    public static boolean matches(MouseButtonEvent event) { return binding != null && binding.matchesMouse(event); }
    public static void assign(KeyEvent event, net.minecraft.client.Options options) {
        if (binding == null) return;
        binding.setKey(InputConstants.getKey(event));
        KeyMapping.resetMapping();
        options.save();
    }
    public static Component keyName() { return binding == null ? Component.literal("Right Shift") : binding.getTranslatedKeyMessage(); }
}
