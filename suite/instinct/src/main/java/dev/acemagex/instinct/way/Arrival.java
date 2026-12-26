package dev.acemagex.instinct.way;

import java.util.function.Supplier;

/**
 * Where the next one that is called in comes: near whoever calls, out of everybody's sight; else farther off, out of sight
 * too; else up out of the ground, in anybody's sight. A near place is waited for a while, for somebody may look away, and
 * places farther off are looked for meanwhile. It only picks: what a place is, and how one is looked for, others know.
 */
public final class Arrival {
    /** Ticks a near place out of sight is waited for: anew after each one that found one, and not after one that did not. */
    public static final int WAITS = 20;
    /** Looks for places farther off in one call, and as many for ground to come out of. No more than {@link #WAITS}. */
    public static final int SEEKS = 16;

    /** What is to be done in this tick. */
    public enum Step { NEAR, FAR, GROUND, SEEK_FAR, SEEK_GROUND, WAIT, NOBODY }

    /** @param at the place, for the three steps by which one comes; else null */
    public record Next<P>(Step step, P at) {
    }

    private final boolean far;
    private final boolean ground;
    private int waited;
    private int sought;
    private int dug;

    /**
     * @param far    whether they may come from farther off
     * @param ground and out of the ground
     */
    public Arrival(final boolean far, final boolean ground) {
        this.far = far;
        this.ground = ground;
    }

    /**
     * Once in each tick in which one is due.
     *
     * @param looks whether places near by are still being looked for: the next may be out of sight
     * @param near  a place near by that nobody sees now, or null; so with the others, each asked only when it is its turn
     * @param out   one farther off that nobody sees now
     * @param under one near by, seen or not, with ground to come out of
     */
    public <P> Next<P> next(final boolean looks, final Supplier<P> near, final Supplier<P> out, final Supplier<P> under) {
        final P at = near.get();
        if (at != null) {
            waited = 0;
            return new Next<>(Step.NEAR, at);
        }
        if (looks) return new Next<>(Step.WAIT, null);
        if (waited < WAITS) {
            waited++;
            if (!far || sought == SEEKS) return new Next<>(Step.WAIT, null);
            sought++;
            return new Next<>(Step.SEEK_FAR, null);
        }
        final P from = far ? out.get() : null;
        if (from != null) return new Next<>(Step.FAR, from);
        final P up = ground ? under.get() : null;
        if (up != null) return new Next<>(Step.GROUND, up);
        if (!ground || dug == SEEKS) return new Next<>(Step.NOBODY, null);
        dug++;
        return new Next<>(Step.SEEK_GROUND, null);
    }
}
