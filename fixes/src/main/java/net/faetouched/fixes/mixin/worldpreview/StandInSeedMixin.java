package net.faetouched.fixes.mixin.worldpreview;

import java.net.Proxy;
import java.nio.file.Path;

import com.caeruleusTait.world.preview.backend.WorkManager;
import com.caeruleusTait.world.preview.backend.worker.SampleUtils;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.faetouched.fixes.fix.lithostitched.StandInSeed;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.server.RegistryLayer;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code world_preview_own_land}: all that is built while a stand-in is made belongs to its seed. */
@Mixin(value = WorkManager.class, remap = false)
public abstract class StandInSeedMixin {

    @WrapOperation(method = "changeWorldGenState", at = @At(value = "NEW",
            target = "(Lnet/minecraft/world/level/biome/BiomeSource;Lnet/minecraft/world/level/chunk/ChunkGenerator;"
                    + "Lnet/minecraft/core/LayeredRegistryAccess;Lnet/minecraft/world/level/levelgen/WorldOptions;"
                    + "Lnet/minecraft/world/level/dimension/LevelStem;Lnet/minecraft/world/level/LevelHeightAccessor;"
                    + "Lnet/minecraft/world/level/WorldDataConfiguration;Ljava/net/Proxy;Ljava/nio/file/Path;)"
                    + "Lcom/caeruleusTait/world/preview/backend/worker/SampleUtils;"))
    private SampleUtils faetouched_fixes$withItsSeed(BiomeSource source, ChunkGenerator generator,
            LayeredRegistryAccess<RegistryLayer> layers, WorldOptions options, LevelStem stem, LevelHeightAccessor heights,
            WorldDataConfiguration data, Proxy proxy, Path packs, Operation<SampleUtils> make) {
        final Long before = StandInSeed.begin(options.seed());
        try {
            return make.call(source, generator, layers, options, stem, heights, data, proxy, packs);
        } finally {
            StandInSeed.end(before);
        }
    }
}
