package com.example.darkiridium.smoke.mixin;

import com.example.darkiridium.smoke.MenuSmokeTest;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The framebuffer is cleared before ticks; capture only after the GUI has rendered. */
@Mixin(GameRenderer.class)
public abstract class SmokeRenderMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void darkiridium$captureRenderedMenu(CallbackInfo info) {
        MenuSmokeTest.capturePending();
    }
}
