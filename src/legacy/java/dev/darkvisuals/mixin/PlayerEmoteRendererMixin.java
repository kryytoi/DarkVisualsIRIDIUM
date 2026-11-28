package dev.darkvisuals.mixin;

import dev.darkvisuals.emotes.EmoteRenderState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public class PlayerEmoteRendererMixin {

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"))
    private void darkvisuals$captureEmoteOwner(net.minecraft.world.entity.Avatar player, AvatarRenderState state, float tickDelta, CallbackInfo ci) {
        ((EmoteRenderState) state).darkvisuals$setEmoteOwner(player.getUUID());
    }
}
