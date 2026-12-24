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
        sheet = Math.min(WIDEST_SHEET, apart * 0.95);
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
