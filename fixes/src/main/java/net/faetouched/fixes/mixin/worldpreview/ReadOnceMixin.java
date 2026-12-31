package net.faetouched.fixes.mixin.worldpreview;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

import com.caeruleusTait.world.preview.backend.worker.SampleUtils;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.faetouched.fixes.fix.worldpreview.OneReading;
import net.minecraft.commands.Commands;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.flag.FeatureFlagSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code world_preview_one_reading}: the stand-in takes what was read with its land, and reads nothing itself. */
@Mixin(value = SampleUtils.class, remap = false)
public abstract class ReadOnceMixin {

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE",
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
