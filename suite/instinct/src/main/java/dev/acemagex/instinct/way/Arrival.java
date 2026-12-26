package dev.acemagex.instinct.way;

import java.util.function.Supplier;

/**
 * Where the next one that is called in comes: near whoever calls, out of everybody's sight; else farther off, out of sight
 * too; else up out of the ground, in anybody's sight. A near place is waited for a while, for somebody may look away, and
 * places farther off are looked for meanwhile. It only picks: what a place is, and how one is looked for, others know.
 */
public final class Arrival {
    /** Ticks a near place out of sight is waited for: anew after each one that came by one, and not after one that did not. As many are tried in vain. */
    public static final int WAITS = 20;
    /** Looks for places farther off in one call, and as many for ground to come out of. No more than {@link #WAITS}. */
    public static final int SEEKS = 16;

    /** Ticks for which somebody who stands in the last place left is waited for: to come out of the ground there and be off takes about 30. */
    public static final int STANDS = 40;

    /** What is to be done in this tick. */
    public enum Step { NEAR, FAR, GROUND, SEEK_FAR, SEEK_GROUND, WAIT, NOBODY }

    /** @param at the place, for the three steps by which one comes; else null */
    public record Next<P>(Step step, P at) {
    }

    /** Places of one kind that would do now. */
    public interface Places<P> {
        /** One with nobody in it, or null. */
        P free();

        /** Whether there is one that somebody stands in. */
        boolean taken();
    }

    private final boolean far;
    private final boolean ground;
    private int waited;
    /** Near places given out by which nobody came. */
    private int tried;
    private int stood;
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
     * @param near  a place near by that nobody sees now, or null; this and the others are asked only when it is their turn
     * @param out   those farther off that nobody sees now
     * @param under those near by, seen or not, with ground to come out of
     */
    public <P> Next<P> next(final boolean looks, final Supplier<P> near, final Places<P> out, final Places<P> under) {
        final P at = tried < WAITS ? near.get() : null;
        if (at != null) {
            tried++;
            return new Next<>(Step.NEAR, at);
        }
        if (looks) return new Next<>(Step.WAIT, null);
        if (waited < WAITS) {
            waited++;
            if (!far || sought == SEEKS) return new Next<>(Step.WAIT, null);
            sought++;
            return new Next<>(Step.SEEK_FAR, null);
        }
        final P from = far ? out.free() : null;
        if (from != null) return new Next<>(Step.FAR, from);
        if (far && stands(out)) return new Next<>(Step.WAIT, null);
        final P up = ground ? under.free() : null;
        if (up != null) return new Next<>(Step.GROUND, up);
        if (ground && dug < SEEKS) {
            dug++;
            return new Next<>(Step.SEEK_GROUND, null);
        }
        return new Next<>(ground && stands(under) ? Step.WAIT : Step.NOBODY, null);
    }

    private boolean stands(final Places<?> of) {
        if (stood == STANDS || !of.taken()) return false;
        stood++;
        return true;
    }

    /** One has come by that step; one to whom a place was given and who could not come there has not. */
    public void came(final Step by) {
        stood = 0;
        if (by != Step.NEAR) return;
        waited = 0;
        tried = 0;
    }
}
