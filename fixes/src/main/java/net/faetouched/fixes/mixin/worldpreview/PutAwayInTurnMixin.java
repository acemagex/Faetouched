package net.faetouched.fixes.mixin.worldpreview;

import com.caeruleusTait.world.preview.backend.WorkManager;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.faetouched.fixes.fix.worldpreview.Preparation;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Fix {@code world_preview_no_standstill}: whoever leaves the page, its tab or the map puts away what the worker has. That never
 * happened in the middle of a making, since the game's own thread waited for it, and still doesn't.
 */
@Mixin(value = WorkManager.class, remap = false)
public abstract class PutAwayInTurnMixin {

    @WrapMethod(method = "cancel")
    private void faetouched_fixes$onceItIsMade(Operation<Void> cancel) {
        Preparation.putAwayTheLast();
        cancel.call();
    }
}
