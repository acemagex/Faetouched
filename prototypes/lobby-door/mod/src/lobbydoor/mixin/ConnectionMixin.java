package lobbydoor.mixin;

import io.netty.channel.ChannelHandlerContext;
import lobbydoor.Guard;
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
    private void lobbydoor$in(ChannelHandlerContext c, Packet<?> p, CallbackInfo ci) {
        Guard.arrived((Connection) (Object) this, p);
        Guard.read((Connection) (Object) this, true);
    }

    @Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V", at = @At("RETURN"))
    private void lobbydoor$out(ChannelHandlerContext c, Packet<?> p, CallbackInfo ci) { Guard.read((Connection) (Object) this, false); }

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;Z)V", at = @At("HEAD"), cancellable = true)
    private void lobbydoor$send(Packet<?> p, PacketSendListener l, boolean flush, CallbackInfo ci) { if (!Guard.maySend((Connection) (Object) this, p)) ci.cancel(); }
}
