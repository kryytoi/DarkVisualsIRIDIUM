package dev.darkvisuals.mixin;

import dev.darkvisuals.emotes.EmoteManager;
import dev.darkvisuals.emotes.EmoteRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

@Mixin(PlayerModel.class)
public abstract class PlayerEmoteModelMixin extends HumanoidModel<AvatarRenderState> {

    @Shadow @Final public ModelPart leftSleeve;
    @Shadow @Final public ModelPart rightSleeve;
    @Shadow @Final public ModelPart leftPants;
    @Shadow @Final public ModelPart rightPants;
    @Shadow @Final public ModelPart jacket;

    protected PlayerEmoteModelMixin(ModelPart root) {
        super(root);
    }

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V",
            at = @At("TAIL"))
    private void darkvisuals$applyEmote(AvatarRenderState state, CallbackInfo ci) {
        if (!(state instanceof EmoteRenderState emoteState)) return;
        UUID owner = emoteState.darkvisuals$getEmoteOwner();
        if (owner == null) return;

        EmoteManager.ActiveEmote active = EmoteManager.getActive(owner);
        if (active == null) return;

        active.emote().pose().apply((PlayerModel) (Object) this, active.blend(), active.seconds());

        this.rightSleeve.loadPose(this.rightArm.storePose());
        this.leftSleeve.loadPose(this.leftArm.storePose());
        this.rightPants.loadPose(this.rightLeg.storePose());
        this.leftPants.loadPose(this.leftLeg.storePose());
        this.jacket.loadPose(this.body.storePose());
        this.hat.loadPose(this.head.storePose());
    }
}
