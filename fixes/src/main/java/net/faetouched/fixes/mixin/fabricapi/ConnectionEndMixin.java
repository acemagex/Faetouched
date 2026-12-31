package net.faetouched.fixes.mixin.fabricapi;

import net.faetouched.fixes.fix.fabricapi.EndedConnections;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fix {@code fabric_local_receivers}: after the game and the mods have been told that a connection is over, its receivers go. */
@Mixin(Connection.class)
public abstract class ConnectionEndMixin {

    @Inject(method = "handleDisconnection", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/network/PacketListener;onDisconnect(Lnet/minecraft/network/DisconnectionDetails;)V"))
    private void faetouched_fixes$forgetReceivers(CallbackInfo ci) {
        EndedConnections.forget((Connection) (Object) this);
    }
}
