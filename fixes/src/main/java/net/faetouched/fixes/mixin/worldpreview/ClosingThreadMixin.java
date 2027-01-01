package net.faetouched.fixes.mixin.worldpreview;

import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code world_preview_put_away}: World Preview makes the level it draws from on one thread and closes it on another.
 * C2ME lets only the thread that made a level save its chunks, and stops the closing with an error, which goes on to the
 * page for a new world. The level is handed over to the thread that closes it; the other one has nothing more to do by then.
 * The target is named as a string, so World Preview isn't needed at compile time.
 */
@Mixin(targets = "com.caeruleusTait.world.preview.backend.worker.SampleUtils", remap = false)
public abstract class ClosingThreadMixin {

    /** None when the map is drawn without structures of its own. */
    @Shadow
    @Final
    private ServerLevel serverLevel;

    @Inject(method = "close", at = @At("HEAD"))
    private void faetouched_fixes$handOver(CallbackInfo ci) {
        if (serverLevel != null) ((ChunkThreadAccess) serverLevel.getChunkSource()).faetouched_fixes$setMainThread(Thread.currentThread());
    }
}
