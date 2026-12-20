package net.faetouched.fixes.mixin.commonnetworking;

import java.util.Map;

import net.faetouched.fixes.fix.commonnetworking.PacketQueue;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code commonnetworking_packet_queue}: the map Common Network queues early packet registrations in is a
 * plain {@code HashMap} that mods put into from several threads (see {@link PacketQueue}). It is replaced at the
 * end of the class's static initialiser, before any thread can use it. The target is named as a string, so
 * Common Network isn't needed at compile time.
 */
@Mixin(targets = "commonnetwork.networking.DelayedPacketRegistrationHandler", remap = false)
public abstract class PacketQueueMixin {

    @Shadow
    @Final
    @Mutable
    private static Map<Class<?>, Object> QUEUED_PACKET_MAP;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void faetouched_fixes$concurrentQueue(CallbackInfo ci) {
        QUEUED_PACKET_MAP = PacketQueue.concurrent(QUEUED_PACKET_MAP);
    }
}
