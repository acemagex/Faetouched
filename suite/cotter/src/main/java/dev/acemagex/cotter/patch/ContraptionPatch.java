package dev.acemagex.cotter.patch;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.contraptions.Contraption;
import dev.acemagex.cotter.contraption.Riding;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A contraption takes its blocks out of the world, is saved and is read: what is kept for a block goes along. */
@Mixin(Contraption.class)
abstract class ContraptionPatch {

    @WrapOperation(method = "removeBlocksFromWorld", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/contraptions/Contraption;customBlockRemoval(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean cotter$taken(final Contraption self, final LevelAccessor accessor, final BlockPos pos, final BlockState block, final Operation<Boolean> create, final Level world, final BlockPos offset) {
        final boolean byItself = create.call(self, accessor, pos, block);
        Riding.taken(self, world, pos, offset, block, byItself);
        return byItself;
    }

    @ModifyReturnValue(method = "writeNBT", at = @At("RETURN"))
    private CompoundTag cotter$saved(final CompoundTag nbt, final HolderLookup.Provider registries, final boolean spawnPacket) {
        return Riding.saved((Contraption) (Object) this, nbt, spawnPacket);
    }

    @WrapOperation(method = "readNBT", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/contraptions/Contraption;readBlocksCompound(Lnet/minecraft/nbt/Tag;Lnet/minecraft/world/level/Level;Z)V"))
    private void cotter$read(final Contraption self, final Tag blocks, final Level world, final boolean paletted, final Operation<Void> create, final Level same, final CompoundTag nbt, final boolean spawnData) {
        create.call(self, blocks, world, paletted);
        Riding.read(self, nbt, spawnData);
    }
}
