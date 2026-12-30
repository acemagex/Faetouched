package dev.acemagex.dwindle.rules;

import java.util.Arrays;

/**
 * Light in a cube of cells, as the game spreads it through blocks: 15 where it begins, one less for each cell on the way. Daylight
 * falls straight down from the top without growing weaker, and comes in from every side. Knows nothing of the game.
 */
public final class Flood {

    public static final int MOST = 15;

    /** What a cell does to light: lets it through, takes it in and passes none on (a stair, a slab), or keeps it out. */
    public static final byte OPEN = 0;
    public static final byte ENDS = 1;
    public static final byte SOLID = 2;

    private Flood() {
    }

    /** A cell's place in an array: along x, then z, then up. */
    public static int index(final int side, final int x, final int y, final int z) {
        return (y * side + z) * side + x;
    }

    /** Daylight in each cell. Beyond the cube everything is open sky. */
    public static byte[] day(final int side, final byte[] cells) {
        final byte[] light = new byte[cells.length];
        final Queue next = new Queue(cells.length);
        for (int z = 0; z < side; z++) {
            for (int x = 0; x < side; x++) {
                for (int y = side - 1; y >= 0; y--) {
                    final int i = index(side, x, y, z);
                    if (cells[i] == SOLID) break;
                    light[i] = MOST;
                    next.add(i);
                    if (cells[i] == ENDS) break;
                }
            }
        }
        for (int a = 0; a < side; a++) {
            for (int y = 0; y < side; y++) {
                for (final int i : new int[] {index(side, a, y, 0), index(side, a, y, side - 1), index(side, 0, y, a), index(side, side - 1, y, a)}) {
                    if (cells[i] == SOLID || light[i] >= MOST - 1) continue;
                    light[i] = MOST - 1;
                    next.add(i);
                }
            }
        }
        spread(side, cells, light, next);
        return light;
    }

    /**
     * The light of lamps in each cell.
     *
     * @param lamps how strongly each cell shines by itself
     */
    public static byte[] lamps(final int side, final byte[] cells, final byte[] lamps) {
        final byte[] light = lamps.clone();
        final Queue next = new Queue(cells.length);
        for (int i = 0; i < light.length; i++) if (light[i] > 0) next.add(i);
        spread(side, cells, light, next, lamps);
        return light;
    }

    private static void spread(final int side, final byte[] cells, final byte[] light, final Queue next) {
        spread(side, cells, light, next, null);
    }

    private static void spread(final int side, final byte[] cells, final byte[] light, final Queue next, final byte[] lamps) {
        while (!next.isEmpty()) {
            final int i = next.take();
            final int weaker = light[i] - 1;
            // a lamp shines out of its own block, however solid
            if (weaker <= 0 || cells[i] != OPEN && (lamps == null || lamps[i] == 0)) continue;
            final int x = i % side;
            final int z = i / side % side;
            final int y = i / side / side;
            if (x > 0) reach(i - 1, weaker, cells, light, next);
            if (x < side - 1) reach(i + 1, weaker, cells, light, next);
            if (z > 0) reach(i - side, weaker, cells, light, next);
            if (z < side - 1) reach(i + side, weaker, cells, light, next);
            if (y > 0) reach(i - side * side, weaker, cells, light, next);
            if (y < side - 1) reach(i + side * side, weaker, cells, light, next);
        }
    }

    private static void reach(final int i, final int with, final byte[] cells, final byte[] light, final Queue next) {
        if (cells[i] == SOLID || light[i] >= with) return;
        light[i] = (byte) with;
        next.add(i);
    }

    /** Cells still to spread from, first in first out: so each is nearly always reached by its strongest light at once. */
    private static final class Queue {
        private int[] of;
        private int from;
        private int to;

        Queue(final int cells) {
            of = new int[Math.max(16, cells / 4)];
        }

        boolean isEmpty() {
            return from == to;
        }

        int take() {
            return of[from++];
        }

        void add(final int i) {
            if (to == of.length) {
                if (from > of.length / 2) {
                    System.arraycopy(of, from, of, 0, to - from);
                    to -= from;
                    from = 0;
                } else {
                    of = Arrays.copyOf(of, of.length * 2);
                }
            }
            of[to++] = i;
        }
    }
}
