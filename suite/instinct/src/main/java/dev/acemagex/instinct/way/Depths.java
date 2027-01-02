package dev.acemagex.instinct.way;

/**
 * The water of a map for one that swims in it: how far up it goes over a point, where the body floats over that, and whether its box can
 * go along a straight line under water. Nothing that fills a block, or a part of one, may lie in the box, and water must cover it as
 * high as it does while the body floats. Whatever finds a cube missing names it in {@link #wants}.
 */
final class Depths {
    private static final double HAIR = 1e-4;
    /** So many sixteenths of its draft may be dry on a line: a body bobs. */
    private static final int BOBS = 4;
    /** It looks up through water so many sixteenths at a time. */
    private static final int PART = 4 * Floors.BLOCK;

    /** What a column is to the box with its feet at a height: in the way or not wet enough, water, or water that runs. */
    static final int SHUT = 1;
    static final int OPEN = 2;
    static final int RUNS = 3;

    private final Floors map;
    private final Going going;
    private final Air air;
    private final double half;
    private final int low;
    private final int draft;
    private final int room;

    /** The cube that was missing in the last look, or -1. */
    int wants = -1;
    /** Whether the water that {@link #top} looked up through ends at something solid. */
    boolean roofed;
    /** Whether water runs anywhere on the last line that could be gone. */
    boolean runs;

    private int covered;
    private int upTo;
    private final Floors.Takes wet = this::wet;
    private final Floors.Takes water = this::water;
    private final Floors.Takes full = this::full;

    Depths(final Floors map, final Going going) {
        this.map = map;
        this.going = going;
        half = going.body.wide / 2 - HAIR;
        low = going.low;
        draft = going.draft;
        room = Math.max(low, draft);
        air = new Air(map, going.body.wide, low / 16.0);
    }

    /** What a whole column is to it with its feet at a height, and all the way from there so much higher: {@link #SHUT}, {@link #OPEN} or {@link #RUNS}; 0 where a cube is missing. */
    int column(final int x, final int z, final int height, final int rise) {
        wants = -1;
        covered = height;
        upTo = height + rise + draft;
        runs = false;
        final int is = map.things(x, z, height, height + rise + room, wet);
        if (is >= 0) {
            wants = is;
            return 0;
        }
        return is != Floors.ALL || covered < upTo ? SHUT : runs ? RUNS : OPEN;
    }

    private boolean wet(final int kind, final int from, final int to, final int x0, final int z0, final int x1, final int z1) {
        if (kind < Floors.WATER) return true;
        if (kind == Floors.FALLS) return false;
        if (from <= covered) covered = Math.max(covered, to);
        runs |= kind == Floors.STREAM && from < upTo;
        return false;
    }

    /** How far up the water goes in a column from a height in it, in sixteenths; NONE where there is none, or where a cube is missing. */
    int top(final int x, final int z, final int height) {
        wants = -1;
        roofed = false;
        covered = height;
        for (int from = height; from < height + Body.DEEP * Floors.BLOCK; from += PART) {
            final int is = map.things(x, z, from, from + PART, water);
            if (is >= 0) {
                wants = is;
                return Floors.NONE;
            }
            if (is != Floors.ALL || covered < from + PART) break;
        }
        return covered > height ? covered : Floors.NONE;
    }

    private boolean water(final int kind, final int from, final int to, final int x0, final int z0, final int x1, final int z1) {
        if (kind < Floors.WATER) {
            if (to <= covered) return false; // what lies in the water behind it
            roofed = from <= covered;
            return true;
        }
        if (kind == Floors.FALLS) return false;
        if (from > covered) return true;
        covered = Math.max(covered, to);
        return false;
    }

    /**
     * Where the body floats, in sixteenths, right over a point in the water where its feet are: if its box can go straight up there.
     * NONE if it cannot, or is in no water, or where a cube is missing.
     */
    int surface(final double x, final double z, final int feet) {
        final int x0 = (int) Math.floor(x - half);
        final int x1 = (int) Math.floor(x + half);
        final int z0 = (int) Math.floor(z - half);
        final int z1 = (int) Math.floor(z + half);
        int high = Floors.NONE;
        for (int cz = z0; cz <= z1; cz++) {
            for (int cx = x0; cx <= x1; cx++) {
                high = Math.max(high, top(cx, cz, feet));
                if (wants >= 0) return Floors.NONE;
            }
        }
        if (high == Floors.NONE) return Floors.NONE;
        final int floats = high - draft;
        final Air.Is is = air.dry(x, Math.min(feet, floats) / 16.0, z, x, floats / 16.0, z);
        if (is == Air.Is.WANTS) wants = air.missing();
        return is == Air.Is.FREE ? floats : Floors.NONE;
    }

    /** Whether its box can go straight from one point to another under water, or to where it floats; false too where a cube is missing. */
    boolean line(final double ax, final double ay, final double az, final double bx, final double by, final double bz) {
        wants = -1;
        runs = false;
        final Air.Is is = air.dry(ax, ay, az, bx, by, bz);
        if (is == Air.Is.WANTS) wants = air.missing();
        if (is != Air.Is.FREE) return false;
        final double dx = bx - ax;
        final double dy = by - ay;
        final double dz = bz - az;
        final int pieces = Math.max(1, (int) Math.ceil(Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)))));
        for (int i = 0; i < pieces; i++) {
            final double a = (double) i / pieces;
            final double b = (double) (i + 1) / pieces;
            final int from = (int) Math.floor((ay + Math.min(dy * a, dy * b) + HAIR) * Floors.BLOCK);
            upTo = (int) Math.ceil((ay + Math.max(dy * a, dy * b) - HAIR) * Floors.BLOCK) + Math.max(1, draft - BOBS);
            final int x1 = (int) Math.floor(ax + Math.max(dx * a, dx * b) + half);
            final int z1 = (int) Math.floor(az + Math.max(dz * a, dz * b) + half);
            for (int cz = (int) Math.floor(az + Math.min(dz * a, dz * b) - half); cz <= z1; cz++) {
                for (int cx = (int) Math.floor(ax + Math.min(dx * a, dx * b) - half); cx <= x1; cx++) {
                    covered = from;
                    final int said = map.things(cx, cz, from, upTo, full);
                    if (said >= 0) {
                        wants = said;
                        return false;
                    }
                    if (said != Floors.ALL || covered < upTo) return false;
                }
            }
        }
        return true;
    }

    /** No air between: beside the line there may be a wall in place of water. */
    private boolean full(final int kind, final int from, final int to, final int x0, final int z0, final int x1, final int z1) {
        if (kind == Floors.FALLS) return false;
        if (from > covered) return true;
        covered = Math.max(covered, to);
        runs |= kind == Floors.STREAM;
        return false;
    }

    /** What such a line counts, in ticks: {@link Going#swims}, as often as one under water, and one in water that runs. */
    double counts(final double flat, final double up) {
        return going.swims(flat, up) * going.dipsFor * (runs ? Going.STREAMS : 1);
    }

    /** That line as a leg. */
    Leg leg(final double ax, final double ay, final double az, final double bx, final double by, final double bz) {
        final double flat = Math.hypot(bx - ax, bz - az);
        final int parts = Math.max(1, (int) Math.ceil(flat * Sweep.FINE));
        final int[] under = new int[parts + 1];
        for (int i = 0; i <= parts; i++) under[i] = (int) Math.round((ay + (by - ay) * i / parts) * Floors.BLOCK);
        return new Leg(going.dips, ax, ay, az, bx, by, bz, going.speed(low, false, Going.AFLOAT), going.swims(flat, by - ay), low / 16.0, under);
    }
}
