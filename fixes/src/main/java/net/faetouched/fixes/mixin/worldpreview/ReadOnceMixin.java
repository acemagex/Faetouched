package net.faetouched.fixes.mixin.worldpreview;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

import com.caeruleusTait.world.preview.backend.worker.SampleUtils;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.datafixers.util.Pair;
import net.faetouched.fixes.fix.worldpreview.OneReading;
import net.minecraft.commands.Commands;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.WorldLoader;
import net.minecraft.server.packs.resources.CloseableResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.WorldDataConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code world_preview_one_reading}: the stand-in takes what was read with its land, and reads nothing itself. */
@Mixin(value = SampleUtils.class, remap = false)
public abstract class ReadOnceMixin {

    /** The one that makes a server; the other is given one. A bare {@code <init>} would mean whichever stands first. */
    @Unique
    private static final String MAKES_A_SERVER = "<init>(Lnet/minecraft/world/level/biome/BiomeSource;Lnet/minecraft/world/level/chunk/ChunkGenerator;"
            + "Lnet/minecraft/core/LayeredRegistryAccess;Lnet/minecraft/world/level/levelgen/WorldOptions;"
            + "Lnet/minecraft/world/level/dimension/LevelStem;Lnet/minecraft/world/level/LevelHeightAccessor;"
            + "Lnet/minecraft/world/level/WorldDataConfiguration;Ljava/net/Proxy;Ljava/nio/file/Path;)V";

    @WrapOperation(method = MAKES_A_SERVER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/WorldLoader$PackConfig;createResourceManager()Lcom/mojang/datafixers/util/Pair;"))
    private Pair<WorldDataConfiguration, CloseableResourceManager> faetouched_fixes$takeTheOpenFiles(WorldLoader.PackConfig packs,
            Operation<Pair<WorldDataConfiguration, CloseableResourceManager>> open,
            @Local(argsOnly = true) LayeredRegistryAccess<RegistryLayer> layers) {
        final CloseableResourceManager already = OneReading.filesOf(layers);
        return already != null ? Pair.of(packs.initialDataConfig(), already) : open.call(packs);
    }

    @WrapOperation(method = MAKES_A_SERVER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/ReloadableServerResources;loadResources(Lnet/minecraft/server/packs/resources/ResourceManager;"
                    + "Lnet/minecraft/core/LayeredRegistryAccess;Lnet/minecraft/world/flag/FeatureFlagSet;"
                    + "Lnet/minecraft/commands/Commands$CommandSelection;ILjava/util/concurrent/Executor;Ljava/util/concurrent/Executor;)"
                    + "Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<ReloadableServerResources> faetouched_fixes$takeWhatWasRead(ResourceManager files,
            LayeredRegistryAccess<RegistryLayer> layers, FeatureFlagSet features, Commands.CommandSelection commands, int level,
            Executor background, Executor game, Operation<CompletableFuture<ReloadableServerResources>> read) {
        final ReloadableServerResources already = OneReading.with(layers);
        return already != null ? CompletableFuture.completedFuture(already)
                : read.call(files, layers, features, commands, level, background, game);
    }
}
