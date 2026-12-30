package net.faetouched.fixes.mixin.minecraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.faetouched.fixes.fix.neoforge.EdgeReaction;
import net.faetouched.fixes.mixin.neoforge.FluidInteractionsAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code neoforge_edge_reactions}: a scheduled block tick on a liquid does the reaction that was put off. The game
 * itself schedules no block ticks on liquids, and a liquid block of another mod keeps its own tick.
 */
@Mixin(ServerLevel.class)
public abstract class EdgeReactionTickMixin {

    @WrapOperation(method = "tickBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;tick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"))
    private void faetouched_fixes$reactNow(BlockState state, ServerLevel level, BlockPos pos, RandomSource random,
            Operation<Void> original) {
        original.call(state, level, pos, random);
        if (state.getBlock() instanceof LiquidBlock) {
            EdgeReaction.onTick(level, pos, FluidInteractionsAccessor.faetouched_fixes$interactions().keySet());
        }
    }
}
