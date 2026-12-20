package net.faetouched.fixes.mixin.minecraft;

import java.util.concurrent.CompletableFuture;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.faetouched.fixes.fix.minecraft.SurfaceBiomes;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatusTasks;
import net.minecraft.world.level.chunk.status.ChunkStep;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Fix {@code surface_stored_biomes}: marks the thread as generating a chunk's surface for the whole
 * of {@code generateSurface}, other mods' injections into it included (Oh The Biomes We've Gone's
 * extensions run inside it), so {@link SurfaceBiomes} can answer their biome lookups.
 */
@Mixin(ChunkStatusTasks.class)
public abstract class ChunkStatusTasksMixin {

    @WrapMethod(method = "generateSurface")
    private static CompletableFuture<ChunkAccess> faetouched_fixes$surfaceScope(WorldGenContext context, ChunkStep step,
            StaticCache2D<GenerationChunkHolder> cache, ChunkAccess chunk, Operation<CompletableFuture<ChunkAccess>> original) {
        final SurfaceBiomes.Scope scope = SurfaceBiomes.enter(context, step, cache, chunk);
        try {
            return original.call(context, step, cache, chunk);
        } finally {
            SurfaceBiomes.exit(scope);
        }
    }
}
