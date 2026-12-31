package net.faetouched.fixes.mixin.astages;

import com.google.common.base.Stopwatch;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code astages_stopwatch}, the half that greets a player on the server. AStages times it with one stopwatch for the
 * whole game, which only feeds a line of the log. If that is still running, {@code start()} throws and the player is put out
 * of the world. Each call gets a watch of its own. The other half is {@link EntryViewerManagerMixin}.
 */
@Mixin(targets = "com.alessandro.astages.engine.server.RestrictionSyncService", remap = false)
public abstract class RestrictionSyncServiceMixin {

    /** All reads of the shared watch in this method: one left over would mix the two. */
    @ModifyExpressionValue(method = "clientSynchronization", require = 3, allow = 3, at = @At(value = "FIELD",
            target = "Lcom/alessandro/astages/AStages;TIMER:Lcom/google/common/base/Stopwatch;"))
    private static Stopwatch faetouched_fixes$ownWatch(Stopwatch shared, @Share("watch") LocalRef<Stopwatch> own) {
        if (own.get() == null) {
            own.set(Stopwatch.createUnstarted());
        }
        return own.get();
    }
}
