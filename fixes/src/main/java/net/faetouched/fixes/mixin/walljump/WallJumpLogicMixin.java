package net.faetouched.fixes.mixin.walljump;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.faetouched.fixes.fix.small.SmallPace;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fix {@code walljump_small_players}: how far it feels for a wall, how it slides and how it leaps, all to a small player's measure. */
@Mixin(targets = "com.jahirtrap.walljump.logic.WallJumpLogic", remap = false)
public abstract class WallJumpLogicMixin {

    @Shadow
    public static int ticksWallClinged;

    @Unique
    private static float faetouched_fixes$size;

    /** It holds a clinging player in one place, tick by tick: who grows or shrinks there and is moved out of the wall would be pulled back in. */
    @Inject(method = "doWallJump", at = @At("HEAD"))
    private static void faetouched_fixes$letsGo(CallbackInfo ci, @Local(argsOnly = true) LocalPlayer player) {
        final float size = player.getScale();
        if (size != faetouched_fixes$size) ticksWallClinged = 0;
        faetouched_fixes$size = size;
    }

    @ModifyExpressionValue(method = "updateWalls", at = {
            @At(value = "CONSTANT", args = "doubleValue=0.1"),
            @At(value = "CONSTANT", args = "doubleValue=0.06")})
    private static double faetouched_fixes$feels(double own, @Local(argsOnly = true) LocalPlayer player) {
        return own * SmallPace.length(player);
    }

    /** The ground must be this far below, and they this far below the last jump. */
    @ModifyExpressionValue(method = "canWallCling", at = {
            @At(value = "CONSTANT", args = "doubleValue=-0.8", ordinal = 0),
            @At(value = "CONSTANT", args = "doubleValue=1.0")})
    private static double faetouched_fixes$above(double own, @Local(argsOnly = true) LocalPlayer player) {
        return own * SmallPace.length(player);
    }

    @ModifyExpressionValue(method = "canWallCling", at = @At(value = "CONSTANT", args = "doubleValue=0.1"))
    private static double faetouched_fixes$rises(double own, @Local(argsOnly = true) LocalPlayer player) {
        return own * SmallPace.jump(player);
    }

    @ModifyExpressionValue(method = "canWallCling", at = @At(value = "CONSTANT", args = "doubleValue=-0.8", ordinal = 1))
    private static double faetouched_fixes$falls(double own, @Local(argsOnly = true) LocalPlayer player) {
        return own * SmallPace.air(player);
    }

    @ModifyExpressionValue(method = "doWallJump", at = {
            @At(value = "CONSTANT", args = "doubleValue=-0.6"),
            @At(value = "CONSTANT", args = "doubleValue=0.2"),
            @At(value = "CONSTANT", args = "doubleValue=-0.1")})
    private static double faetouched_fixes$slides(double own, @Local(argsOnly = true) LocalPlayer player) {
        return own * SmallPace.air(player);
    }

    @WrapOperation(method = "wallJump", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;setDeltaMovement(DDD)V"))
    private static void faetouched_fixes$leaps(LocalPlayer player, double x, double y, double z, Operation<Void> own) {
        final double share = SmallPace.jump(player);
        if (share == 1) {
            own.call(player, x, y, z);
            return;
        }
        final Vec3 before = player.getDeltaMovement();
        own.call(player, before.x + (x - before.x) * share, y * share, before.z + (z - before.z) * share);
    }
}
