package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Sessions;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.payload.RegistryDataMapSyncPayload;
import net.neoforged.neoforge.registries.ClientRegistryManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The same for what data packs say about the game's own blocks and items. */
@Mixin(value = ClientRegistryManager.class, remap = false)
public abstract class ClientRegistryManagerMixin {

    @Inject(method = "handleDataMapSync", at = @At("HEAD"), cancellable = true)
    private static void wicket$keeps(final RegistryDataMapSyncPayload<?> p, final IPayloadContext c, final CallbackInfo ci) {
        if (Sessions.sparesTheWorld()) ci.cancel();
    }
}
