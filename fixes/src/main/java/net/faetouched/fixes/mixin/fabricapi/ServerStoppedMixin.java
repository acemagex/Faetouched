package net.faetouched.fixes.mixin.fabricapi;

import net.faetouched.fixes.fix.fabricapi.EndedConnections;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code fabric_local_receivers}, for guests in a game opened to the network. When the host leaves, the game takes each guest
 * out of the list of players first, so their connections are never ended and {@link ConnectionEndMixin} doesn't see them go.
 */
@Mixin(MinecraftServer.class)
public abstract class ServerStoppedMixin {

    @Inject(method = "stopServer", at = @At("RETURN"))
    private void faetouched_fixes$forgetReceivers(CallbackInfo ci) {
        EndedConnections.forgetAllOf((MinecraftServer) (Object) this);
    }
}
