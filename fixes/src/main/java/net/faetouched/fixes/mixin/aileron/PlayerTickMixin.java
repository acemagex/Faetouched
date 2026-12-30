package net.faetouched.fixes.mixin.aileron;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.faetouched.fixes.core.MergedMethod;
import net.faetouched.fixes.fix.small.SmallPace;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code aileron_small_players}: the pushes of a boost and of a campfire below. Aileron's own mixin puts them into the
 * player's class, under a name that Mixin makes up, so this one comes after it and finds the method by {@link MergedMethod}.
 */
@Mixin(value = Player.class, priority = 1500)
public abstract class PlayerTickMixin {

    @Unique
    private static final String POST_TICK = "@Faetouched:Merged(com.lodestar.aileron.mixin.PlayerEntityMixin postTick)";

    @Dynamic("Aileron's PlayerEntityMixin.postTick")
    @ModifyExpressionValue(method = POST_TICK, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/entity/player/Player;getLookAngle()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 faetouched_fixes$boosts(Vec3 own) {
        return own.scale(faetouched_fixes$share());
    }

    /** How much faster a campfire makes them rise in a tick. */
    @Dynamic("Aileron's PlayerEntityMixin.postTick")
    @ModifyExpressionValue(method = POST_TICK, at = @At(value = "INVOKE", ordinal = 0,
            target = "Ljava/lang/Math;min(DD)D"))
    private double faetouched_fixes$lifts(double own) {
        return own * faetouched_fixes$share();
    }

    /** How fast they rise at most. */
    @Dynamic("Aileron's PlayerEntityMixin.postTick")
    @ModifyExpressionValue(method = POST_TICK, at = @At(value = "INVOKE", ordinal = 1,
            target = "Ljava/lang/Math;min(DD)D"))
    private double faetouched_fixes$rises(double own) {
        return Math.min(own, faetouched_fixes$share());
    }

    @Unique
    private double faetouched_fixes$share() {
        return SmallPace.air((Player) (Object) this);
    }
}
