package dev.acemagex.instinct.way;

/**
 * The free space of a map for the box of one that flies: whether the whole box is free at a point or along a line, and what lies under
 * and over it. Ground, water and what harms are all the same to it: none of them may touch the box. A point is the middle of the box's
 * underside. Whatever says that it lacks a cube names it in {@link #wants}.
 */
public final class Air {
    /** What it finds: room for the whole box, something in it, the end of the map, the end of the land that is loaded, or a cube that nobody gave yet. */
    public enum Is { FREE, FULL, END, NOT_LOADED, WANTS }

    /** Blocks by which a box may reach into something and still only touch it. */
    private static final double HAIR = 1e-4;
    private static final double S = Floors.BLOCK;

    private final Floors map;
    private final double half;
    private final double high;
    /** Blocks to every side that must be free beside the box itself. */
    private final double spare;
    private int wants;

    // the line that is looked at, and the column it is looked at in
    private double x;
    private double y;
    private double z;
    private double dx;
    private double dy;
    private double dz;
    private int blockX;
    private int blockZ;
    /** The last kind of thing that counts: only ground and walls for one that is to get out of water, or of what harms it; no water for one that swims. */
    private int counts;
    private double under;
    private double over;
    private final Floors.Takes hits = this::hits;
    private final Floors.Takes bounds = this::bounds;

    /** @param wide the width of the box, @param high its height, in blocks */
    public Air(final Floors map, final double wide, final double high) {
        this(map, wide, high, 0);
    }

    /** @param spare blocks to every side that must be free beside the box itself */
    Air(final Floors map, final double wide, final double high, final double spare) {
        this.map = map;
        this.half = wide / 2 + spare;
        this.high = high + 2 * spare;
        this.spare = spare;
    }

    /** The cube that was missing: x, y and z, in cubes. */
    public int[] wants() {
        return new int[] {map.cubeX(wants), map.cubeY(wants), map.cubeZ(wants)};
    }

    /** The same cube by its number on the map. */
    int missing() {
        return wants;
    }

    /** Whether the box has room at a point. */
    public Is room(final double x, final double y, final double z) {
        return line(x, y, z, x, y, z, false);
    }

    /**
     * Whether the box has room all along a straight line. Nothing between two points of it is passed over: each thing near the line is
     * held against the whole space that the box goes through.
     *
     * @param walls whether water and what harms may lie in it
     */
    public Is line(final double x0, final double y0, final double z0, final double x1, final double y1, final double z1, final boolean walls) {
        return line(x0, y0, z0, x1, y1, z1, walls ? Floors.SOLID : Floors.FALLS);
    }

    /** The same for a box that may be in water. */
    Is dry(final double x0, final double y0, final double z0, final double x1, final double y1, final double z1) {
        return line(x0, y0, z0, x1, y1, z1, Floors.HARM);
    }

    private Is line(final double x0, final double y0, final double z0, final double x1, final double y1, final double z1, final int most) {
        x = x0;
        y = y0 - spare;
        z = z0;
        dx = x1 - x0;
        dy = y1 - y0;
        dz = z1 - z0;
        counts = most;
        final double r = half - HAIR;
        // in pieces of a block at the most, so that a slanting line asks only for the columns beside it
        final int pieces = Math.max(1, (int) Math.ceil(Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)))));
        for (int i = 0; i < pieces; i++) {
            final double a = (double) i / pieces;
            final double b = (double) (i + 1) / pieces;
            final int from = (int) Math.floor((Math.min(y + dy * a, y + dy * b) + HAIR) * S);
            final int to = (int) Math.ceil((Math.max(y + dy * a, y + dy * b) + high - HAIR) * S);
            final int maxX = (int) Math.floor(Math.max(x + dx * a, x + dx * b) + r);
            final int maxZ = (int) Math.floor(Math.max(z + dz * a, z + dz * b) + r);
            for (blockZ = (int) Math.floor(Math.min(z + dz * a, z + dz * b) - r); blockZ <= maxZ; blockZ++) {
                for (blockX = (int) Math.floor(Math.min(x + dx * a, x + dx * b) - r); blockX <= maxX; blockX++) {
                    final Is is = said(map.things(blockX, blockZ, from, to, hits));
                    if (is != Is.FREE) return is;
                }
            }
        }
        return Is.FREE;
    }

    /** Whether nothing at all is in the whole blocks from one on, so many each way and so many up. */
    Is empty(final int x, final int y, final int z, final int wide, final int high) {
        for (int bz = z; bz < z + wide; bz++) {
            for (int bx = x; bx < x + wide; bx++) {
                final Is is = said(map.things(bx, bz, y * Floors.BLOCK, (y + high) * Floors.BLOCK, Air::any));
                if (is != Is.FREE) return is;
            }
        }
        return Is.FREE;
    }

    /** Looks how low and how high the box could go from a point, so many blocks at the most and no farther than the map: {@link #under} and {@link #over} say it then. */
    Is looks(final double px, final double py, final double pz, final double down, final double up) {
        x = px;
        y = py;
        z = pz;
        under = py - down;
        over = py + up;
        final double r = half - HAIR;
        final int maxX = (int) Math.floor(px + r);
        final int maxZ = (int) Math.floor(pz + r);
        final int from = Math.max((int) Math.floor((py - down) * S), (map.y0 << 4) * Floors.BLOCK + Floors.OVER);
        final int to = Math.min((int) Math.ceil((py + up + high) * S), (map.y0 + map.high << 4) * Floors.BLOCK);
        for (blockZ = (int) Math.floor(pz - r); blockZ <= maxZ; blockZ++) {
            for (blockX = (int) Math.floor(px - r); blockX <= maxX; blockX++) {
                final Is is = said(map.things(blockX, blockZ, from, to, bounds));
                if (is != Is.FREE) return is;
            }
        }
        return Is.FREE;
    }

    double under() {
        return under;
    }

    double over() {
        return over;
    }

    private Is said(final int is) {
        if (is >= 0) {
            wants = is;
            return Is.WANTS;
        }
        return is == Floors.ALL ? Is.FREE : is == Floors.STOPPED ? Is.FULL : is == Floors.END ? Is.END : Is.NOT_LOADED;
    }

    private static boolean any(final int kind, final int low, final int top, final int x0, final int z0, final int x1, final int z1) {
        return true;
    }

    /** Whether the box comes into a thing on its line: that is, whether its point comes into the thing grown by the box. */
    private boolean hits(final int kind, final int low, final int top, final int x0, final int z0, final int x1, final int z1) {
        if (kind > counts) return false;
        double from = 0;
        double to = 1;
        final double r = half - HAIR;
        for (int axis = 0; axis < 3; axis++) {
            final double at = axis == 0 ? x : axis == 1 ? y : z;
            final double goes = axis == 0 ? dx : axis == 1 ? dy : dz;
            final double least = axis == 0 ? blockX + x0 / S - r : axis == 1 ? low / S - high + HAIR : blockZ + z0 / S - r;
            final double most = axis == 0 ? blockX + x1 / S + r : axis == 1 ? top / S - HAIR : blockZ + z1 / S + r;
            if (Math.abs(goes) < 1e-9) {
                if (at <= least || at >= most) return false;
                continue;
            }
            final double a = (least - at) / goes;
            final double b = (most - at) / goes;
            from = Math.max(from, Math.min(a, b));
            to = Math.min(to, Math.max(a, b));
            if (from >= to) return false;
        }
        return true;
    }

    private boolean bounds(final int kind, final int low, final int top, final int x0, final int z0, final int x1, final int z1) {
        final double r = half - HAIR;
        if (blockX + x0 / S >= x + r || blockX + x1 / S <= x - r || blockZ + z0 / S >= z + r || blockZ + z1 / S <= z - r) return false;
        if (top / S <= y + HAIR) under = Math.max(under, top / S);
        else if (low / S >= y + high - HAIR) over = Math.min(over, low / S - high);
        return false;
    }
}
