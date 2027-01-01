package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Watch;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Before the way is open, and once the world is given up, whoever stands in the castle neither starves nor drowns nor loses an effect over there. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {

    @Inject(method = "doTick", at = @At("HEAD"), cancellable = true)
    private void wicket$stands(final CallbackInfo ci) {
        final ServerPlayer p = (ServerPlayer) (Object) this;
        Watch.keepsAlive(p);
        if (Watch.skipsTheirTick(p)) ci.cancel();
    }

    /** Their world may be closed before they have another tick. The health is written further in. */
    @Inject(method = "addAdditionalSaveData", at = @At("HEAD"))
    private void wicket$isWrittenDown(final CompoundTag tag, final CallbackInfo ci) {
        Watch.keepsAlive((ServerPlayer) (Object) this);
    }
}
