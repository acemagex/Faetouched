package net.faetouched.fixes.mixin.caelus;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.faetouched.fixes.fix.caelus.FlightGate;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code caelus_flight_gate}: during {@link FlightGate}'s probe, the chest check in
 * {@code tryToStartFallFlying()} passes (Caelus has already said ALLOW), so only the other
 * conditions and the gates other mods hook there decide. A wrapper, not a redirect, so other
 * mods' changes to the same call still chain.
 */
@Mixin(Player.class)
public abstract class PlayerFallFlyingProbeMixin {

    @ModifyExpressionValue(
            method = "tryToStartFallFlying()Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;canElytraFly(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private boolean faetouched_fixes$passChestCheckDuringProbe(boolean original) {
        return original || FlightGate.isProbing((Player) (Object) this);
    }
}
