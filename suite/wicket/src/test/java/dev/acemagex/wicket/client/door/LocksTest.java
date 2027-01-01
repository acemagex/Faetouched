package dev.acemagex.wicket.client.door;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.util.DirectoryLock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocksTest {

    @TempDir
    Path save;

    @Test
    void aSaveIsTakenUntilItIsClosed() throws Exception {
        assertFalse(Locks.isLocked(save));
        try (DirectoryLock l = Locks.create(save)) {
            assertTrue(l.isValid());
            final Path same = save.resolve("../" + save.getFileName());
            assertTrue(Locks.isLocked(same));
            assertThrows(DirectoryLock.LockException.class, () -> Locks.create(same), "refused as from another game");
            assertFalse(Locks.isLocked(save.resolve("another")));
        }
        assertFalse(Locks.isLocked(save));
        Locks.create(save).close();
        assertFalse(Locks.hasTurn());
    }

    @Test
    void whoLooksAndWhoOpensAreNotInEachOthersWay() throws Exception {
        Locks.create(save).close();
        final AtomicBoolean over = new AtomicBoolean();
        final CompletableFuture<Void> looks = CompletableFuture.runAsync(() -> {
            try {
                while (!over.get()) Locks.isLocked(save);
            } catch (final Exception e) {
                throw new IllegalStateException(e);
            }
        });
        try {
            for (int i = 0; i < 50; i++) Locks.create(save).close();
        } finally {
            over.set(true);
        }
        looks.join();
    }
}
