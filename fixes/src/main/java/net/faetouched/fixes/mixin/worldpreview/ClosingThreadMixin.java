package net.faetouched.fixes.mixin.worldpreview;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.IOException;

/**
 * Fix {@code world_preview_put_away}: World Preview makes the level it draws from on one thread and closes it on another.
 * C2ME lets only the thread that made a level save its chunks, and stops the closing with an error, which goes on to the
 * page for a new world. The level is handed over to the thread that closes it; the other one has nothing more to do by then.
 *
 * <p>It makes two levels for each map, the first only so that other mods notice a level being made, and closes only the second.
 * The first is closed here, before it: what mods noted when it was made they let go of when it is closed.
 *
 * <p>The target is named as a string, so World Preview isn't needed at compile time.
 */
@Mixin(targets = "com.caeruleusTait.world.preview.backend.worker.SampleUtils", remap = false)
public abstract class ClosingThreadMixin {

    /** None when the map is drawn without structures of its own. */
    @Shadow
    @Final
    private ServerLevel serverLevel;

    /** The level that World Preview makes first and forgets. */
    @Unique
    private ServerLevel faetouched_fixes$first;

    @ModifyExpressionValue(method = "<init>*", at = @At(value = "NEW", target = "net/minecraft/server/level/ServerLevel", ordinal = 0))
    private ServerLevel faetouched_fixes$remember(ServerLevel first) {
        return faetouched_fixes$first = first;
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void faetouched_fixes$handOver(CallbackInfo ci) throws IOException {
        if (serverLevel != null) faetouched_fixes$toThisThread(serverLevel);
        final ServerLevel first = faetouched_fixes$first;
        if (first == null) return;
        faetouched_fixes$first = null;
        faetouched_fixes$toThisThread(first);
        first.close();
    }

    @Unique
    private static void faetouched_fixes$toThisThread(ServerLevel level) {
        ((ChunkThreadAccess) level.getChunkSource()).faetouched_fixes$setMainThread(Thread.currentThread());
    }
}
