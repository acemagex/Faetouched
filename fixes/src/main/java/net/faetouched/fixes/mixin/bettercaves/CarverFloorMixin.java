package net.faetouched.fixes.mixin.bettercaves;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code bettercaves_world_floor}: Better Caves digs down to the height its settings name, also where a dimension
 * begins higher up. The carving mask counts from the dimension's floor, so a block below it has a negative index and
 * fails the whole chunk. Such a block is skipped; nothing above the floor changes. The target is named as a string, so
 * Better Caves isn't needed at compile time.
 */
@Mixin(targets = "com.yungnickyoung.minecraft.bettercaves.worldgen.carver.AbstractCarver", remap = false)
public abstract class CarverFloorMixin {

    @Inject(method = "carveBlock(Lcom/yungnickyoung/minecraft/bettercaves/worldgen/BetterCavesWorldCarverConfig;"
            + "Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/core/BlockPos;"
            + "Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;"
            + "Lnet/minecraft/world/level/chunk/CarvingMask;Lnet/minecraft/world/level/levelgen/Aquifer;)V",
            at = @At("HEAD"), cancellable = true)
    private void faetouched_fixes$stopAtTheFloor(CallbackInfo ci, @Local(argsOnly = true) ChunkAccess chunk,
            @Local(argsOnly = true) BlockPos pos) {
        if (pos.getY() < chunk.getMinBuildHeight()) {
            ci.cancel();
        }
    }
}
