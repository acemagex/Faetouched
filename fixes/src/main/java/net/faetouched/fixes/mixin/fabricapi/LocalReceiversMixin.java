package net.faetouched.fixes.mixin.fabricapi;

import java.util.Map;

import net.faetouched.fixes.fix.fabricapi.LocalReceivers;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fix {@code fabric_local_receivers}: the table of each kind of packet is one that {@link ConnectionEndMixin} can reach. */
@Mixin(targets = "org.sinytra.fabric.networking_api.NeoNetworkRegistrar$NeoPayloadHandler", remap = false)
public abstract class LocalReceiversMixin {

    @Shadow
    @Final
    @Mutable
    private Map<Object, Object> localReceivers;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void faetouched_fixes$knownTable(CallbackInfo ci) {
        localReceivers = LocalReceivers.table();
    }
}
