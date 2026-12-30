package net.faetouched.fixes.mixin.aileron;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.faetouched.fixes.fix.small.SmallPace;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code aileron_small_players}: the dash that a charge from a campfire's smoke gives. */
@Mixin(targets = "com.lodestar.aileron.client.AileronClient", remap = false)
public abstract class AileronClientMixin {

    @ModifyExpressionValue(method = "localPlayerTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;getLookAngle()Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 faetouched_fixes$dashes(Vec3 own, @Local(argsOnly = true) Player player) {
        return own.scale(SmallPace.air(player));
    }
}
