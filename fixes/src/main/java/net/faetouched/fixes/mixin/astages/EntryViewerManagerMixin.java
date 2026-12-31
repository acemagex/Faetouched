package net.faetouched.fixes.mixin.astages;

import com.google.common.base.Stopwatch;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code astages_stopwatch}, the half that goes through what EMI and JEI list. EMI's runs on EMI's own thread, JEI's on
 * the game's, and both may meet a player who joins ({@link RestrictionSyncServiceMixin}). An error on the way left the shared
 * stopwatch running for good. With a watch of its own it is thrown away with the call.
 */
@Mixin(targets = "com.alessandro.astages.api.viewer.EntryViewerManager", remap = false)
public abstract class EntryViewerManagerMixin {

    /** All reads of the shared watch in this method: one left over would mix the two. */
    @ModifyExpressionValue(method = "buildCache", require = 7, allow = 7, at = @At(value = "FIELD",
            target = "Lcom/alessandro/astages/AStages;TIMER:Lcom/google/common/base/Stopwatch;"))
    private Stopwatch faetouched_fixes$ownWatch(Stopwatch shared, @Share("watch") LocalRef<Stopwatch> own) {
        if (own.get() == null) {
            own.set(Stopwatch.createUnstarted());
        }
        return own.get();
    }
}
