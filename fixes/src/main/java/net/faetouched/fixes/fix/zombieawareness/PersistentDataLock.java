package net.faetouched.fixes.fix.zombieawareness;

import java.util.function.Supplier;

/**
 * Fix {@code zombieawareness_data_lock}. Zombie Awareness 1.21.0-1.13.2 keeps each mob's data in
 * {@code public static HashMap<UUID, CompoundTag> ZombieAwareness.entityData}, a plain map with no lock.
 * {@code getPersistentData(entity)} runs {@code containsKey}, then {@code put(uuid, new CompoundTag())} if
 * absent, then {@code get}; {@code setPersistentData} runs {@code put}. Nothing removes an entry, and
 * nothing stores null, so {@code get} can only return null when another thread changes the map at the
 * same moment (a resize can lose or hide an entry). Its save hook on {@code Mob.addAdditionalSaveData}
 * then puts that null under {@code za_data}, and {@code CompoundTag.put} throws. Mobs spawned for chunk
 * generation are saved on world-generation threads, several at once under C2ME, so creating a world could
 * fail a chunk and hang at "Preparing spawn area" (B-170, 2026-12-13).
 *
 * <p>Every call to those two methods runs under this one lock, so the three map calls happen as one
 * step and no thread sees the map mid-change. The lock is uncontended on the server thread, where
 * Zombie Awareness's AI reads the data each tick.
 */
public final class PersistentDataLock {

    /** The one lock both methods take. */
    public static final Object LOCK = new Object();

    private PersistentDataLock() {
    }

    /** Runs {@code call} under {@link #LOCK} and returns its result. */
    public static <T> T locked(Supplier<T> call) {
        synchronized (LOCK) {
            return call.get();
        }
    }
}
