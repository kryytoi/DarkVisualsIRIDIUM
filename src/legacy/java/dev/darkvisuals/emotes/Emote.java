package dev.darkvisuals.emotes;

import net.minecraft.client.model.player.PlayerModel;

public record Emote(String id, String translationKey, long durationMs, EmotePose pose) {

    @FunctionalInterface
    public interface EmotePose {

        void apply(PlayerModel model, float blend, float seconds);
    }
}
