package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Guard;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Connection.class)
public abstract class ConnectionMixin {

    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"))
    private void wicket$reads(final ChannelHandlerContext c, final Packet<?> p, final CallbackInfo ci) {
        Guard.read((Connection) (Object) this, true);
    }

    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V", at = @At("RETURN"))
    private void wicket$hasRead(final ChannelHandlerContext c, final Packet<?> p, final CallbackInfo ci) {
        Guard.read((Connection) (Object) this, false);
    }

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;Z)V", at = @At("HEAD"), cancellable = true)
    private void wicket$sends(final Packet<?> p, final PacketSendListener l, final boolean flush, final CallbackInfo ci) {
        if (!Guard.maySend((Connection) (Object) this, p)) ci.cancel();
    }
}
