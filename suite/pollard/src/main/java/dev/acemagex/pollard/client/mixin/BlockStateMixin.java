package dev.acemagex.pollard.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.acemagex.pollard.client.lean.LeanHook;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A block of a tree is drawn as far beside its place as the tree leans there, and what is beside its wood is drawn too. */
@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BlockStateMixin {

    @ModifyReturnValue(method = "hasOffsetFunction", at = @At("RETURN"))
    private boolean pollard$moves(final boolean own) {
        return own || LeanHook.moves((BlockState) (Object) this);
    }

    @ModifyReturnValue(method = "getOffset", at = @At("RETURN"))
    private Vec3 pollard$offset(final Vec3 own, final BlockGetter level, final BlockPos at) {
        return LeanHook.offset(own, (BlockState) (Object) this, level, at);
    }

    @ModifyReturnValue(method = "getFaceOcclusionShape", at = @At("RETURN"))
    private VoxelShape pollard$covers(final VoxelShape own) {
        return LeanHook.covers(own, (BlockState) (Object) this);
    }
}
