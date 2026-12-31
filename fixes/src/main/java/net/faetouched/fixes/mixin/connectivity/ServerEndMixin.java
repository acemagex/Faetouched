package net.faetouched.fixes.mixin.connectivity;

import java.util.Collections;

import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code connectivity_closed_worlds}. For its network statistics Connectivity keeps the largest packet of each kind for five
 * minutes, whole. The one that lets a player in lists the dimensions through the server's own table, and so holds the server.
 * The numbers of a world that is closed are of no use to the next one.
 */
@Mixin(IntegratedServer.class)
public abstract class ServerEndMixin {

    @Inject(method = "stopServer", at = @At("RETURN"))
    private void faetouched_fixes$forgetPackets(CallbackInfo ci) {
        Collections.fill(NetworkStatsAccess.faetouched_fixes$minutes(), null);
        NetworkStatsAccess.faetouched_fixes$now().clear();
    }
}
