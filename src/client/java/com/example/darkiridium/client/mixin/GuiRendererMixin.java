package com.example.darkiridium.client.mixin;

import com.example.darkiridium.client.render.GlassPipeline;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiRenderer.class)
public class GuiRendererMixin {
    @Inject(method="render",at=@At("HEAD"))
    private void darkiridium$renderGlass(CallbackInfo ci) { GlassPipeline.renderQueued(); }
    @Inject(method="render",at=@At("RETURN"))
    private void darkiridium$renderLegacy(CallbackInfo ci) { dev.darkvisuals.compat.BufferRenderer.flush(); }
    @Inject(method="close",at=@At("HEAD"))
    private void darkiridium$releaseGlass(CallbackInfo ci) { GlassPipeline.close(); }
}
