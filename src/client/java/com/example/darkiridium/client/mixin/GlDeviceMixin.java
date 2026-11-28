package com.example.darkiridium.client.mixin;

import com.example.darkiridium.Darkiridium;
import com.mojang.blaze3d.opengl.GlDevice;
import com.mojang.blaze3d.opengl.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import static org.lwjgl.opengl.GL11.*;

@Mixin(GlDevice.class)
public abstract class GlDeviceMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void darkiridium$logGraphicsDevice(CallbackInfo ci) {
        Darkiridium.LOGGER.info("OpenGL: vendor={}, renderer={}, version={}",
                GlStateManager._getString(GL_VENDOR), GlStateManager._getString(GL_RENDERER),
                GlStateManager._getString(GL_VERSION));
    }
}
