package com.example.darkiridium.client.mixin;

import com.example.darkiridium.client.cosmetic.GlassesState;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public abstract class PreviewOpacityMixin {
    @Shadow public abstract Identifier getTextureLocation(LivingEntityRenderState state);
    @Inject(method="getRenderType",at=@At("HEAD"),cancellable=true)
    private void darkiridium$previewType(LivingEntityRenderState state,boolean visible,boolean ghost,boolean outline,CallbackInfoReturnable<RenderType> ci) {
        if(state instanceof GlassesState preview && preview.darkiridium$previewAlpha()<1)
            ci.setReturnValue(RenderTypes.entityTranslucent(getTextureLocation(state)));
    }
    @Inject(method="getModelTint",at=@At("RETURN"),cancellable=true)
    private void darkiridium$previewTint(LivingEntityRenderState state,CallbackInfoReturnable<Integer> ci) {
        if(state instanceof GlassesState preview && preview.darkiridium$previewAlpha()<1) {
            int color=ci.getReturnValue();
            ci.setReturnValue((Math.round((color>>>24)*preview.darkiridium$previewAlpha())<<24)|(color&0xFFFFFF));
        }
    }
}
