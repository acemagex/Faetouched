package lobbydoor.mixin;

import lobbydoor.Sessions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin {
    @Inject(method = "canBeSeenAsEnemy", at = @At("HEAD"), cancellable = true)
    private void lobbydoor$hidden(CallbackInfoReturnable<Boolean> ci) { if ((Object) this instanceof ServerPlayer p && Sessions.isWaiting(p.server)) ci.setReturnValue(false); }
}
