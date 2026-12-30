package dev.acemagex.instinct.way;

import java.util.Arrays;

/**
 * What a search notes as it goes on, for somebody who looks on at it: the places it looked at, in that order, and what it took. A
 * search only writes here and never reads it, so it finds the same with one as without.
 *
 * <p>A place is one number, counted from where the search began: ten bits each for x and z in blocks, twelve for the height in
 * eighths of a block.
 */
public final class Trace {
    /** So many places are kept at the most. Of a longer search every second one is, then every fourth and so on: it is all there, and its order too. */
    public static final int MOST = 4096;
    private static final int SIDE = 512;
    private static final int HIGH = 2048;
    /** Sixteenths of a block in one step of the height. */
    private static final int COARSE = 2;

    /** Where it is counted from: a block, and its height in sixteenths. */
    public final int x;
    public final int y;
    public final int z;
    /** Whether a place is the middle of a block, and not a corner. */
    public final boolean middle;

    private int[] places = new int[256];
    private int count;
    private int step = 1;
    private int offered;
    private long nanos;
    private boolean told;

    /** For a search that begins there, for a body so wide. */
    public Trace(final Search.Ask ask, final Body body) {
        this((int) Math.floor(ask.x0()), (int) Math.round(ask.y0() * Floors.BLOCK), (int) Math.floor(ask.z0()), body.cells() % 2 != 0);
    }

    Trace(final int x, final int y, final int z, final boolean middle) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.middle = middle;
    }

    /** A place as one number, counted from another; y in sixteenths. One too far off is taken to the edge of what fits. */
    static int pack(final int dx, final int dy, final int dz) {
        return clip(dx, SIDE) + SIDE << 22 | clip(dz, SIDE) + SIDE << 12 | clip(Math.floorDiv(dy, COARSE), HIGH) + HIGH;
    }

    private static int clip(final int v, final int most) {
        return Math.max(-most, Math.min(most - 1, v));
    }

    /** Blocks from where it is counted from. */
    public static int alongX(final int place) {
        return (place >>> 22) - SIDE;
    }

    public static int alongZ(final int place) {
        return (place >>> 12 & 2 * SIDE - 1) - SIDE;
    }

    /** The same upward, in blocks. */
    public static double up(final int place) {
        return ((place & 2 * HIGH - 1) - HIGH) * COARSE / (double) Floors.BLOCK;
    }

    /** It looked at a place. */
    void looks(final int px, final int py, final int pz) {
        if (offered++ % step != 0) return;
        if (count == MOST) {
            count = thin(places, count, 2);
            step *= 2;
            if ((offered - 1) % step != 0) return;
        }
        if (count == places.length) places = Arrays.copyOf(places, count * 2);
        places[count++] = pack(px - x, py - y, pz - z);
    }

    /** Leaves only the first of every so many; gives how many are left. */
    public static int thin(final int[] of, final int count, final int every) {
        int n = 0;
        for (int i = 0; i < count; i += every) of[n++] = of[i];
        return n;
    }

    /** It goes to the nearest place that another search had found: no way leads to its goal. */
    void told() {
        told = true;
    }

    /** It had a turn that took so long. */
    public void took(final long more) {
        nanos += more;
    }

    /** The places noted, and how many it looked at for each of them. */
    public int count() {
        return count;
    }

    public int step() {
        return step;
    }

    /** The first so many of them, in the order in which it looked at them. */
    public int[] first(final int many) {
        return Arrays.copyOf(places, Math.min(many, count));
    }

    public long nanos() {
        return nanos;
    }

    public boolean isTold() {
        return told;
    }
}
