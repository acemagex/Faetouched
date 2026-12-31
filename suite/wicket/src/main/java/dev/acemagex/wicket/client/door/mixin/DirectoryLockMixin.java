package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Beside;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.util.DirectoryLock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The game's list of worlds asks of each whether it is taken, by locking it and letting go again. For the world beside the
 * castle that fails, since this same game holds it, and the list leaves it out; on Linux and macOS it would even take the lock
 * from it, and another program could open the save. So for that one the answer is given without touching the file.
 */
@Mixin(DirectoryLock.class)
public abstract class DirectoryLockMixin {

    @Inject(method = "isLocked", at = @At("HEAD"), cancellable = true)
    private static void wicket$taken(final Path save, final CallbackInfoReturnable<Boolean> ci) {
        if (Beside.holds(save)) ci.setReturnValue(true);
    }

    /** "Delete" locks the save without asking first. On Linux and macOS a second lock from the same game would end the game. */
    @Inject(method = "create", at = @At("HEAD"), cancellable = true)
    private static void wicket$refused(final Path save, final CallbackInfoReturnable<DirectoryLock> ci) throws IOException {
        if (Beside.holds(save)) throw DirectoryLock.LockException.alreadyLocked(save.resolve(DirectoryLock.LOCK_FILE));
    }
}
