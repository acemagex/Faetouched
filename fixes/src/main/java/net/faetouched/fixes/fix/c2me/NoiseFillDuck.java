package net.faetouched.fixes.fix.c2me;

import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/**
 * Fix {@code c2me_opencl_lithostitched}, verify mode only: {@code NoiseBasedChunkGenerator} gets this interface
 * from {@code mixin/c2me/NoiseFillInvokerVerifyMixin}, which reaches its own processor terrain fill ({@code doFill}).
 */
public interface NoiseFillDuck {

    ChunkAccess faetouched_fixes$fillOnProcessor(Blender blender, StructureManager structures, RandomState random, ChunkAccess chunk,
            int minCellY, int cellCount);
}
