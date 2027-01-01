package net.faetouched.fixes.mixin.fabricapi;

import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientCommonPacketListener;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerCommonPacketListener;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code fabric_early_packets}. NeoForge ends a connection over a packet that nobody is entered for, and it does so in two
 * places. The NeoForge port of Fabric's networking lets a packet of a kind that Fabric knows pass over the first without harm. Here
 * the second does the same: the kind is known, but no mod of this game or server has listened to it yet, for anybody.
 *
 * <p>Both are the packet's own thread, before anything of the packet is used.
 */
@Mixin(value = NetworkRegistry.class, remap = false)
public abstract class EarlyPacketMixin {

    @Inject(method = "handleModdedPayload(Lnet/minecraft/network/protocol/common/ServerCommonPacketListener;"
            + "Lnet/minecraft/network/protocol/common/ServerboundCustomPayloadPacket;)V", cancellable = true,
            at = @At(value = "INVOKE", target = "Lorg/slf4j/Logger;error(Ljava/lang/String;Ljava/lang/Object;)V", ordinal = 0))
    private static void faetouched_fixes$unheardOnServer(ServerCommonPacketListener listener, ServerboundCustomPayloadPacket packet,
                                                         CallbackInfo ci) {
        if (KnownToFabric.faetouched_fixes$knows(listener.protocol(), PacketFlow.SERVERBOUND, packet.payload().type().id())) {
            ci.cancel();
        }
    }

    @Inject(method = "handleModdedPayload(Lnet/minecraft/network/protocol/common/ClientCommonPacketListener;"
            + "Lnet/minecraft/network/protocol/common/ClientboundCustomPayloadPacket;)V", cancellable = true,
            at = @At(value = "INVOKE", target = "Lorg/slf4j/Logger;error(Ljava/lang/String;)V", ordinal = 0))
    private static void faetouched_fixes$unheardInGame(ClientCommonPacketListener listener, ClientboundCustomPayloadPacket packet,
                                                       CallbackInfo ci) {
        if (KnownToFabric.faetouched_fixes$knows(listener.protocol(), PacketFlow.CLIENTBOUND, packet.payload().type().id())) {
            ci.cancel();
        }
    }
}
