package lobbydoor.mixin;

import lobbydoor.Sessions;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Whoever still stands in the lobby neither starves nor drowns nor loses an effect in their save. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Inject(method = "doTick", at = @At("HEAD"), cancellable = true)
    private void lobbydoor$wait(CallbackInfo ci) { if (Sessions.isWaiting(((ServerPlayer) (Object) this).server)) ci.cancel(); }
}
