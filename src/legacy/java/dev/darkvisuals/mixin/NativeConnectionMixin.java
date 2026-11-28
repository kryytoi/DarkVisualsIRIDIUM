package dev.darkvisuals.mixin;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.client.events.impl.EventPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import io.netty.channel.ChannelFutureListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Connection.class)
public class NativeConnectionMixin {
    @Inject(method="send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;Z)V",at=@At("HEAD"),cancellable=true)
    private void send(Packet<?> packet,ChannelFutureListener callback,boolean flush,CallbackInfo ci) {
        if(!Minecraft.getInstance().isSameThread()) return;
        var event=new EventPacket.Send(packet); darkvisuals.post(event); darkvisuals.post(new EventPacket.All(packet));
        if(event.isCancelled()) ci.cancel();
    }
}
