package net.faetouched.fixes.mixin.c2me;

import java.util.concurrent.CompletableFuture;

import net.faetouched.fixes.fix.c2me.OpenClVerify;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fix {@code c2me_opencl_lithostitched}, verify mode only: before the surface step, the chunk's terrain (made on
 * the card) is compared block for block with the processor's ({@link OpenClVerify}).
 */
@Mixin(ChunkStatusTasks.class)
public abstract class ChunkStatusTasksOpenClVerifyMixin {

    @Inject(method = "generateSurface", at = @At("HEAD"))
    private static void faetouched_fixes$compareTerrain(WorldGenContext context, ChunkStep step,
            StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk, CallbackInfoReturnable<CompletableFuture<ChunkAccess>> cir) {
        OpenClVerify.compareBeforeSurface(context, step, cache, chunk);
    }
}
