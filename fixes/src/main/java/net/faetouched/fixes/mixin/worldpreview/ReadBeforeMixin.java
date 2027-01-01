package net.faetouched.fixes.mixin.worldpreview;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

import com.caeruleusTait.world.preview.client.gui.screens.PreviewTab;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.faetouched.fixes.fix.worldpreview.OneReading;
import net.minecraft.server.WorldLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code world_preview_one_reading}: keeps what is read in the background for a map, and the files it is read from. */
@Mixin(value = PreviewTab.class, remap = false)
public abstract class ReadBeforeMixin {

    @WrapOperation(method = "previewWorldCreationContext", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/WorldLoader;load(Lnet/minecraft/server/WorldLoader$InitConfig;"
                    + "Lnet/minecraft/server/WorldLoader$WorldDataSupplier;Lnet/minecraft/server/WorldLoader$ResultFactory;"
                    + "Ljava/util/concurrent/Executor;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<?> faetouched_fixes$keepIt(WorldLoader.InitConfig files, WorldLoader.WorldDataSupplier<?> land,
            WorldLoader.ResultFactory<?, ?> result, Executor background, Executor game, Operation<CompletableFuture<?>> load) {
        return load.call(files, land, OneReading.keeping(result), background, game);
    }
}
