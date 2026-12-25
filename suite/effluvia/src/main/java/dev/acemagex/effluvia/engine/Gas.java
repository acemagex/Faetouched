package dev.acemagex.effluvia.engine;

import java.util.Map;

/**
 * How one gas moves.
 *
 * @param key         its name, for messages
 * @param rising      whether it moves up (else down)
 * @param density     decides which of two gases passes the other; compared, never measured
 * @param interval    its pace: a cell's updates are this many times {@link GasEngine#INTERVAL_SCALE} ticks apart
 * @param drift       chance, 0 to 1, that a move straight ahead sends a share diagonally
 * @param ceiling     the height at which a rising gas thins out, or {@link #NO_CEILING} or {@link #WORLD_TOP}
 * @param ceilings    ceilings of single dimensions, by dimension id
 * @param settleAfter ticks a full cell must lie still to settle into its fluid, or 0 if the gas never settles
 */
public record Gas(String key, boolean rising, int density, int interval, double drift, int ceiling,
                  Map<String, Integer> ceilings, int settleAfter) {

    public static final int NO_CEILING = Integer.MAX_VALUE;
    /** The top cell of whatever world the gas is in. */
    public static final int WORLD_TOP = Integer.MIN_VALUE;
    public static final double DRIFT_RISING = 0.33;
    public static final double DRIFT_SINKING = 0.2;

    public Gas {
        if (interval < 1 || !(drift >= 0 && drift <= 1) || settleAfter < 0) {
            throw new IllegalArgumentException("gas " + key + ": interval " + interval + ", drift " + drift + ", settles after " + settleAfter);
        }
        ceilings = Map.copyOf(ceilings);
    }

    /** The step to the cell ahead: 1 up, -1 down. */
    int direction() {
        return rising ? 1 : -1;
    }

    /** Whether this gas trades places with {@code other} when that lies ahead of it. */
    boolean passes(final Gas other) {
        return rising ? density < other.density : density > other.density;
    }

    int ceilingIn(final String dimension, final int worldTop) {
        final int c = ceilings.getOrDefault(dimension, ceiling);
        return c == WORLD_TOP ? worldTop : c;
    }

    public boolean settles() {
        return settleAfter > 0;
    }
}
