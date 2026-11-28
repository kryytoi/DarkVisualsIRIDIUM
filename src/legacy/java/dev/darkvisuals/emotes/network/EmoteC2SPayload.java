package dev.darkvisuals.emotes.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record EmoteC2SPayload(String emoteId) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<EmoteC2SPayload> ID =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("darkvisuals", "emote_play"));

    public static final StreamCodec<RegistryFriendlyByteBuf, EmoteC2SPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, EmoteC2SPayload::emoteId, EmoteC2SPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return ID;
    }
}
