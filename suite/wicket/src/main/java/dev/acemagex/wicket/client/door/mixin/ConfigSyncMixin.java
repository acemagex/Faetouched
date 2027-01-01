package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Sessions;
import net.neoforged.neoforge.network.ConfigSync;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The settings of a server exist once in the game. While a world is open they are its own. */
@Mixin(value = ConfigSync.class, remap = false)
public abstract class ConfigSyncMixin {

    @Inject(method = "receiveSyncedConfig", at = @At("HEAD"), cancellable = true)
    private static void wicket$keeps(final byte[] contents, final String file, final CallbackInfo ci) {
        if (Sessions.sparesTheWorld()) ci.cancel();
    }
}
