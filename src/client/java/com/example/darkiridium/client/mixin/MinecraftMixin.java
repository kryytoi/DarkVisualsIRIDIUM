package com.example.darkiridium.client.mixin;

import com.example.darkiridium.client.ui.IridiumIntroScreen;
import com.example.darkiridium.client.ui.IridiumPauseScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen darkiridium$replaceMainMenu(Screen screen) {
        if (screen instanceof TitleScreen) return IridiumIntroScreen.initialMenu();
        if (screen instanceof PauseScreen pause && screen.getClass() == PauseScreen.class && pause.showsPauseMenu()) {
            return new IridiumPauseScreen();
        }
        return screen;
    }

    @Inject(method = "setScreen", at = @At("RETURN"))
    private void darkiridium$replaceFallbackMenu(Screen requestedScreen, CallbackInfo info) {
        Minecraft client = (Minecraft) (Object) this;
        // Minecraft can create a title screen internally when setScreen(null) has no world.
        if (client.screen instanceof TitleScreen) client.setScreen(IridiumIntroScreen.initialMenu());
    }
}
