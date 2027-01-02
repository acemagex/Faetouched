package dev.acemagex.instinct.tool;

import dev.acemagex.instinct.way.Floors;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.IntFunction;

/**
 * Made-up land for trying way-finding on. The five kinds of hills are drawn exactly as the trial in JavaScript draws them
 * (prototypes/way-finding/trial.js), number for number, so both can be compared land by land; the rest have ground above ground.
 */
public final class Lands {
    /** What is at a block: {@link #AIR}, or what {@link Floors} calls it. */
    public interface Drawn {
        int at(int x, int y, int z);
    }

    /** A height for every column: solid beneath it, from y 0. */
    public interface Heights {
        int at(int x, int z);
    }

    public static final int AIR = -1;
    /** Ground that fills only a part of its block: a fence post, a fence along x and one along z, and a slab. */
    public static final int POST = 10;
    public static final int FENCE_X = 11;
    public static final int FENCE_Z = 12;
    public static final int SLAB = 13;
    private static final int[] WHOLE = {0, 0, 0, 16, 16, 16};
    private static final int[][] PARTS = {{6, 0, 6, 10, 24, 10}, {0, 0, 6, 16, 24, 10}, {6, 0, 0, 10, 24, 16}, {0, 0, 0, 16, 8, 16}};
    /** Blocks along x and z of every land here. */
    public static final int WIDE = 96;
    /** Blocks between one floor of the caverns and the next. */
    private static final int STOREY = 9;
    private static final int LOWEST = 40;

    private Lands() {
    }

    /** Whether that is water of any kind; what fills a part of its block has higher numbers. */
    public static boolean water(final int is) {
        return is >= Floors.WATER && is <= Floors.FALLS;
    }

    /** Smooth noise from a seed, the same on every machine and in the trial. */
    static final class Noise {
        private final int seed;

        Noise(final int seed) {
            this.seed = seed;
        }

        private double corner(final int x, final int z) {
            int h = x * 374761393 + z * 668265263 + seed * 1274126177;
            h = (h ^ h >>> 13) * 1274126177;
            return ((h ^ h >>> 16) & 0xFFFFFFFFL) / 4294967296.0;
        }

        private static double mix(final double a, final double b, final double t) {
            return a + (b - a) * t * t * (3 - 2 * t);
        }

        double at(final double x, final double z) {
            final int ix = (int) Math.floor(x);
            final int iz = (int) Math.floor(z);
            final double fx = x - ix;
            final double fz = z - iz;
            return mix(mix(corner(ix, iz), corner(ix + 1, iz), fx), mix(corner(ix, iz + 1), corner(ix + 1, iz + 1), fx), fz);
        }
    }

    /** The part of its block that a thing fills, in sixteenths: from x, y, z to x, y, z. A fence stands half a block out of it. */
    static int[] part(final int what) {
        return what < POST ? WHOLE : PARTS[what - POST];
    }

    private static Heights hills(final int seed, final double high, final double wide) {
        final Noise n = new Noise(seed);
        return (x, z) -> (int) Math.floor(64 + high * (n.at(x / wide, z / wide) + 0.35 * n.at(x / 9.0 + 50, z / 9.0 + 50)));
    }

    /** The same land, each block of it worked out once: whoever walks or floods it asks for the same ones over and over. For one thread. */
    private static Drawn kept(final Drawn land) {
        final int high = 128;
        final byte[] known = new byte[WIDE * WIDE * high]; // 0 for "not asked yet", else two more than what is there
        return (x, y, z) -> {
            if (x < 0 || y < 0 || z < 0 || x >= WIDE || y >= high || z >= WIDE) return land.at(x, y, z);
            final int i = (y * WIDE + z) * WIDE + x;
            if (known[i] == 0) known[i] = (byte) (land.at(x, y, z) + 2);
            return known[i] - 2;
        };
    }

    /** The trial's five kinds, by its names for them. */
    public static Map<String, IntFunction<Heights>> trial() {
        final Map<String, IntFunction<Heights>> out = new LinkedHashMap<>();
        out.put("open rolling hills", s -> hills(s, 14, 34));
        out.put("steep hills", s -> hills(s, 34, 30));
        out.put("wooded hills", s -> {
            final Heights base = hills(s, 14, 34);
            final Noise n = new Noise(s + 99);
            return (x, z) -> base.at(x, z) + (n.at(Math.floor(x / 2.0) * 7.3, Math.floor(z / 2.0) * 7.3) < 0.05 ? 10 : 0);
        });
        out.put("terraces 3 high", s -> {
            final Heights h = hills(s, 22, 40);
            return (x, z) -> Math.floorDiv(h.at(x, z), 3) * 3;
        });
        out.put("a gorge 7 wide", s -> {
            final Heights h = hills(s, 10, 40);
            final Noise n = new Noise(s + 5);
            return (x, z) -> Math.abs(x - (48 + 14 * (n.at(0.5, z / 20.0) - 0.5))) < 3.5 ? 40 : h.at(x, z);
        });
        return out;
    }

    /** Lands with ground over ground. */
    public static Map<String, IntFunction<Drawn>> deep() {
        final Map<String, IntFunction<Drawn>> out = new LinkedHashMap<>();
        out.put("caverns on three floors", Lands::caverns);
        out.put("overhangs and a stream", Lands::overhangs);
        return out;
    }

    /** Low hills with fences that have gaps, posts that stand alone, and slabs. */
    public static Drawn fences(final int seed) {
        final Heights ground = hills(seed, 9, 40);
        final Noise n = new Noise(seed + 3);
        return kept((x, y, z) -> {
            if (x < 0 || z < 0 || x >= WIDE || z >= WIDE) return Floors.SOLID;
            final int h = ground.at(x, z);
            if (y != h) return y < h ? Floors.SOLID : AIR;
            if (Math.floorMod(z, 17) == 8 && n.at(x / 5.0, z) > 0.45) return FENCE_X;
            if (Math.floorMod(x, 19) == 7 && n.at(x, z / 5.0) > 0.45) return FENCE_Z;
            final double some = n.corner(x, z);
            return some < 0.03 ? POST : some < 0.08 ? SLAB : AIR;
        });
    }

    /** Flat ground with houses: walls four high about a room, a roof, a door two wide in one or two of them, and a hedge here and there. */
    public static Drawn houses(final int seed) {
        final Noise n = new Noise(seed + 11);
        final int each = 19;
        return kept((x, y, z) -> {
            if (x < 0 || z < 0 || x >= WIDE || z >= WIDE || y < 64) return Floors.SOLID;
            final int hx = Math.floorDiv(x, each);
            final int hz = Math.floorDiv(z, each);
            final int ix = x - hx * each - 2 - (int) (4 * n.corner(hx, hz));
            final int iz = z - hz * each - 2 - (int) (4 * n.corner(hz + 40, hx));
            final int wide = 7 + (int) (5 * n.corner(hx + 80, hz));
            final int deep = 7 + (int) (5 * n.corner(hx, hz + 80));
            if (ix < 0 || iz < 0 || ix >= wide || iz >= deep) return y == 64 && Math.floorMod(x + 2 * z, 23) < 4 && z % 5 == 0 ? Floors.SOLID : AIR;
            if (y == 68) return Floors.SOLID;
            if (y > 68) return AIR;
            final boolean wall = ix == 0 || iz == 0 || ix == wide - 1 || iz == deep - 1;
            final boolean door = y < 67 && (iz == 0 && Math.abs(ix - wide / 2) < 1.5 || n.corner(hx + 7, hz + 7) > 0.5 && ix == wide - 1 && Math.abs(iz - deep / 2) < 1.5);
            return wall && !door ? Floors.SOLID : AIR;
        });
    }

    /** Floors in solid rock over each other, each with its own bumps, walls and roofs of many heights, and ramps from each to the next. */
    private static Drawn caverns(final int seed) {
        final Noise n = new Noise(seed);
        return kept((x, y, z) -> {
            if (y < LOWEST || x < 1 || z < 1 || x >= WIDE - 1 || z >= WIDE - 1) return Floors.SOLID;
            if (y >= LOWEST + 3 * STOREY) return AIR;
            // a ramp: one block up for each block along x, four wide, from one floor to the next
            for (int f = 0; f < 2; f++) {
                for (int k = 0; k < 2; k++) {
                    final int rx = 12 + 34 * k + 20 * f + (int) (n.at(f * 3.1 + 0.5, k * 5.3 + 0.5) * 12);
                    final int rz = 10 + 40 * k + (int) (n.at(f * 7.7 + 0.5, k * 2.9 + 9.5) * 30);
                    final int along = x - rx;
                    if (z < rz || z >= rz + 4 || along < -3 || along > STOREY + 3) continue;
                    final int ground = LOWEST + STOREY * f + 1 + Math.max(0, Math.min(STOREY, along));
                    if (y < ground && y >= LOWEST + STOREY * f) return Floors.SOLID;
                    if (y >= ground && y < ground + 6) return AIR;
                }
            }
            final int floor = (y - LOWEST) / STOREY;
            final int up = (y - LOWEST) % STOREY;
            if (up < (n.at(x / 7.0 + 31 * floor, z / 7.0) > 0.62 ? 2 : 1)) return Floors.SOLID;
            final double roof = n.at(x / 11.0 + 17 * floor, z / 11.0 + 80);
            if (up >= 1 + (roof < 0.2 ? 3 : roof < 0.45 ? 5 : 7)) return Floors.SOLID;
            return n.at(x / 5.0 + 60 * floor, z / 5.0 + 200) > 0.78 ? Floors.SOLID : AIR;
        });
    }

    /** Hills with slabs of rock hung over them, some high enough to walk under, some to duck under, some shut; and a stream, a block deep. */
    private static Drawn overhangs(final int seed) {
        final Heights ground = hills(seed, 18, 34);
        final Noise n = new Noise(seed + 7);
        return kept((x, y, z) -> {
            if (x < 0 || z < 0 || x >= WIDE || z >= WIDE) return Floors.SOLID;
            final int h = ground.at(x, z);
            if (Math.abs(z - (48 + 30 * (n.at(x / 25.0, 0.5) - 0.5))) < 2) return y < h - 2 ? Floors.SOLID : y < h - 1 ? Floors.WATER : AIR;
            if (y < h) return Floors.SOLID;
            if (n.at(x / 8.0 + 11, z / 8.0 + 11) < 0.62) return AIR;
            final int level = 67 + (int) Math.floor(18 * (n.at(Math.floor(x / 16.0) * 5.3 + 0.5, Math.floor(z / 16.0) * 5.3 + 0.5) + 0.3));
            return y >= level && y < level + 2 ? Floors.SOLID : AIR;
        });
    }

    /** Hills with water between them up to one height, some of it running; here and there rock lies on that, goes down into it, or stands in it. */
    public static Drawn lakes(final int seed) {
        final Heights ground = hills(seed, 24, 26);
        final Noise n = new Noise(seed + 13);
        final int top = 78;
        return kept((x, y, z) -> {
            if (x < 0 || z < 0 || x >= WIDE || z >= WIDE) return Floors.SOLID;
            final int h = ground.at(x, z);
            if (y < h) return Floors.SOLID;
            if (h < top && n.at(x / 9.0 + 70, z / 9.0 + 70) > 0.66) { // a slab from three over the water to some way into it
                final int into = (int) (4 * n.at(x / 15.0 + 20, z / 15.0 + 20)) - 1;
                if (y >= top - into && y < top + 3) return Floors.SOLID;
            }
            if (h < top && n.corner(x, z) < 0.02 && y < top + 2) return Floors.SOLID;
            return y >= top ? AIR : n.at(x / 14.0 + 5, z / 14.0 + 5) < 0.3 ? Floors.STREAM : Floors.WATER;
        });
    }

    public static Drawn drawn(final Heights h) {
        return (x, y, z) -> x < 0 || z < 0 || x >= WIDE || z >= WIDE || y < h.at(x, z) ? Floors.SOLID : AIR;
    }

    /** A map of a land from 0 to so many blocks along each axis. Beyond it there is nothing. */
    public static Floors floors(final Drawn land, final int wide, final int high, final int deep) {
        final Floors out = new Floors(0, 0, 0, (wide + 15) / 16, (high + 15) / 16, (deep + 15) / 16);
        for (int cy = 0; cy < out.high; cy++) for (int cz = 0; cz < out.deep; cz++) for (int cx = 0; cx < out.wide; cx++) out.set(cx, cy, cz, cube(land, cx, cy, cz));
        return out;
    }

    /** One cube of a land. */
    public static Floors.Cube cube(final Drawn land, final int cx, final int cy, final int cz) {
        final Floors.Maker m = new Floors.Maker();
        boolean any = false;
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                for (int y = 0; y < 16; y++) {
                    final int what = land.at(cx * 16 + x, cy * 16 + y, cz * 16 + z);
                    if (what == AIR) continue;
                    final int[] p = part(what);
                    m.add(x, z, y * 16, y * 16 + p[4], what < POST ? what : Floors.SOLID, p[0], p[2], p[3], p[5]);
                    any = true;
                }
            }
        }
        return any ? m.done() : Floors.Cube.AIR;
    }

    /** The same map as {@link #floors(Drawn, int, int, int)} makes of heights, WIDE along x and z, made sooner. */
    public static Floors floors(final Heights h, final int high) {
        final int[] top = new int[WIDE * WIDE];
        for (int z = 0; z < WIDE; z++) for (int x = 0; x < WIDE; x++) top[z * WIDE + x] = h.at(x, z);
        return floors((x, y, z) -> y < top[z * WIDE + x] ? Floors.SOLID : AIR, WIDE, high, WIDE);
    }
}
