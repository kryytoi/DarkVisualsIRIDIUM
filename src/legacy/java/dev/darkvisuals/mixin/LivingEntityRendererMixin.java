package dev.darkvisuals.mixin;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.render.HitColor;
import dev.darkvisuals.client.managers.ThemeManager;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {
    @Inject(method="getModelTint",at=@At("RETURN"),cancellable=true)
    private void tint(LivingEntityRenderState state,CallbackInfoReturnable<Integer> cir) {
        var module=darkvisuals.getInstance().getModuleManager().getModule(HitColor.class);
        if(module==null || !module.isToggled() || !state.hasRedOverlay) return;
        var color=ThemeManager.getInstance().getCurrentTheme().getBackgroundColor();
        int alpha=Math.clamp((int)(255*module.alpha.getValue()),0,255);
        cir.setReturnValue((alpha<<24)|(color.getRGB()&0xffffff));
        state.hasRedOverlay=false;
    }
}
