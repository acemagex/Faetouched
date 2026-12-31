package dev.acemagex.wicket.doorway;

/**
 * How a ball of glass looks from the middle of its picture, 0, to the end of it, 1: clear within, denser towards its rim, and
 * there it fades into what lies behind it, without an edge.
 */
public final class Bubble {

    private Bubble() {
    }

    /** How much of its rim's colour it has there: 0 is the middle's alone, 1 the rim's. */
    public static double rim(final double k) {
        return Math.pow(Math.clamp(k / (1 - Feel.SOFT / 2), 0, 1), 4);
    }

    /** How much of it is there at all. */
    public static double there(final double k) {
        return Bloom.smooth((1 - k) / Feel.SOFT);
    }
}
