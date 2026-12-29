package net.faetouched.fixes.mixin.effortlessbuildingexpanded;

import com.llamalad7.mixinextras.sugar.Local;
import net.faetouched.fixes.fix.small.TooSmall;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fix {@code building_expanded_small_players}: the one place that lets a request, an undo and a redo through, or not. */
@Mixin(targets = "sophisticated.building.systems.ServerBlockPlacer", remap = false)
public abstract class ServerBlockPlacerMixin {

    @Inject(method = "acquireRequest", at = @At("HEAD"), cancellable = true)
    private void faetouched_fixes$builds(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) Player player) {
        if (TooSmall.refused(player)) cir.setReturnValue(false);
    }
}
