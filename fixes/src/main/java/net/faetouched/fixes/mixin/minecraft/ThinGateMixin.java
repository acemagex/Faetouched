package net.faetouched.fixes.mixin.minecraft;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.faetouched.fixes.fix.small.ThinFences;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code fence_gaps_small_players}: a closed gate's posts and rails. An open one stops nobody, as ever. */
@Mixin(FenceGateBlock.class)
public abstract class ThinGateMixin {

    @ModifyReturnValue(method = "getCollisionShape", at = @At("RETURN"))
    private VoxelShape faetouched_fixes$gaps(VoxelShape own, BlockState state, BlockGetter level, BlockPos pos, CollisionContext asks) {
        if (own.isEmpty() || !ThinFences.seesGaps(state, asks)) return own;
        return ThinFences.gate(state.getValue(FenceGateBlock.FACING).getAxis() == Direction.Axis.Z, state.getValue(FenceGateBlock.IN_WALL));
    }
}
