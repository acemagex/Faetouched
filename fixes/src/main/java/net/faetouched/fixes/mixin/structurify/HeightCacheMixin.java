package net.faetouched.fixes.mixin.structurify;

import com.faboslav.structurify.common.world.level.chunk.ChunkGeneratorHeightCache;
import net.faetouched.fixes.fix.structurify.WeakHeightCache;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fix {@code structurify_height_cache}: the two private methods every use of Structurify's height cache goes through
 * read and write {@link WeakHeightCache} instead, which keeps no chunk alive. Structurify's own map stays empty.
 */
@Mixin(value = ChunkGeneratorHeightCache.class, remap = false)
public abstract class HeightCacheMixin {

    @Inject(method = "get", at = @At("HEAD"), cancellable = true)
    private static void faetouched_fixes$getWeakly(ChunkGenerator generator, int x, int z, Heightmap.Types type,
            LevelHeightAccessor accessor, RandomState randomState, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(WeakHeightCache.ofThisThread().get(generator, x, z, type, accessor, randomState));
    }

    @Inject(method = "put", at = @At("HEAD"), cancellable = true)
    private static void faetouched_fixes$putWeakly(ChunkGenerator generator, int x, int z, Heightmap.Types type,
            LevelHeightAccessor accessor, RandomState randomState, int height, CallbackInfo ci) {
        WeakHeightCache.ofThisThread().put(generator, x, z, type, accessor, randomState, height);
        ci.cancel();
    }
}
