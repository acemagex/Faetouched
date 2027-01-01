package net.faetouched.fixes.mixin.worldpreview;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import net.minecraft.commands.Commands;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.flag.FeatureFlagSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code world_preview_cooked_tags}: the server that World Preview draws a map with allows no command that needs a right, so functions fail
 * in it, and Load My F***ing Tags finds tags that name them. It keeps that in one mark for the whole game, and every world
 * opened later is told that "some tags are a bit cooked". The mark is put back as it was before that server read its data.
 * A real world reads its tags itself, and what is wrong there sets the mark as before.
 */
@Mixin(targets = "com.caeruleusTait.world.preview.backend.worker.SampleUtils", remap = false)
public abstract class CookedTagsMixin {

    @WrapOperation(method = "<init>*", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/ReloadableServerResources;loadResources(Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/core/LayeredRegistryAccess;Lnet/minecraft/world/flag/FeatureFlagSet;Lnet/minecraft/commands/Commands$CommandSelection;ILjava/util/concurrent/Executor;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"))
    private static CompletableFuture<ReloadableServerResources> faetouched_fixes$unmarked(ResourceManager files, LayeredRegistryAccess<RegistryLayer> registries,
            FeatureFlagSet features, Commands.CommandSelection commands, int level, Executor background, Executor game,
            Operation<CompletableFuture<ReloadableServerResources>> own) {
        boolean before = CookedTagsAccess.faetouched_fixes$cooked();
        return own.call(files, registries, features, commands, level, background, game)
                .whenComplete((read, failed) -> CookedTagsAccess.faetouched_fixes$setCooked(before));
    }
}
