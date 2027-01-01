package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Watch;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nothing hunts a player for whom the way is not open yet. */
@Mixin(Player.class)
public abstract class PlayerMixin {

    @Inject(method = "canBeSeenAsEnemy", at = @At("HEAD"), cancellable = true)
    private void wicket$unseen(final CallbackInfoReturnable<Boolean> ci) {
        if ((Object) this instanceof ServerPlayer p && Watch.stands(p)) ci.setReturnValue(false);
    }
}
