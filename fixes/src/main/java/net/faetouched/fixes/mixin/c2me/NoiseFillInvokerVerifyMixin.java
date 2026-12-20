package net.faetouched.fixes.mixin.c2me;

import net.faetouched.fixes.fix.c2me.NoiseFillDuck;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Fix {@code c2me_opencl_lithostitched}, verify mode only: reaches the generator's own (processor) terrain fill,
 * so {@code OpenClVerify} can fill a scratch chunk the processor's way.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class NoiseFillInvokerVerifyMixin implements NoiseFillDuck {

    @Shadow
    private ChunkAccess doFill(Blender blender, StructureManager structures, RandomState random, ChunkAccess chunk, int minCellY,
            int cellCount) {
        throw new AssertionError();
    }

    @Override
    public ChunkAccess faetouched_fixes$fillOnProcessor(Blender blender, StructureManager structures, RandomState random,
            ChunkAccess chunk, int minCellY, int cellCount) {
        return doFill(blender, structures, random, chunk, minCellY, cellCount);
    }
}
