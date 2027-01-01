package net.faetouched.fixes.fix.lithostitched;

import javax.annotation.Nullable;

/**
 * Fix {@code world_preview_own_land}: the seed of a world that is only looked at. Lithostitched keeps one seed for the
 * whole game ({@code LithostitchedInternalHooks.WORLD_SEED}), and its cell functions read it with every sample. While a
 * stand-in is made on this thread that seed stays as it is, and each cell function built then keeps the stand-in's.
 */
public final class StandInSeed {

    private static final ThreadLocal<Long> MAKING = new ThreadLocal<>();

    private StandInSeed() {
    }

    /** From here on this thread makes a stand-in of the seed. Hand what comes back to {@link #end}. */
    @Nullable
    public static Long begin(long seed) {
        final Long before = MAKING.get();
        MAKING.set(seed);
        return before;
    }

    public static void end(@Nullable Long before) {
        if (before == null) {
            MAKING.remove();
        } else {
            MAKING.set(before);
        }
    }

    /** The seed of the stand-in this thread is making, or none. */
    @Nullable
    public static Long current() {
        return MAKING.get();
    }

    /** The seed a density function samples with: its own, or else the world's. */
    public static long of(Object function, long worldSeed) {
        return function instanceof Own own ? own.faetouched_fixes$seedOr(worldSeed) : worldSeed;
    }

    /** Every cell function, once the fix is armed. */
    public interface Own {
        long faetouched_fixes$seedOr(long worldSeed);

        void faetouched_fixes$keep(long seed);
    }
}
