package com.example.darkiridium.client.mixin;

import com.example.darkiridium.client.feature.FeatureBinds;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
    @Inject(method="keyPress",at=@At("HEAD"),cancellable=true)
    private void darkiridium$featureBinds(long window,int action,KeyEvent event,CallbackInfo ci) {
        if(com.example.darkiridium.client.ui.IridiumBrowserScreen.shortcut(window,action,event)) { ci.cancel(); return; }
        FeatureBinds.key(action,event);
    }
}
