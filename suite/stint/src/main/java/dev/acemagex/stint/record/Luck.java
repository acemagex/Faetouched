package dev.acemagex.stint.record;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;

/**
 * A stint's luck (0.25.0): every random draw of its steps, their lengths and what they pay is worked out from one number kept in its record, so a
 * stint played again with that number draws the same. Never sent to a client. Internal.
 */
public final class Luck {

    private Luck() {
    }

    public static long fresh() {
        return RandomSource.create().nextLong();
    }

    /** The next draw of a step's own. */
    public static RandomSource of(final Rec r, final Rec.Step s) {
        return source(r.luck, s.id, s.draws++);
    }

    /** The next draw outside the steps' calls: a length, a clock, the pay. */
    public static RandomSource of(final Rec r) {
        return source(r.luck, "", r.draws++);
    }

    static RandomSource source(final long luck, final String step, final int draw) {
        // two streams a step or a draw apart share nothing: the source mixes what it is given
        return new XoroshiroRandomSource(luck ^ step.hashCode() * 0x9E3779B97F4A7C15L, draw * 0xC2B2AE3D27D4EB4FL + 1);
    }
}
