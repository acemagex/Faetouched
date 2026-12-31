package net.faetouched.fixes.mixin.fabricapi;

import net.faetouched.fixes.fix.fabricapi.EndedConnections;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code fabric_local_receivers_client}. Whoever leaves a world by themself is never told of the end of the connection: the
 * game drops its own half without {@code handleDisconnection}, so {@link ConnectionEndMixin} doesn't see it.
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientLeftMixin {

    @Inject(method = "close", at = @At("TAIL"))
    private void faetouched_fixes$forgetReceivers(CallbackInfo ci) {
        EndedConnections.forget(((ClientPacketListener) (Object) this).getConnection());
    }
}
