package net.faetouched.fixes.mixin.worldpreview;

import java.net.Proxy;
import java.nio.file.Path;

import com.caeruleusTait.world.preview.backend.WorkManager;
import com.caeruleusTait.world.preview.backend.worker.SampleUtils;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.faetouched.fixes.fix.worldpreview.RunningWorld;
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

/** Fix {@code world_preview_running_world}: what mods remember of a running world is put back once a stand-in is made. */
@Mixin(value = WorkManager.class, remap = false)
public abstract class RunningWorldMixin {

    @WrapOperation(method = "changeWorldGenState", at = @At(value = "NEW",
            target = "(Lnet/minecraft/world/level/biome/BiomeSource;Lnet/minecraft/world/level/chunk/ChunkGenerator;"
                    + "Lnet/minecraft/core/LayeredRegistryAccess;Lnet/minecraft/world/level/levelgen/WorldOptions;"
                    + "Lnet/minecraft/world/level/dimension/LevelStem;Lnet/minecraft/world/level/LevelHeightAccessor;"
                    + "Lnet/minecraft/world/level/WorldDataConfiguration;Ljava/net/Proxy;Ljava/nio/file/Path;)"
                    + "Lcom/caeruleusTait/world/preview/backend/worker/SampleUtils;"))
    private SampleUtils faetouched_fixes$besideAWorld(BiomeSource source, ChunkGenerator generator,
            LayeredRegistryAccess<RegistryLayer> layers, WorldOptions options, LevelStem stem, LevelHeightAccessor heights,
            WorldDataConfiguration data, Proxy proxy, Path packs, Operation<SampleUtils> make) {
        final Runnable putBack = RunningWorld.aroundAStandIn();
        try {
            return make.call(source, generator, layers, options, stem, heights, data, proxy, packs);
        } finally {
            putBack.run();
        }
    }
}
