package net.faetouched.fixes.mixin.worldpreview;

import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.caeruleusTait.world.preview.backend.WorkManager;
import com.caeruleusTait.world.preview.backend.color.PreviewData;
import com.caeruleusTait.world.preview.backend.color.PreviewMappingData;
import com.caeruleusTait.world.preview.client.gui.screens.PreviewContainer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.faetouched.fixes.fix.worldpreview.Preparation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code world_preview_no_standstill}: {@code updateSettings_real} begins the making of a map's stand-in and ends there. Once
 * that is made it runs again, from its beginning to its end. What it does before the making takes a few milliseconds and may
 * be done twice, but for the two things below that the maker was given or that would undo its work.
 */
@Mixin(value = PreviewContainer.class, remap = false)
public abstract class NoStandstillMixin {

    /** While this is on, the map's place says that the preview is being prepared. */
    @Shadow
    private boolean isUpdating;

    /** The map that {@code updateSettings_real} is at work for. Of the game's own thread. */
    @Unique
    private Preparation faetouched_fixes$map;

    @WrapOperation(method = "updateSettings", at = @At(value = "INVOKE",
            target = "Ljava/util/concurrent/CompletableFuture;supplyAsync(Ljava/util/function/Supplier;Ljava/util/concurrent/Executor;)"
                    + "Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<Object> faetouched_fixes$readOneAfterTheOther(Supplier<Object> read, Executor background,
            Operation<CompletableFuture<Object>> begin) {
        final Supplier<Object> inTurn = () -> {
            Preparation.waitForTheLast();
            return read.get();
        };
        return begin.call(inTurn, background);
    }

    @WrapOperation(method = "updateSettings", at = @At(value = "INVOKE",
            target = "Ljava/util/concurrent/CompletableFuture;thenAcceptAsync(Ljava/util/function/Consumer;Ljava/util/concurrent/Executor;)"
                    + "Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<Void> faetouched_fixes$drawOnceItIsMade(CompletableFuture<Object> read, Consumer<Object> settings,
            Executor game, Operation<CompletableFuture<Void>> then) {
        final Preparation map = new Preparation();
        final Consumer<Object> run = data -> {
            faetouched_fixes$map = map;
            try {
                settings.accept(data);
            } finally {
                faetouched_fixes$map = null;
            }
            if (map.isAwaited()) {
                isUpdating = true;
            }
        };
        return then.call(read, run, game).thenCompose(nothing -> map.thenDraw(() -> run.accept(read.join()), game));
    }

    /** The maker was given these colours, and numbers the biomes as they do. */
    @WrapOperation(method = "updateSettings_real", at = @At(value = "INVOKE",
            target = "Lcom/caeruleusTait/world/preview/backend/color/PreviewMappingData;generateMapData(Ljava/util/Set;Ljava/util/Set;"
                    + "Ljava/util/Set;Ljava/util/Set;)Lcom/caeruleusTait/world/preview/backend/color/PreviewData;"))
    private PreviewData faetouched_fixes$sameColours(PreviewMappingData colours, Set<?> biomes, Set<?> caves, Set<?> structures,
            Set<?> shown, Operation<PreviewData> generate) {
        final Supplier<PreviewData> own = () -> generate.call(colours, biomes, caves, structures, shown);
        return faetouched_fixes$map == null ? own.get() : faetouched_fixes$map.once(own);
    }

    /** The first time the map before is put away here, the second time it would be this one. */
    @WrapOperation(method = "updateSettings_real", at = @At(value = "INVOKE",
            target = "Lcom/caeruleusTait/world/preview/backend/WorkManager;cancel()V"))
    private void faetouched_fixes$keepWhatWasMade(WorkManager worker, Operation<Void> cancel) {
        if (faetouched_fixes$map == null || !faetouched_fixes$map.isDrawn()) {
            cancel.call(worker);
        }
    }

    @WrapOperation(method = "updateSettings_real", at = @At(value = "INVOKE",
            target = "Ljava/util/concurrent/CompletableFuture;runAsync(Ljava/lang/Runnable;Ljava/util/concurrent/Executor;)"
                    + "Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<Void> faetouched_fixes$makeItOnce(Runnable making, Executor maker, Operation<CompletableFuture<Void>> begin) {
        return faetouched_fixes$map == null ? begin.call(making, maker)
                : faetouched_fixes$map.make(making, noted -> begin.call(noted, maker));
    }

    @Inject(method = "updateSettings_real", cancellable = true, at = @At(value = "INVOKE",
            target = "Ljava/util/concurrent/CompletableFuture;get()Ljava/lang/Object;"))
    private void faetouched_fixes$dontWait(CallbackInfo ci) {
        if (faetouched_fixes$map != null && faetouched_fixes$map.isAwaited()) {
            ci.cancel();
        }
    }
}
