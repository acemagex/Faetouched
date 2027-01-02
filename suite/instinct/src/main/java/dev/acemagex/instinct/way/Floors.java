package dev.acemagex.instinct.way;

import java.util.Arrays;

/**
 * The land as a search reads it, and all it ever reads: for each column of blocks the things in it from the bottom up, and so
 * every height a body can stand on with the room above. It comes in cubes of 16 blocks, which whoever knows the world fills in:
 * a search that comes to a cube nobody has given yet stops and names it ({@link Search#wants}).
 *
 * <p>Heights are whole sixteenths of a block, so nothing is compared by a hair.
 */
public final class Floors {
    /** Sixteenths in a block, and in a cube. */
    public static final int BLOCK = 16;
    static final int CUBE = 256;
    /** What a thing is: ground and walls, what a body must not touch, or water. */
    public static final int SOLID = 0;
    public static final int HARM = 1;
    public static final int WATER = 2;
    /** Water too, but it runs, or bubbles rise or sink in it. */
    public static final int STREAM = 3;
    /** Water that falls, and has more of it over it or under it. It carries nobody: to one that swims it is none at all, to everybody else it is water. */
    public static final int FALLS = 4;
    /** Cubes that a map may be wide and high at the most: a place then fits in one number. */
    public static final int MOST = 32;

    static final int NONE = Integer.MIN_VALUE / 2;
    static final int SKY = Integer.MAX_VALUE / 2;
    /** A thing may stand half a block out of its cube, as a fence does. */
    static final int OVER = 8;
    private static final int WHOLE = -1;

    /** Things of 16 x 16 x 16 blocks, column by column. Never changed once made, so any thread may read it. */
    public static final class Cube {
        /** Nothing but air. */
        public static final Cube AIR = new Maker().done();
        /** Land that is not to be had, such as a chunk that is not loaded: the edge of the world. */
        public static final Cube GONE = new Maker().done();

        private final char[] first;
        private final short[] low;
        private final short[] high;
        private final byte[] kind;
        /** The part of its column that each thing fills; null where all fill the whole. */
        private final int[] foot;

        private Cube(final char[] first, final short[] low, final short[] high, final byte[] kind, final int[] foot) {
            this.first = first;
            this.low = low;
            this.high = high;
            this.kind = kind;
            this.foot = foot;
        }

        /** Whether there is the same in another. */
        public boolean same(final Cube o) {
            return o == this || Arrays.equals(first, o.first) && Arrays.equals(low, o.low) && Arrays.equals(high, o.high) && Arrays.equals(kind, o.kind) && Arrays.equals(foot, o.foot);
        }

        /** Bytes it takes, about. */
        public int size() {
            return 100 + first.length * 2 + low.length * (foot == null ? 5 : 9);
        }
    }

    /** Fills a cube: columns in order (z first, then x), the things of each from the bottom up, all in sixteenths within the cube. */
    public static final class Maker {
        private final char[] first = new char[257];
        private short[] low = new short[256];
        private short[] high = new short[256];
        private byte[] kind = new byte[256];
        private int[] foot = new int[256];
        private boolean parts;
        private int n;
        private int column;

        /** Something that fills its column from {@code from} up to {@code to}. */
        public Maker add(final int x, final int z, final int from, final int to, final int what) {
            return put(x, z, from, to, what, WHOLE);
        }

        /** Something that fills only a part of its column, in sixteenths: from (x0, z0) to (x1, z1). */
        public Maker add(final int x, final int z, final int from, final int to, final int what, final int x0, final int z0, final int x1, final int z1) {
            if (x0 <= 0 && z0 <= 0 && x1 >= BLOCK && z1 >= BLOCK) return put(x, z, from, to, what, WHOLE);
            return put(x, z, from, to, what, x0 | z0 << 8 | x1 << 16 | z1 << 24);
        }

        private Maker put(final int x, final int z, final int from, final int to, final int what, final int part) {
            final int c = z << 4 | x;
            if (c < column || c > 255 || from < 0 || from >= CUBE || to <= from || to > CUBE + OVER) throw new IllegalArgumentException("a thing out of order or out of its cube: " + x + " " + z + " from " + from + " to " + to);
            while (column < c) first[++column] = (char) n;
            final boolean more = n > first[c];
            if (more && from < low[n - 1]) throw new IllegalArgumentException("a thing below the last in its column: " + x + " " + z + " from " + from);
            if (more && part == WHOLE && foot[n - 1] == WHOLE && kind[n - 1] == what && from <= high[n - 1]) {
                high[n - 1] = (short) Math.max(high[n - 1], to);
                return this;
            }
            if (n == low.length) {
                low = Arrays.copyOf(low, n * 2);
                high = Arrays.copyOf(high, n * 2);
                kind = Arrays.copyOf(kind, n * 2);
                foot = Arrays.copyOf(foot, n * 2);
            }
            low[n] = (short) from;
            high[n] = (short) to;
            kind[n] = (byte) what;
            foot[n++] = part;
            parts |= part != WHOLE;
            return this;
        }

        public Cube done() {
            while (column < 256) first[++column] = (char) n;
            return new Cube(first.clone(), Arrays.copyOf(low, n), Arrays.copyOf(high, n), Arrays.copyOf(kind, n), parts ? Arrays.copyOf(foot, n) : null);
        }
    }

    /** What was found of one column about a height. Each reader has its own, so many may read one map. */
    static final class Column {
        /** The highest thing not above the height asked for, or NONE as deep as was looked. */
        int top;
        /** The underside of the lowest thing that reaches above that height. */
        int roof;
        /** The top of the water over the ground, or NONE. */
        int water;
        /** The underside of that water: so far down it goes with no air in it. */
        int bed;
        /** Whether what is on top does harm. */
        boolean harm;
        /** Whether something here fills only a part of the column, and was taken as the whole. */
        boolean odd;
        /** The sixteenths of the block on which such things begin or end, a bit each. */
        int linesX;
        int linesZ;
        /** Whether the map, or the land, ends here. */
        boolean end;
        boolean gone;
        /** The cube that is missing. */
        int wants;
        /** How deep whoever asks lies in the water as it floats, in sixteenths; 0 for one that does not swim. What it floats at is {@link #top} to it, where that is higher than the ground. */
        int draft;
        /** Whether it floats there, and does not stand; and whether the water there is a {@link #STREAM}. */
        boolean floats;
        boolean streams;
    }

    /** The first cube on each axis, and how many there are. Only {@link #grow} makes them others. */
    public int x0;
    public int y0;
    public int z0;
    public int wide;
    public int high;
    public int deep;
    private Cube[] cubes;
    /** How often a cube was given in place of another. */
    int changes;

    /** An empty map: the first cube on each axis, in cubes, and how many it holds along x, y and z. */
    public Floors(final int x0, final int y0, final int z0, final int wide, final int high, final int deep) {
        if (Math.min(wide, Math.min(high, deep)) < 1 || Math.max(wide, Math.max(high, deep)) > MOST) throw new IllegalArgumentException("a map of " + wide + " x " + high + " x " + deep + " cubes");
        this.x0 = x0;
        this.y0 = y0;
        this.z0 = z0;
        this.wide = wide;
        this.high = high;
        this.deep = deep;
        cubes = new Cube[wide * high * deep];
    }

    private int index(final int x, final int y, final int z) {
        return ((y - y0) * deep + z - z0) * wide + x - x0;
    }

    private boolean within(final int x, final int y, final int z) {
        return x >= x0 && x < x0 + wide && y >= y0 && y < y0 + high && z >= z0 && z < z0 + deep;
    }

    /** Gives a cube, or gives one anew once its land has changed; null takes it back. */
    public void set(final int x, final int y, final int z, final Cube cube) {
        if (!within(x, y, z)) throw new IllegalArgumentException("no cube " + x + " " + y + " " + z + " in this map");
        final int i = index(x, y, z);
        if (cubes[i] != null && cubes[i] != cube) changes++;
        cubes[i] = cube;
    }

    /** The cube there, or null for one not given yet or beyond the map. */
    public Cube get(final int x, final int y, final int z) {
        return within(x, y, z) ? cubes[index(x, y, z)] : null;
    }

    /** The same map with the same cubes, which stays as it is now. */
    Floors copy() {
        final Floors out = new Floors(x0, y0, z0, wide, high, deep);
        System.arraycopy(cubes, 0, out.cubes, 0, cubes.length);
        return out;
    }

    /** Whether another's land is all on this map. */
    boolean holds(final Floors o) {
        return o.x0 >= x0 && o.y0 >= y0 && o.z0 >= z0 && o.x0 + o.wide <= x0 + wide && o.y0 + o.high <= y0 + high && o.z0 + o.deep <= z0 + deep;
    }

    /** Whether it could grow by another's land, and would not be too large. */
    boolean fits(final Floors o) {
        return Math.max(x0 + wide, o.x0 + o.wide) - Math.min(x0, o.x0) <= MOST && Math.max(y0 + high, o.y0 + o.high) - Math.min(y0, o.y0) <= MOST && Math.max(z0 + deep, o.z0 + o.deep) - Math.min(z0, o.z0) <= MOST;
    }

    /** From now on it is a map of another's land too, and keeps the cubes that it was given. Whoever counts places by its corner must begin anew. */
    void grow(final Floors o) {
        if (holds(o)) return;
        final Floors was = copy();
        x0 = Math.min(x0, o.x0);
        y0 = Math.min(y0, o.y0);
        z0 = Math.min(z0, o.z0);
        wide = Math.max(was.x0 + wide, o.x0 + o.wide) - x0;
        high = Math.max(was.y0 + high, o.y0 + o.high) - y0;
        deep = Math.max(was.z0 + deep, o.z0 + o.deep) - z0;
        cubes = new Cube[wide * high * deep];
        was.all((x, y, z, cube) -> {
            cubes[index(x, y, z)] = cube;
            return true;
        });
    }

    /** What may be asked of a cube: where it lies, in cubes, and the cube. */
    interface Asks {
        boolean ask(int x, int y, int z, Cube cube);
    }

    /** Whether something is so of every cube that was given. */
    boolean all(final Asks is) {
        for (int i = 0; i < cubes.length; i++) if (cubes[i] != null && !is.ask(cubeX(i), cubeY(i), cubeZ(i), cubes[i])) return false;
        return true;
    }

    /** Bytes that the cubes in it take, about. */
    public long size() {
        long n = 50 + cubes.length * 4L;
        for (final Cube c : cubes) if (c != null && c != Cube.AIR && c != Cube.GONE) n += c.size();
        return n;
    }

    int cubeX(final int index) {
        return index % wide + x0;
    }

    int cubeY(final int index) {
        return index / wide / deep + y0;
    }

    int cubeZ(final int index) {
        return index / wide % deep + z0;
    }

    /** Every height in a column that something can stand on, from the bottom up, each with the room above it, in sixteenths. */
    public int[][] of(final int x, final int z) {
        final Column c = new Column();
        final int bottom = y0 * CUBE;
        int[][] out = new int[0][];
        for (int limit = (y0 + high) * CUBE; limit >= bottom; limit = c.top - 1) {
            if (!column(x, z, limit, limit - bottom, CUBE, null, c)) throw new IllegalStateException("a cube of this column is missing");
            if (c.top < bottom || c.end) break;
            if (c.roof == c.top || c.harm) continue;
            out = Arrays.copyOf(out, out.length + 1);
            out[out.length - 1] = new int[] {c.top, Math.min(c.roof, SKY) - c.top};
        }
        for (int i = 0, j = out.length - 1; i < j; i++, j--) {
            final int[] t = out[i];
            out[i] = out[j];
            out[j] = t;
        }
        return out;
    }

    /**
     * Reads one column: what stands highest there up to {@code limit}, no further than {@code down} below it, and what hangs over
     * that, looking {@code up} above it.
     *
     * @param box the sixteenths of a block that the body's box covers (its least x and z, its greatest x and z), and only what lies
     *            under it counts; null for all
     * @return false where a cube is missing, named in {@code out.wants}
     */
    boolean column(final int x, final int z, final int limit, final int down, final int up, final int[] box, final Column out) {
        out.top = NONE;
        out.roof = SKY;
        out.water = NONE;
        out.bed = NONE;
        out.harm = false;
        out.odd = false;
        out.linesX = 0;
        out.linesZ = 0;
        out.end = false;
        out.gone = false;
        final int cx = (x >> 4) - x0;
        final int cz = (z >> 4) - z0;
        if (cx < 0 || cx >= wide || cz < 0 || cz >= deep) return wall(out);
        final int at = (z & 15) << 4 | x & 15;
        final int last = (limit - down - OVER - 1 >> 8) - y0;
        for (int cy = Math.min(high - 1, (limit + up >> 8) - y0); cy >= last; cy--) {
            if (cy < 0) {
                out.end = true;
                break;
            }
            final int index = (cy * deep + cz) * wide + cx;
            final Cube c = cubes[index];
            if (c == null) {
                out.wants = index;
                return false;
            }
            if (c == Cube.GONE) {
                out.gone = true;
                return wall(out);
            }
            final int base = cy + y0 << 8;
            for (int i = c.first[at + 1] - 1; i >= c.first[at]; i--) {
                if (c.foot != null && c.foot[i] != WHOLE) {
                    out.odd = true;
                    out.linesX |= 1 << (c.foot[i] & 255) | 1 << (c.foot[i] >> 16 & 255);
                    out.linesZ |= 1 << (c.foot[i] >> 8 & 255) | 1 << (c.foot[i] >> 24 & 255);
                    if (box != null && !under(c.foot[i], x * BLOCK, z * BLOCK, box)) continue;
                }
                final int top = base + c.high[i];
                if (c.kind[i] >= WATER) {
                    if (c.kind[i] == FALLS && out.draft > 0) continue;
                    if (out.water == NONE || out.draft > 0 && top < out.bed && out.water - out.draft > limit) { // to one that swims, what hangs in the air over it is no surface
                        out.streams = c.kind[i] == STREAM;
                        out.water = top;
                        out.bed = base + c.low[i];
                    } else if (top >= out.bed) out.bed = Math.min(out.bed, base + c.low[i]);
                } else if (top > limit) {
                    out.roof = Math.min(out.roof, base + c.low[i]);
                    out.water = NONE; // it lies on the roof
                } else if (top > out.top) {
                    out.top = top;
                    out.harm = c.kind[i] == HARM;
                }
                if (out.top != NONE && c.foot == null) break;
            }
            if (out.top != NONE) break;
        }
        if (out.top < limit - down) { // it was in the same cube, but it is deeper than was asked
            out.top = NONE;
            out.harm = false;
        }
        if (out.draft > 0) floats(out, limit, limit - down);
        return true;
    }

    /** To one that swims the surface is a floor, as far beneath it as the body lies in the water; where the ground is higher than that it stands. */
    private static void floats(final Column out, final int limit, final int least) {
        out.floats = false;
        final int high = out.water - out.draft;
        if (out.water == NONE || high > limit || high < least || high <= out.top || high < out.bed) return;
        out.harm &= out.top > high - OVER;
        out.top = high;
        out.floats = true;
    }

    /** Whoever is handed the things of a column. */
    interface Takes {
        /**
         * A thing of a kind, from {@code low} up to {@code high}, and the part of its block that it fills, all in sixteenths.
         *
         * @return whether it wants no more
         */
        boolean takes(int kind, int low, int high, int x0, int z0, int x1, int z1);
    }

    /** What {@link #things} says beside the number of a missing cube. */
    static final int ALL = -1;
    static final int STOPPED = -2;
    static final int END = -3;
    static final int NOT_LOADED = -4;

    /**
     * Hands over all that reaches into a column between two heights, in sixteenths: one that only touches them does not.
     *
     * @return ALL, or STOPPED where whoever takes them wants no more; END where the map ends, NOT_LOADED where the land does; else
     *         the number of a cube that is missing
     */
    int things(final int x, final int z, final int from, final int to, final Takes who) {
        final int cx = (x >> 4) - x0;
        final int cz = (z >> 4) - z0;
        if (cx < 0 || cx >= wide || cz < 0 || cz >= deep) return END;
        final int at = (z & 15) << 4 | x & 15;
        final int last = (to - 1 >> 8) - y0;
        for (int cy = (from - OVER >> 8) - y0; cy <= last; cy++) {
            if (cy < 0 || cy >= high) return END;
            final int index = (cy * deep + cz) * wide + cx;
            final Cube c = cubes[index];
            if (c == null) return index;
            if (c == Cube.GONE) return NOT_LOADED;
            final int base = cy + y0 << 8;
            for (int i = c.first[at]; i < c.first[at + 1]; i++) {
                if (base + c.low[i] >= to) break;
                if (base + c.high[i] <= from) continue;
                final int part = c.foot == null ? WHOLE : c.foot[i];
                final boolean stops = part == WHOLE ? who.takes(c.kind[i], base + c.low[i], base + c.high[i], 0, 0, BLOCK, BLOCK) : who.takes(c.kind[i], base + c.low[i], base + c.high[i], part & 255, part >> 8 & 255, part >> 16 & 255, part >> 24 & 255);
                if (stops) return STOPPED;
            }
        }
        return ALL;
    }

    private static boolean wall(final Column out) {
        out.end = true;
        out.floats = false;
        out.top = NONE;
        out.roof = NONE;
        return true;
    }

    /** Whether that part of the column that begins at x, z lies under the box; all in sixteenths. */
    private static boolean under(final int part, final int x, final int z, final int[] box) {
        return x + (part & 255) <= box[2] && z + (part >> 8 & 255) <= box[3] && x + (part >> 16 & 255) > box[0] && z + (part >> 24 & 255) > box[1];
    }
}
