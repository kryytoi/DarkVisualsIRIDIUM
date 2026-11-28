package dev.darkvisuals.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.impl.render.TnTEffect;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.TntRenderer;
import net.minecraft.client.renderer.entity.state.TntRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TntRenderer.class)
public abstract class TntFuseRenderMixin {
    @Inject(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/TntRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V",
                    ordinal = 0, shift = At.Shift.AFTER)
    )
    private void darkiridium$renderFuse(TntRenderState state, PoseStack pose, SubmitNodeCollector collector,
                                        CameraRenderState camera, CallbackInfo callback) {
        var effect = darkvisuals.getInstance().getModuleManager().getModule(TnTEffect.class);
        if (effect == null || !effect.isEnabled() || state.blockState == null) return;

        // Vanilla has pushed the block pose and moved its origin to the center of the TNT.
        if (effect.fusePulse.getValue()) {
            float scale = effect.getFusePulseScale(state.fuseRemainingInTicks);
            pose.scale(scale, scale, scale);
        }
        if (effect.fuseGlow.getValue()) effect.queueFuseGlow(state);
    }
}
