package dev.acemagex.helve.client;

import java.util.ArrayList;
import java.util.List;

/** Where the choices of a fan lie on its plane, and which one a point there means. In blocks, as if the ring stood {@link #REACH} from the eye: right and up from its middle. */
final class FanRing {

    /** Blocks from the eye to the ring. */
    static final double REACH = 1.5;
    static final double RADIUS = 0.45;
    /** From the middle; beyond it the player looks well away. */
    static final double AWAY = 1;
    private static final double WIDEST = 0.2;
    private static final double WIDEST_SHEET = 0.32;
    /** Ticks after it opened, and how far the view may turn in them (the cosine of 3 degrees), for a second click in the same place. */
    private static final int SETTLING = 10;
    private static final double STEADY = 0.9986;

    record Spot(double right, double up) {
    }

    private final List<Spot> spots = new ArrayList<>();
    private final double hit;
    private final double sheet;

    /** @param middle which of them lies in the middle, or -1 */
    FanRing(final int count, final int middle) {
        final int round = middle < 0 ? count : count - 1;
        int k = 0;
        for (int i = 0; i < count; i++) {
            if (i == middle) {
                spots.add(new Spot(0, 0));
                continue;
            }
            final double a = 2 * Math.PI * k++ / round;
            spots.add(new Spot(RADIUS * Math.sin(a), RADIUS * Math.cos(a)));
        }
        final double apart = round < 2 ? RADIUS : Math.min(RADIUS, 2 * RADIUS * Math.sin(Math.PI / round));
        hit = Math.min(WIDEST, apart * 0.47);
        double clear = WIDEST_SHEET / 0.95;
        for (int i = 0; i < spots.size(); i++) for (int j = 0; j < i; j++) clear = Math.min(clear, beside(spots.get(i), spots.get(j)));
        sheet = clear * 0.95;
    }

    /** How wide two upright squares may be that stand there and only touch: their sides count, not the straight line between them. */
    static double beside(final Spot a, final Spot b) {
        return Math.max(Math.abs(a.right() - b.right()), Math.abs(a.up() - b.up()));
    }

    /**
     * Whether a player still points where they did as the ring opened. It stays in its place, so one who walks has it slide
     * from under the crosshair: until they turn to choose, or half a second has gone, that is not taken for pointing elsewhere.
     *
     * @param along the view now, along what it was then: the cosine of the angle between them
     */
    static boolean settling(final int age, final double along) {
        return age <= SETTLING && along >= STEADY;
    }

    /** How wide and high the sheet behind each choice is: as large as leaves a gap to the next one. */
    double sheet() {
        return sheet;
    }

    List<Spot> spots() {
        return spots;
    }

    /** Which choice lies there, or -1. The gaps between them mean nothing. */
    int at(final double right, final double up) {
        for (int i = 0; i < spots.size(); i++) if (Math.hypot(right - spots.get(i).right(), up - spots.get(i).up()) <= hit) return i;
        return -1;
    }
}
