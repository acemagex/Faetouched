package dev.acemagex.instinct.way;

import java.util.Arrays;

/**
 * Where a body can stand about a place, by the map that one of its searches was given: for somebody who looks on. It asks that map
 * and the body's own numbers and changes neither. A cube that the map does not hold stays unknown, and so does whatever reaches into
 * it; what lies beneath is told all the same, since a search asks for no more of the sky than its body needs.
 *
 * @param stands the places where its box can stand, as {@link Trace#pack} has them, the nearest first
 * @param out    those where only the land it keeps to forbids it to stay: beyond that, and in its outermost blocks, which a way may cross but not end in
 * @param middle whether a place is the middle of a block, and not a corner
 */
public record Standing(int[] stands, int[] out, boolean middle) {
    /**
     * @param area the land it keeps to, or null
     * @param x    the block it is counted from, and y in sixteenths
     * @param wide blocks to each side, and up and down
     * @param most places at the most: the farthest are left out
     */
    public static Standing about(final Floors map, final Body body, final Area area, final int x, final int y, final int z, final int wide, final int high, final int most) {
        final Going going = new Going(body, null, null, area);
        final Sweep sweep = new Sweep(map, going);
        final double off = body.cells() % 2 == 0 ? 0 : 0.5;
        final int[][] found = {new int[most], new int[most]};
        final int[] n = new int[2];
        for (int ring = 0; ring <= wide; ring++) {
            for (int dz = -ring; dz <= ring; dz++) {
                for (int dx = -ring; dx <= ring; dx += Math.abs(dz) == ring || ring == 0 ? 1 : 2 * ring) {
                    final int least = y - high * Floors.BLOCK;
                    int limit = y + high * Floors.BLOCK;
                    int low = least; // how far down it is asked: not as far as a cube that is missing there
                    int then = limit; // and from where on beneath that one
                    while (limit >= least) {
                        if (limit < low) {
                            limit = then;
                            low = least;
                            continue;
                        }
                        if (!sweep.under(x + dx + off, z + dz + off, limit, limit - low, going.tall)) {
                            final int cube = map.cubeY(sweep.wants) * Floors.CUBE;
                            then = cube - going.tall - 1;
                            low = Math.min(limit + 1, cube + Floors.CUBE + Floors.OVER + 1);
                            continue;
                        }
                        if (sweep.top < low) {
                            limit = low - 1;
                            continue;
                        }
                        limit = sweep.top - 1;
                        if (!sweep.stands()) continue;
                        if (n[0] + n[1] == most) return new Standing(Arrays.copyOf(found[0], n[0]), Arrays.copyOf(found[1], n[1]), off > 0);
                        final int is = area == null || going.area.holds(x + dx + off, sweep.top / 16.0, z + dz + off, sweep.hint) ? 0 : 1;
                        found[is][n[is]++] = Trace.pack(dx, sweep.top - y, dz);
                    }
                }
            }
        }
        return new Standing(Arrays.copyOf(found[0], n[0]), Arrays.copyOf(found[1], n[1]), off > 0);
    }
}
