package net.faetouched.fixes.mixin.worldpreview;

import java.util.concurrent.atomic.AtomicInteger;

import com.caeruleusTait.world.preview.client.gui.screens.PreviewContainer;
import net.faetouched.fixes.fix.worldpreview.OneReading;
import net.faetouched.fixes.fix.worldpreview.Preparation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code world_preview_running_world}: a map that was put away while its data was still being read makes no stand-in
 * any more. It came up beside the world whose making had just begun, and stayed for as long as that was played.
 */
@Mixin(value = PreviewContainer.class, remap = false)
public abstract class PutAwayMixin {

    /** Whatever is being read for a number older than this is dropped once it is read. */
    @Shadow @Final private AtomicInteger reloadRevision;

    @Inject(method = {"stop", "close"}, at = @At("HEAD"))
    private void faetouched_fixes$askForNoMore(CallbackInfo ci) {
        reloadRevision.incrementAndGet();
        // A stand-in that is being made may not have taken yet what was read for it, and would read everything once more. The
        // putting away waits for it in any case.
        Preparation.waitForTheLast();
        // With no reading kept there is nothing to forget.
        OneReading.putAway();
    }
}
