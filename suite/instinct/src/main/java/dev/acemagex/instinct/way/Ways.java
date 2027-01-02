package dev.acemagex.instinct.way;

/** The common ways of going. Each is built from its limits, in blocks, and what it takes, in ticks. */
public final class Ways {
    private Ways() {
    }

    /** Over dry ground, a stride up or down at each step. */
    static final class Walk extends Way {
        Walk() {
            super("walk", true, false);
        }

        @Override
        boolean wet() {
            return true;
        }

        @Override
        protected void look(final Here here) {
            for (int d = 0; d < 8; d++) {
                if (here.shut[d] || here.wet[d] > 0 || here.swims[d] || here.over[d] - here.to[d] > here.going.step) continue;
                here.go(d, Here.far(d) / here.going.speed(here.room[d], false, false));
            }
        }
    }

    /** Through water no deeper than {@code deep}, at a share of its pace. */
    static final class Wade extends Way {
        final double deep;
        final double share;

        Wade(final double deep, final double share) {
            super("wade", true, false);
            this.deep = deep;
            this.share = share;
        }

        @Override
        boolean wet() {
            return true;
        }

        @Override
        protected void look(final Here here) {
            for (int d = 0; d < 8; d++) {
                if (here.shut[d] || here.wet[d] == 0 || here.swims[d] || here.over[d] - here.to[d] > here.going.step || here.sinks(d)) continue;
                here.go(d, Here.far(d) / here.going.speed(here.room[d], false, true));
            }
        }
    }

    /** Over water deeper than it wades, at the surface: that is a floor to it, so this goes as walking does. It comes onto ground a stride higher by heaving itself up. */
    static final class Swim extends Way {
        /** Blocks that it heaves itself up in a tick, at a bank. A placeholder. */
        static final double HEAVES = 0.17;

        Swim() {
            super("swim", true, false);
        }

        @Override
        boolean wet() {
            return true;
        }

        @Override
        protected void look(final Here here) {
            for (int d = 0; d < 8; d++) {
                if (here.shut[d] || !here.swims[d] || here.over[d] - here.to[d] > here.going.step || here.sinks(d)) continue;
                here.go(d, Here.far(d) / here.going.speed(here.room[d], false, Going.AFLOAT));
            }
        }
    }

    /**
     * Under water: to every side, up and down, a block at a time. From the surface it goes under only for a goal that lies there, or where
     * the surface is cut short and the water goes on beneath that. Its legs are straight lines through the water, which may slant.
     */
    static final class Under extends Way {
        Under() {
            super("under", false, false);
        }

        /** Whether a height where such a way goes is under water: those are whole blocks, and where the body floats is none. */
        static boolean sunken(final int y) {
            return (y & Floors.BLOCK - 1) == 0;
        }

        @Override
        boolean wet() {
            return true;
        }

        @Override
        protected void look(final Here here) {
            here.dips();
        }
    }

    /** Off an edge deeper than a stride, falling free. For one that goes along the bottom of deep water, or swims, only the air counts, and not how far it sinks. */
    static final class Drop extends Way {
        final int most;

        Drop(final double most) {
            super("drop", false, false);
            this.most = Going.units(most);
        }

        @Override
        boolean wet() {
            return true;
        }

        @Override
        protected void look(final Here here) {
            for (int d = 0; d < 8; d++) {
                if (here.shut[d]) continue;
                final int deep = here.over[d] - here.to[d];
                if (deep <= here.going.step || here.falls(d) > most || here.sinks(d)) continue;
                here.go(d, Here.far(d) / here.going.speed(here.room[d], false, false) + falls((here.swims[d] ? here.falls(d) : deep) / 16.0));
            }
        }
    }

    /**
     * Up a ledge straight ahead, too high for a stride and no higher than {@code most}: it jumps as it goes, as the game's common
     * creatures do. In water deeper than it wades it rises to where that ends, so a bank as high as the water holds nobody. One whose
     * {@code most} is no more than its stride does only that. One that swims heaves itself up a bank from where it floats.
     */
    static final class Jump extends Way {
        /** Ticks that one takes beside those in which it would have gone as far over the ground, and blocks that it rises in water in a tick. Placeholders. */
        private static final double TAKES = 2;
        private static final double RISES = 0.17;
        final int most;

        Jump(final double most) {
            super("jump", false, false);
            this.most = high(most);
        }

        /** Blocks to sixteenths, rounded down: a little less than that it can do. */
        static int high(final double blocks) {
            return (int) Math.floor(blocks * Floors.BLOCK + 1e-6);
        }

        @Override
        boolean wet() {
            return true;
        }

        @Override
        protected void look(final Here here) {
            if (here.dived || !here.sunk && !here.floats && most <= here.going.step || !here.cut()) return;
            final int up = here.floats ? here.going.out : here.sunk ? Math.max(most, here.surface() - here.y) : most;
            for (int d = 0; d < 8; d += 2) {
                if (!here.cut(d)) continue;
                final int px = here.x + Here.DX[d];
                final int pz = here.z + Here.DZ[d];
                final int ground = here.ground(px, pz, here.y + up, up);
                if (ground == Here.NOWHERE || ground - here.y <= here.going.step) continue;
                // onto it with its whole box, and nothing above it on the way up
                if (!here.clear(px, pz, ground, here.going.tall) || !here.open(ground + here.going.tall)) continue;
                final double ticks = 1 / here.going.speed + (here.floats ? (ground - here.y) / 16.0 / Swim.HEAVES : here.sunk ? (ground - here.y) / 16.0 / RISES : TAKES);
                here.offer(px, ground, pz, here.sunk ? ticks * here.going.deep : ticks);
            }
        }
    }

    /** Blocks that the game lifts one who jumps so hard, in blocks a tick, where all falls faster by so much each tick. */
    public static double jumps(final double hard, final double gravity) {
        double high = 0;
        double by = hard;
        for (int i = 0; i < 100 && by > 0; i++) {
            high += by;
            by = (by - gravity) * 0.98;
        }
        return high;
    }

    /** Ticks that the game takes to let something fall so many blocks. */
    public static double falls(final double blocks) {
        return Math.sqrt(Math.max(0, blocks) / 0.04);
    }

    /** Lets itself down a ledge straight ahead, too deep to step off and no deeper than {@code most}. */
    public static final class Down extends Way {
        private final int most;
        private final double ticks;

        public Down(final double most, final double ticks) {
            super("down", false, false);
            this.most = Going.units(most);
            this.ticks = ticks;
        }

        @Override
        protected void look(final Here here) {
            for (int d = 0; d < 8; d += 2) {
                if (!here.cut(d)) continue;
                final int px = here.x + Here.DX[d] * here.cells;
                final int pz = here.z + Here.DZ[d] * here.cells;
                final int ground = here.ground(px, pz, here.y, most);
                if (ground == Here.NOWHERE || here.y - ground <= here.going.step || !here.clear(px, pz, here.y, here.going.low) || here.leaves(here.middle(here.x), here.middle(here.z), here.middle(px), here.y, here.middle(pz))) continue;
                here.offer(px, ground, pz, ticks);
            }
        }
    }

    /**
     * Pulls itself up a ledge straight ahead, too high for a stride and no higher than {@code up}. Whoever plays it may ask for more:
     * {@code level} blocks along the edge and as many inwards that lie level, and level ground under it as it begins; and ledges that
     * are a whole number of blocks high, but for {@code whole}.
     */
    public static final class Climb extends Way {
        final int up;
        private final double ticks;
        private final int high;
        private final int level;
        private final double whole;

        public Climb(final double up, final double ticks) {
            this(up, ticks, 0, 0, 1);
        }

        /** @param high the height of its box on the way, 0 for its lowest; @param level 0 for whatever it can stand on; @param whole 1 for any height */
        public Climb(final double up, final double ticks, final double high, final int level, final double whole) {
            super("climb", false, false);
            this.up = Going.units(up + (whole < 1 ? whole : 0));
            this.ticks = ticks;
            this.high = Going.units(high);
            this.level = level;
            this.whole = whole;
        }

        @Override
        protected void look(final Here here) {
            for (int d = 0; d < 8; d += 2) {
                if (!here.cut(d)) continue;
                final int px = here.x + Here.DX[d] * here.cells;
                final int pz = here.z + Here.DZ[d] * here.cells;
                final int ground = here.ground(px, pz, here.y + up, up);
                if (ground == Here.NOWHERE || ground - here.y <= here.going.step) continue;
                final double rise = (ground - here.y) / 16.0;
                if (Math.abs(rise - Math.rint(rise)) > whole) continue;
                // over the edge with its whole box, and nothing above it on the way up
                final int tall = Math.max(high, here.going.low);
                if (!here.clear(px, pz, ground, tall) || !here.open(ground + tall)) continue;
                if (level > 0 && !here.ledge(d, level, ground, tall)) continue;
                here.offer(px, ground, pz, ticks);
            }
        }
    }

    /** What a leap takes, in ticks. */
    public interface Price {
        /** @param far blocks over the ground; @param up blocks it ends higher, less than 0 for lower */
        double ticks(double far, double up);
    }

    /**
     * Through the air along an arc, from where it can run up to where it can stand: longer than {@code near}, no longer than
     * {@code far}, no more than {@code up} higher or {@code down} lower. {@code run} blocks behind it must be clear to run up,
     * and its arc for a box {@code high} blocks high. Whoever plays it may ask for more: where it comes down the ground must lie level
     * for {@code level} blocks across, and the last {@code on} blocks it is carried on over level ground.
     * Up a ledge that it does not climb it begins some blocks before that, where the arc comes over the edge.
     */
    public static final class Leap extends Way {
        /** How much higher than the higher end the arc rises, in blocks. */
        private static final double RISE = 2;
        /** Where it begins, so much round its middle must be level, in blocks. */
        private static final double STANDS = 0.5;
        /** Before a ledge it begins where the arc comes over the edge, or so many blocks farther back. */
        private static final int BACK = 2;
        /** Who asks for level ground flies with so much room to every side. */
        private static final double ROOM = 0.1;
        private static final int ABOUT = 16;
        private static final int LENGTHS = 4;
        private final int up;
        private final int down;
        private final double run;
        private final double begins;
        private final int high;
        private final double on;
        private final double level;
        private final Price price;
        /** Sixteen ways about, four lengths each: where to, and how far; 0 for a length that came before. */
        private final int[] dx = new int[ABOUT * LENGTHS];
        private final int[] dz = new int[ABOUT * LENGTHS];
        private final double[] gap = new double[ABOUT * LENGTHS];

        public Leap(final double near, final double far, final double up, final double down, final double run, final double high, final Price price) {
            this(near, far, up, down, run, 0, high, price);
        }

        /** @param begins so many blocks before the edge it stands as it begins, no more than {@code run}; 0 for right at the edge */
        public Leap(final double near, final double far, final double up, final double down, final double run, final double begins, final double high, final Price price) {
            this(near, far, up, down, run, begins, high, 0, 0, price);
        }

        /** @param on blocks of it that it is carried on past where it comes down; @param level blocks across that lie level there, and half a block round it as it begins; 0 for whatever it can stand on */
        public Leap(final double near, final double far, final double up, final double down, final double run, final double begins, final double high, final double on, final double level, final Price price) {
            super("leap", false, true);
            this.on = on;
            this.level = level;
            this.begins = begins;
            this.up = Going.units(up);
            this.down = Going.units(down);
            this.run = run;
            this.high = Going.units(high);
            this.price = price;
            int before = -1;
            for (int k = 0; k < LENGTHS; k++) {
                final int length = (int) Math.floor(near + 1 + (far - near - 1) * k / (LENGTHS - 1) + 1e-9);
                for (int a = 0; a < ABOUT; a++) {
                    final int i = a * LENGTHS + k;
                    final double ax = Math.cos(a * 2 * Math.PI / ABOUT) * length;
                    final double az = Math.sin(a * 2 * Math.PI / ABOUT) * length;
                    dx[i] = (int) Math.floor(ax + 0.5);
                    dz[i] = (int) Math.floor(az + 0.5);
                    if (Math.hypot(dx[i], dz[i]) > far + 1e-9) { // the nearest place there is too far: the one before it
                        dx[i] = (int) ax;
                        dz[i] = (int) az;
                    }
                    gap[i] = length == before || Math.hypot(dx[i], dz[i]) <= near ? 0 : Math.hypot(dx[i], dz[i]);
                }
                before = length;
            }
        }

        @Override
        protected void look(final Here here) {
            if (here.sunk) return; // nobody leaps from the bottom of a lake
            int asked = -1;
            int rise = 0;
            for (int a = 0; a < ABOUT; a++) {
                if (!here.cut(a / 2) && !here.cut((a + 1) / 2 % 8)) continue; // only over what cuts it short
                int runs = (here.first || run <= 0) && level <= 0 ? 1 : 0; // 0 while not looked at, 1 yes, -1 no
                for (int i = a * LENGTHS; i < (a + 1) * LENGTHS && runs >= 0; i++) {
                    if (gap[i] == 0) continue;
                    final int px = here.x + dx[i];
                    final int pz = here.z + dz[i];
                    if (!here.nearer(px, pz)) continue; // never away from where it is going
                    int limit = here.y + up;
                    for (int tries = 0; tries < 3 && limit >= here.y - down && runs >= 0; tries++) { // one ground may lie under another
                        final int ground = here.ground(px, pz, limit, limit - (here.y - down));
                        limit = here.below();
                        if (ground == Here.NOWHERE) continue;
                        final double ticks = price.ticks(gap[i], (ground - here.y) / 16.0);
                        if (!here.sooner(px, ground, pz, ticks)) continue;
                        if (runs == 0) runs = runs(here, here.x, here.z, dx[i] / gap[i], dz[i] / gap[i]) ? 1 : -1;
                        if (runs > 0 && arc(here, here.x, here.z, px, pz, ground, gap[i])) here.offer(px, ground, pz, ticks);
                    }
                }
                final int d = here.cut(a / 2) ? a / 2 : (a + 1) / 2 % 8;
                if (d != asked) rise = here.rises(asked = d, up);
                for (int i = a * LENGTHS; i < (a + 1) * LENGTHS && rise > 0; i++) if (gap[i] > 0) upFrom(here, i, rise);
            }
        }

        /** From before the ledge that cuts it short here, over places it came by. */
        private void upFrom(final Here here, final int i, final int rise) {
            final double ux = dx[i] / gap[i];
            final double uz = dz[i] / gap[i];
            // so far along the arc to a landing as high as the ledge it is over that
            final double lift = 2 * rise + 4 * RISE * 16;
            final double over = (rise + lift - Math.sqrt((rise + lift) * (rise + lift) - 4 * lift * rise)) / (2 * lift);
            final int least = (int) Math.ceil(Math.max(0, gap[i] - on) * over + ROOM);
            for (int b = least; b < least + BACK; b++) {
                final int sx = here.x - (int) Math.round(ux * b);
                final int sz = here.z - (int) Math.round(uz * b);
                final int px = sx + dx[i];
                final int pz = sz + dz[i];
                final int from = here.cameBy(sx, sz);
                if (from < 0 || !here.nearer(px, pz)) continue;
                final int ground = here.ground(px, pz, here.y + up, up - rise / 2);
                if (ground == Here.NOWHERE) continue;
                final double ticks = price.ticks(gap[i], (ground - here.y) / 16.0);
                if (!here.sooner(from, px, ground, pz, ticks) || !runs(here, sx, sz, ux, uz) || !arc(here, sx, sz, px, pz, ground, gap[i])) continue;
                here.offer(from, px, ground, pz, ticks);
                return;
            }
        }

        @Override
        double begins() {
            return begins;
        }

        /** Whether it can run up to a place as high as here along (ux, uz); where level ground is asked for, from such ground and over nothing that sticks out of it. */
        private boolean runs(final Here here, final int x, final int z, final double ux, final double uz) {
            if (level > 0) {
                final double mx = here.middle(x);
                final double mz = here.middle(z);
                if (!here.level(mx - ux * begins, mz - uz * begins, STANDS, here.y, high)) return false;
                for (double s = begins; s > 0; s -= 0.5) if (!here.free(mx - ux * s, mz - uz * s, here.y, high)) return false;
            }
            return here.first || run <= 0 || here.runUp(x, z, ux, uz, run);
        }

        private boolean arc(final Here here, final int x, final int z, final int px, final int pz, final int ground, final double whole) {
            final double far = Math.max(0, whole - on); // through the air, and from there on over the ground
            final double share = far / whole;
            final double x0 = here.middle(x);
            final double z0 = here.middle(z);
            final double y0 = here.y;
            final double lift = 4 * (Math.max(y0, ground) + RISE * 16 - (y0 + ground) / 2);
            final int n = (int) Math.ceil(far * 2);
            final double wide = here.body.wide / 2;
            double wasX = x0;
            double wasZ = z0;
            for (int i = level > 0 ? 0 : 1; i < n; i++) {
                final double s = (double) i / n;
                final int height = (int) Math.floor(y0 + (ground - y0) * s + lift * s * (1 - s) + 0.2);
                final double mx = x0 + (px - x) * share * s;
                final double mz = z0 + (pz - z) * share * s;
                if (!(level > 0 ? here.free(mx, mz, wide + ROOM, height, high) : here.free(mx, mz, height, high)) || here.leaves(wasX, wasZ, mx, height, mz)) return false;
                wasX = mx;
                wasZ = mz;
            }
            if (on <= 0 && level <= 0) return true;
            for (double s = far; ; s = Math.min(whole, s + 0.5)) {
                final double mx = x0 + (px - x) * s / whole;
                final double mz = z0 + (pz - z) * s / whole;
                if (!here.level(mx, mz, s == far ? Math.max(wide, level / 2) : wide, ground, high) || here.leaves(wasX, wasZ, mx, ground, mz)) return false;
                if (s >= whole) return true;
                wasX = mx;
                wasZ = mz;
            }
        }
    }
}
