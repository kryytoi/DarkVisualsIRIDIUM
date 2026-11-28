package dev.darkvisuals.mixin;

import dev.darkvisuals.emotes.EmoteRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.UUID;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

@Mixin(AvatarRenderState.class)
public class PlayerEmoteRenderStateMixin implements EmoteRenderState {

    @Unique
    private UUID darkvisuals$emoteOwner;

    @Override
    public UUID darkvisuals$getEmoteOwner() {
        return darkvisuals$emoteOwner;
    }

    @Override
    public void darkvisuals$setEmoteOwner(UUID uuid) {
        this.darkvisuals$emoteOwner = uuid;
    }
}
