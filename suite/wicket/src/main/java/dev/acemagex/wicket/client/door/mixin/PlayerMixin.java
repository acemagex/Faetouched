package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Sessions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nothing hunts a player who still stands in the castle. */
@Mixin(Player.class)
public abstract class PlayerMixin {

    @Inject(method = "canBeSeenAsEnemy", at = @At("HEAD"), cancellable = true)
    private void wicket$unseen(final CallbackInfoReturnable<Boolean> ci) {
        if ((Object) this instanceof ServerPlayer p && Sessions.isBeside(p.server)) ci.setReturnValue(false);
    }
}
