package dev.acemagex.wicket.client.door;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import net.minecraft.util.DirectoryLock;

/**
 * The saves that this game has open, and one turn for all that touches a lock file. Java refuses a lock that the same program holds
 * or looks at with an exception of its own, which the game takes for a broken save: its list of worlds leaves that one out. And on
 * Windows nobody can write to a file that is looked at, as the game does before it locks a save, so it couldn't open it. Without the
 * castle nobody looks at a save while the list is read. Any thread may ask.
 */
public final class Locks {

    private static final ReentrantLock TURN = new ReentrantLock();
    private static final Map<Path, DirectoryLock> OPEN = new ConcurrentHashMap<>();

    private Locks() {
    }

    /** Whether this thread has the turn: then the game's own method does its work. */
    public static boolean hasTurn() {
        return TURN.isHeldByCurrentThread();
    }

    /** The game's own question, in its turn. A save that this game has open is taken: asked by its file, Linux and macOS would even let go of it. */
    public static boolean isLocked(final Path save) throws IOException {
        TURN.lock();
        try {
            return holds(save) || DirectoryLock.isLocked(save);
        } finally {
            TURN.unlock();
        }
    }

    /** The game's own way to lock a save, in its turn. One that it has open is refused as if another game had it: a second lock would end the game. */
    public static DirectoryLock create(final Path save) throws IOException {
        TURN.lock();
        try {
            if (holds(save)) throw DirectoryLock.LockException.alreadyLocked(save.resolve(DirectoryLock.LOCK_FILE));
            final DirectoryLock l = DirectoryLock.create(save);
            OPEN.put(key(save), l);
            return l;
        } finally {
            TURN.unlock();
        }
    }

    private static boolean holds(final Path save) {
        final DirectoryLock l = OPEN.get(key(save));
        return l != null && l.isValid();
    }

    private static Path key(final Path save) {
        return save.toAbsolutePath().normalize();
    }
}
