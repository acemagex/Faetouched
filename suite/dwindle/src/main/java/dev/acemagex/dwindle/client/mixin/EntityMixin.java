package dev.acemagex.dwindle.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.acemagex.dwindle.body.Body;
import dev.acemagex.heddle.api.SmallBodies;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** What a small player points at, how rising and sinking bubbles carry them, how often they step, and where the dust of their sprint begins. */
@Mixin(Entity.class)
abstract class EntityMixin {

    /** Among grass the ray would end at the plant their eyes are in. */
    @WrapOperation(method = "pick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
    private BlockHitResult dwindle$pastPlants(final Level level, final ClipContext ray, final Operation<BlockHitResult> own, @Local(argsOnly = true) final boolean fluids) {
        final Entity self = (Entity) (Object) this;
        if (!(self instanceof Player) || !SmallBodies.tiny(self)) return own.call(level, ray);
        return own.call(level, SmallBodies.look(ray.getFrom(), ray.getTo(), fluids ? ClipContext.Fluid.ANY : ClipContext.Fluid.NONE, self));
    }

    /** The game makes it a tenth of a block above the ground, which is over a tiny player's head. */
    @ModifyExpressionValue(method = "spawnSprintParticle", at = @At(value = "CONSTANT", args = "doubleValue=0.1"))
    private double dwindle$dust(final double own) {
        return (Entity) (Object) this instanceof Player player && player.getScale() < 1 ? own * player.getScale() : own;
    }

    /** The way that counts towards the next step, of which the game takes 0.6. The same number before it is the way by which the view sways. */
    @ModifyExpressionValue(method = "move", at = @At(value = "CONSTANT", args = "floatValue=0.6", ordinal = 1))
    private float dwindle$steps(final float own) {
        return (Entity) (Object) this instanceof Player player && player.getScale() < 1 ? (float) (own * Body.strides(player)) : own;
    }

    /** The same push for everybody would shoot them out of the water. */
    @WrapMethod(method = {"onInsideBubbleColumn", "onAboveBubbleCol"})
    private void dwindle$bubbles(final boolean down, final Operation<Void> own) {
        final Entity self = (Entity) (Object) this;
        final double push = self instanceof Player player ? Body.push(player) : 1;
        final double before = self.getDeltaMovement().y;
        own.call(down);
        if (push == 1) return;
        final Vec3 after = self.getDeltaMovement();
        self.setDeltaMovement(after.x, before + (after.y - before) * push, after.z);
    }
}
