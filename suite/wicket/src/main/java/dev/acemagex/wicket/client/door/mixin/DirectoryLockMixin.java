package dev.acemagex.wicket.client.door.mixin;

import dev.acemagex.wicket.client.door.Locks;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.util.DirectoryLock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The game's list of worlds asks of each whether it is taken, by locking it and letting go again, on threads of its own. Whoever comes
 * here waits for their turn and then calls the same method once more, which goes on to the game's own code.
 */
@Mixin(DirectoryLock.class)
public abstract class DirectoryLockMixin {

    @Inject(method = "isLocked", at = @At("HEAD"), cancellable = true)
    private static void wicket$looks(final Path save, final CallbackInfoReturnable<Boolean> ci) throws IOException {
        if (!Locks.hasTurn()) ci.setReturnValue(Locks.isLocked(save));
    }

    @Inject(method = "create", at = @At("HEAD"), cancellable = true)
    private static void wicket$opens(final Path save, final CallbackInfoReturnable<DirectoryLock> ci) throws IOException {
        if (!Locks.hasTurn()) ci.setReturnValue(Locks.create(save));
    }
}
