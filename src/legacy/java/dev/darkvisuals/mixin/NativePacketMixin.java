package dev.darkvisuals.mixin;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.client.events.impl.EventPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ClientPacketListener.class)
public class NativePacketMixin {
    @Inject(method={"handleEntityEvent","handleRemoveEntities","handleSetHealth","handleSetEntityData",
            "handleDamageEvent","handleExplosion","handleSoundEvent","handleSoundEntityEvent","handleSystemChat",
            "handleContainerContent","handleContainerSetSlot","handleSetTime","handleSetEquipment",
            "handleAnimate","handleTakeItemEntity"},at=@At("HEAD"),cancellable=true)
    private void receive(@Coerce Packet<?> packet,CallbackInfo ci) {
        if(!Minecraft.getInstance().isSameThread()) return;
        var event=new EventPacket.Receive(packet); darkvisuals.post(event); darkvisuals.post(new EventPacket.All(packet));
        if(packet instanceof net.minecraft.network.protocol.game.ClientboundExplodePacket explosion)
            darkvisuals.post(new dev.darkvisuals.client.events.impl.EventExplosion(explosion.center()));
        if(event.isCancelled()) ci.cancel();
    }
}
