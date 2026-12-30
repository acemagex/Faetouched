package net.faetouched.fixes.mixin.aileron;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.faetouched.fixes.fix.small.SmallPace;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code aileron_small_smoke}: flames and smoke of a boost, and the trail of smoke, begin as near to a small player as they
 * are small. How the method is found: {@link PlayerTickMixin}.
 */
@Mixin(value = Player.class, priority = 1500)
public abstract class SmokeMixin {

    @Unique
    private static final String POST_TICK = "@Faetouched:Merged(com.lodestar.aileron.mixin.PlayerEntityMixin postTick)";

    @Dynamic("Aileron's PlayerEntityMixin.postTick")
    @WrapOperation(method = POST_TICK, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;sendParticles(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/core/particles/ParticleOptions;ZDDDIDDDD)Z"))
    private boolean faetouched_fixes$near(ServerLevel level, ServerPlayer to, ParticleOptions kind, boolean far, double x, double y, double z, int count,
            double dx, double dy, double dz, double speed, Operation<Boolean> own) {
        double size = SmallPace.length((Player) (Object) this);
        return own.call(level, to, kind, far, x, y, z, count, dx * size, dy * size, dz * size, speed);
    }

    /** The trail begins a block behind them. */
    @Dynamic("Aileron's PlayerEntityMixin.postTick")
    @ModifyExpressionValue(method = POST_TICK, at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/world/entity/player/Player;getLookAngle()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 faetouched_fixes$behind(Vec3 own) {
        return own.scale(SmallPace.length((Player) (Object) this));
    }
}
