package dev.acemagex.pollard.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.acemagex.pollard.client.lean.SeenBlock;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The chips of a tree's block that is struck or breaks fly from where it is seen. */
@Mixin(ParticleEngine.class)
abstract class ChipsMixin {

    @WrapOperation(method = {"destroy", "crack"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;"))
    private VoxelShape pollard$from(final BlockState state, final BlockGetter level, final BlockPos at, final Operation<VoxelShape> own) {
        return SeenBlock.chips(own.call(state, level, at), level, state, at);
    }
}
