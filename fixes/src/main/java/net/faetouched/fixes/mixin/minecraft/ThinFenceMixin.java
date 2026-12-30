package net.faetouched.fixes.mixin.minecraft;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.faetouched.fixes.fix.small.ThinFences;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code fence_gaps_small_players}: a fence's posts and rails, for whoever is small enough to pass between. */
@Mixin(CrossCollisionBlock.class)
public abstract class ThinFenceMixin {

    @ModifyReturnValue(method = "getCollisionShape", at = @At("RETURN"))
    private VoxelShape faetouched_fixes$gaps(VoxelShape own, BlockState state, BlockGetter level, BlockPos pos, CollisionContext asks) {
        if (!ThinFences.seesGaps(state, asks)) return own;
        return ThinFences.fence(state.getValue(CrossCollisionBlock.NORTH), state.getValue(CrossCollisionBlock.EAST), state.getValue(CrossCollisionBlock.SOUTH),
                state.getValue(CrossCollisionBlock.WEST));
    }
}
