package net.faetouched.fixes.mixin.icarus;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.faetouched.fixes.fix.small.SmallPace;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code icarus_small_players}: wings pull toward half as fast again as the look is long, so a shorter look is a slower flight. */
@Mixin(targets = "dev.cammiescorner.icarus.client.IcarusClient", remap = false)
public abstract class IcarusClientMixin {

    @ModifyExpressionValue(method = "onPlayerTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/AbstractClientPlayer;getLookAngle()Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 faetouched_fixes$pulls(Vec3 own, @Local(argsOnly = true) AbstractClientPlayer player) {
        return own.scale(SmallPace.air(player));
    }
}
