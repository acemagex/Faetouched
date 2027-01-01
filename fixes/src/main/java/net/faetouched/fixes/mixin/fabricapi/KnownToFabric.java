package net.faetouched.fixes.mixin.fabricapi;

import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Fix {@code fabric_early_packets}: whether a mod has told Fabric's networking of a kind of packet. */
@Mixin(targets = "org.sinytra.fabric.networking_api.NeoNetworkRegistrar", remap = false)
public interface KnownToFabric {

    @Invoker("hasCodecFor")
    static boolean faetouched_fixes$knows(ConnectionProtocol protocol, PacketFlow flow, ResourceLocation id) {
        throw new AssertionError();
    }
}
