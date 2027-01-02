package dev.acemagex.dwindle.rules;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Light in a cube of cells, as the game spreads it through blocks: 15 where it begins, one less for each cell on the way. It comes in from
 * what is about the cube, straight down without growing weaker, and through the cubes beside it that are made of cells too. What it finds
 * are the levels that a real block would have there, for the cube and the one layer about it. Knows nothing of the game.
 */
public final class Flood {

    /** Cells to an edge of the cube. */
    public static final int SIDE = 16;
    public static final int MOST = 15;

    /** What a cell does to light: lets it through, takes it in and passes none on (a stair, a slab), or keeps it out. */
    public static final byte OPEN = 0;
    public static final byte ENDS = 1;
    public static final byte SOLID = 2;

    /** Cubes to an edge of what is looked at: the one asked about in the middle. */
    private static final int ABOUT = 3;
    /** And one layer more above, since the sky falls through a whole cube. */
    public static final int CUBES = ABOUT * ABOUT * (ABOUT + 1);
    /** The cube itself among them. */
    public static final int MIDDLE = cube(0, 0, 0);
    /** A whole block that no light goes through stands there. */
    public static final int SHUT = -1;

    /** What a torch in a hand loses with each cell: by LambDynamicLights' measure it reaches half as far as one that stands. */
    private static final double FADES = 15 / 7.75;

    /** The cube and a layer about it. */
    private static final int EDGE = SIDE + 2;

    /** Lamps above, sky below, four bits each. */
    private final byte[] light = new byte[EDGE * EDGE * EDGE];
    private final boolean[] solid = new boolean[EDGE * EDGE * EDGE];

    private Flood() {
    }

    /** A cell's place in an array: along x, then z, then up. */
    public static int index(final int x, final int y, final int z) {
        return (y * SIDE + z) * SIDE + x;
    }

    /** Where a cube beside the middle one is told of, each from -1 to 1, and up to 2. */
    public static int cube(final int x, final int y, final int z) {
        return ((y + 1) * ABOUT + z + 1) * ABOUT + x + 1;
    }

    /** What is known of the cubes, each by {@link #cube}. */
    public static final class Around {
        /** What each cell does to light; null for a cube that isn't made of cells. */
        final byte[][] cells = new byte[CUBES][];
        /** How strongly each cell shines by itself. */
        final byte[][] lamps = new byte[CUBES][];
        /** How strongly the lamps in it light the large world: what comes back of that is no light from there. */
        final int[] gives = new int[CUBES];
        final int[] sky = new int[CUBES];
        final int[] lamp = new int[CUBES];
        /** Lights in hands: cube, cell and how strong. */
        final List<int[]> torches = new ArrayList<>();

        /** A cube of cells. */
        public void cells(final int cube, final byte[] cells, final byte[] lamps, final int gives) {
            this.cells[cube] = cells;
            this.lamps[cube] = lamps;
            this.gives[cube] = gives;
        }

        /**
         * A cube that is whole.
         *
         * @param sky  how light it is there, or {@link #SHUT}
         * @param lamp the light of lamps there, or how strongly a solid one shines itself
         */
        public void whole(final int cube, final int sky, final int lamp) {
            this.sky[cube] = sky;
            this.lamp[cube] = lamp;
        }

        /** A light that somebody carries in a cube of cells. */
        public void torch(final int cube, final int cell, final int light) {
            torches.add(new int[] {cube, cell, light});
        }

        /** Nothing but the open sky about it. */
        public static Around open(final byte[] cells, final byte[] lamps) {
            final Around out = new Around();
            Arrays.fill(out.sky, MOST);
            out.cells(MIDDLE, cells, lamps, 0);
            return out;
        }

        /** Takes out of the lamps' light in each whole cube what the cells beside it gave. */
        private void lessItsOwn() {
            for (int c = 0; c < CUBES; c++) {
                for (int i = 0; i < ABOUT * ABOUT * ABOUT && lamp[c] > 0; i++) {
                    final int far = Math.abs(i % ABOUT - c % ABOUT) + Math.abs(i / ABOUT / ABOUT - c / ABOUT / ABOUT) + Math.abs(i / ABOUT % ABOUT - c / ABOUT % ABOUT);
                    if (lamp[c] <= gives[i] - far) lamp[c] = 0;
                }
            }
        }
    }

    public static Flood of(final Around around) {
        final Flood out = new Flood();
        around.lessItsOwn();
        final Space space = new Space(around);
        final byte[] sky = space.light(false);
        final byte[] lamps = space.light(true);
        for (final int[] t : around.torches) space.torch(t[0], t[1], t[2], lamps);
        for (int y = -1; y <= SIDE; y++) {
            for (int z = -1; z <= SIDE; z++) {
                for (int x = -1; x <= SIDE; x++) {
                    final int at = at(x, y, z);
                    final int here = space.place(x, y, z);
                    if (here >= 0) {
                        out.solid[at] = space.cells[here] == SOLID;
                        out.light[at] = (byte) (lamps[here] << 4 | sky[here]);
                        continue;
                    }
                    final int cx = Math.floorDiv(x, SIDE);
                    final int cy = Math.floorDiv(y, SIDE);
                    final int cz = Math.floorDiv(z, SIDE);
                    final int day = around.sky[cube(cx, cy, cz)];
                    out.solid[at] = day == SHUT;
                    if (day != SHUT) out.light[at] = (byte) (around.lamp[cube(cx, cy, cz)] << 4 | day);
                }
            }
        }
        return out;
    }

    private static int at(final int x, final int y, final int z) {
        return ((y + 1) * EDGE + z + 1) * EDGE + x + 1;
    }

    /** The light of the sky in a cell, 0 to 15; each from -1 to {@link #SIDE}. */
    public int sky(final int x, final int y, final int z) {
        return light[at(x, y, z)] & MOST;
    }

    /** The light of lamps there. */
    public int lamp(final int x, final int y, final int z) {
        return light[at(x, y, z)] >> 4 & MOST;
    }

    /** Whether something stands there that darkens the corners beside it. */
    public boolean solid(final int x, final int y, final int z) {
        return solid[at(x, y, z)];
    }

    /** Whether it is as light everywhere. */
    public boolean same(final Flood other) {
        return Arrays.equals(light, other.light) && Arrays.equals(solid, other.solid);
    }

    /** All the cells that light can come through, in one array: as few cubes of them as there are. */
    private static final class Space {
        private final Around around;
        /** The first cube along x, y and z, and how many cells there are. */
        private final int[] from = new int[3];
        private final int[] size = new int[3];
        private final byte[] cells;
        private byte[] light;
        private int[] next = new int[1024];
        private int first;
        private int last;

        Space(final Around around) {
            this.around = around;
            final int[] to = new int[3];
            for (int i = 0; i < ABOUT * ABOUT * ABOUT; i++) {
                if (around.cells[i] == null) continue;
                final int[] c = {i % ABOUT - 1, i / ABOUT / ABOUT - 1, i / ABOUT % ABOUT - 1};
                for (int a = 0; a < 3; a++) {
                    from[a] = Math.min(from[a], c[a]);
                    to[a] = Math.max(to[a], c[a]);
                }
            }
            for (int a = 0; a < 3; a++) size[a] = (to[a] - from[a] + 1) * SIDE;
            cells = new byte[size[0] * size[1] * size[2]];
            // no light goes through a whole cube from here: what the large world has comes in at the sides
            Arrays.fill(cells, SOLID);
            each((cx, cy, cz) -> copy(around.cells[cube(cx, cy, cz)], cells, cx, cy, cz));
        }

        private interface Cube {
            void at(int x, int y, int z);
        }

        private void each(final Cube what) {
            for (int y = from[1]; y < from[1] + size[1] / SIDE; y++) {
                for (int z = from[2]; z < from[2] + size[2] / SIDE; z++) {
                    for (int x = from[0]; x < from[0] + size[0] / SIDE; x++) if (around.cells[cube(x, y, z)] != null) what.at(x, y, z);
                }
            }
        }

        private void copy(final byte[] one, final byte[] all, final int cx, final int cy, final int cz) {
            for (int y = 0; y < SIDE; y++) for (int z = 0; z < SIDE; z++) System.arraycopy(one, index(0, y, z), all, inside(cx * SIDE, cy * SIDE + y, cz * SIDE + z), SIDE);
        }

        private int inside(final int x, final int y, final int z) {
            return ((y - from[1] * SIDE) * size[2] + z - from[2] * SIDE) * size[0] + x - from[0] * SIDE;
        }

        /** Where a cell is, counted from the middle cube; less than 0 if no cells are there. */
        int place(final int x, final int y, final int z) {
            final int cx = Math.floorDiv(x, SIDE);
            final int cy = Math.floorDiv(y, SIDE);
            final int cz = Math.floorDiv(z, SIDE);
            return around.cells[cube(cx, cy, cz)] == null ? -1 : inside(x, y, z);
        }

        byte[] light(final boolean lamps) {
            light = new byte[cells.length];
            first = last = 0;
            final byte[] shine = lamps ? new byte[cells.length] : null;
            if (lamps) {
                each((cx, cy, cz) -> copy(around.lamps[cube(cx, cy, cz)], shine, cx, cy, cz));
                for (int i = 0; i < shine.length; i++) if (shine[i] > 0) put(i, shine[i]);
            }
            each((cx, cy, cz) -> {
                comesIn(cx, cy, cz, 0, 1, 0, lamps);
                comesIn(cx, cy, cz, 0, -1, 0, lamps);
                comesIn(cx, cy, cz, 1, 0, 0, lamps);
                comesIn(cx, cy, cz, -1, 0, 0, lamps);
                comesIn(cx, cy, cz, 0, 0, 1, lamps);
                comesIn(cx, cy, cz, 0, 0, -1, lamps);
            });
            spread(shine);
            return light;
        }

        /** What the large world has beside one side of a cube. From farther off than the cubes that are known none would reach the middle one. */
        private void comesIn(final int cx, final int cy, final int cz, final int dx, final int dy, final int dz, final boolean lamps) {
            final int x = cx + dx;
            final int y = cy + dy;
            final int z = cz + dz;
            if (Math.abs(x) > 1 || Math.abs(z) > 1 || y < -1 || around.cells[cube(x, y, z)] != null) return;
            final int level = lamps ? around.lamp[cube(x, y, z)] : around.sky[cube(x, y, z)];
            for (int a = 0; a < SIDE && level > 0; a++) {
                for (int b = 0; b < SIDE; b++) {
                    if (dy > 0) {
                        falls(inside(cx * SIDE + a, cy * SIDE + SIDE - 1, cz * SIDE + b), level);
                        continue;
                    }
                    final int i = dy < 0 ? inside(cx * SIDE + a, cy * SIDE, cz * SIDE + b)
                            : dx != 0 ? inside(cx * SIDE + (dx > 0 ? SIDE - 1 : 0), cy * SIDE + a, cz * SIDE + b)
                            : inside(cx * SIDE + a, cy * SIDE + b, cz * SIDE + (dz > 0 ? SIDE - 1 : 0));
                    reach(i, level - 1);
                }
            }
        }

        /** Straight down it grows no weaker, through as many cubes as lie there. */
        private void falls(final int from, final int level) {
            for (int i = from; i >= 0 && cells[i] != SOLID; i -= size[0] * size[2]) {
                reach(i, level);
                if (cells[i] == ENDS) return;
            }
        }

        /** As far as it gets by the open ways, and by the straight way as strong. */
        void torch(final int cube, final int cell, final int level, final byte[] lamps) {
            final int x = cell % SIDE + (cube % ABOUT - 1 - from[0]) * SIDE;
            final int z = cell / SIDE % SIDE + (cube / ABOUT % ABOUT - 1 - from[2]) * SIDE;
            final int y = cell / SIDE / SIDE + (cube / ABOUT / ABOUT - 1 - from[1]) * SIDE;
            light = new byte[cells.length];
            first = last = 0;
            final byte[] shine = new byte[cells.length];
            final int at = (y * size[2] + z) * size[0] + x;
            shine[at] = (byte) level;
            put(at, level);
            spread(shine);
            for (int i = 0; i < light.length; i++) {
                if (light[i] == 0) continue;
                final double far = Math.sqrt(square(i % size[0] - x) + square(i / size[0] % size[2] - z) + square(i / size[0] / size[2] - y));
                lamps[i] = (byte) Math.max(lamps[i], Math.round(level - FADES * far));
            }
        }

        private static double square(final int n) {
            return (double) n * n;
        }

        private void spread(final byte[] shine) {
            final int up = size[0] * size[2];
            while (first < last) {
                final int i = next[first++];
                final int weaker = light[i] - 1;
                // a lamp shines out of its own block, however solid
                if (weaker <= 0 || cells[i] != OPEN && (shine == null || shine[i] == 0)) continue;
                final int x = i % size[0];
                final int z = i / size[0] % size[2];
                if (x > 0) reach(i - 1, weaker);
                if (x < size[0] - 1) reach(i + 1, weaker);
                if (z > 0) reach(i - size[0], weaker);
                if (z < size[2] - 1) reach(i + size[0], weaker);
                if (i >= up) reach(i - up, weaker);
                if (i < cells.length - up) reach(i + up, weaker);
            }
        }

        private void reach(final int i, final int with) {
            if (cells[i] != SOLID && light[i] < with) put(i, with);
        }

        /** Cells still to spread from go first in first out: so each is nearly always reached by its strongest light at once. */
        private void put(final int i, final int with) {
            light[i] = (byte) with;
            if (last == next.length) {
                if (first > next.length / 2) {
                    System.arraycopy(next, first, next, 0, last - first);
                    last -= first;
                    first = 0;
                } else {
                    next = Arrays.copyOf(next, next.length * 2);
                }
            }
            next[last++] = i;
        }
    }
}
