package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Sessions;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Whoever still stands in the castle neither starves nor drowns nor loses an effect in their world. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {

    @Inject(method = "doTick", at = @At("HEAD"), cancellable = true)
    private void wicket$stands(final CallbackInfo ci) {
        if (Sessions.isBeside(((ServerPlayer) (Object) this).server)) ci.cancel();
    }
}
