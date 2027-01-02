package dev.acemagex.instinct.way;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Looks for a way from one place to another over a map of floors: eight ways about from place to place, every way of going priced
 * in ticks, then pulled straight. It does so many places at a time and no more ({@link #work}), so it can go on tick after tick,
 * and the best route so far is at hand meanwhile. It never reads the world: a cube of the map that is missing it asks for.
 */
public final class Search extends Looker {
    /** How a piece of work ended. */
    public enum Now {
        /** It used up its places, and goes on in the next call. */
        LOOKS,
        /** A cube is missing: give {@link #wants} to the map, or {@link Floors.Cube#GONE}, and call again. */
        WANTS,
        /** It is done: {@link #route}. */
        DONE
    }

    /**
     * What is asked.
     *
     * @param near how close is there, in blocks over the ground; it must also come within {@link #LEVEL} blocks above or below
     * @param ways the ways it may go now; null for all its body has
     * @param pace the fastest pace it may go now; null for its fastest
     * @param most places it may look at in all
     * @param precision from 1, the best way there is, to 0, soon any that will do: the less, the more it makes straight for its goal
     * @param area the land it keeps to, some way inside its edge; null for one that goes anywhere
     */
    public record Ask(double x0, double y0, double z0, double x1, double y1, double z1, double near, Set<String> ways, String pace, int most, double precision, Area area, double air, boolean up) {
        public Ask(final double x0, final double y0, final double z0, final double x1, final double y1, final double z1, final double near, final Set<String> ways, final String pace, final int most, final double precision, final Area area) {
            this(x0, y0, z0, x1, y1, z1, near, ways, pace, most, precision, area, Double.MAX_VALUE, false);
        }

        public Ask(final double x0, final double y0, final double z0, final double x1, final double y1, final double z1) {
            this(x0, y0, z0, x1, y1, z1, 0.75, null, null, 20000);
        }

        public Ask(final double x0, final double y0, final double z0, final double x1, final double y1, final double z1, final double near, final Set<String> ways, final String pace, final int most) {
            this(x0, y0, z0, x1, y1, z1, near, ways, pace, most, 1);
        }

        public Ask(final double x0, final double y0, final double z0, final double x1, final double y1, final double z1, final double near, final Set<String> ways, final String pace, final int most, final double precision) {
            this(x0, y0, z0, x1, y1, z1, near, ways, pace, most, precision, null);
        }

        /** The same for one that keeps to an area. */
        public Ask in(final Area land) {
            return new Ask(x0, y0, z0, x1, y1, z1, near, ways, pace, most, precision, land, air, up);
        }

        /** The same for one that is under water, and may stay there for so many ticks yet. */
        public Ask with(final double left) {
            return new Ask(x0, y0, z0, x1, y1, z1, near, ways, pace, most, precision, area, left, up);
        }

        /** For one that is under water, and wants nothing but air, for which it has so many ticks: the nearest place where it has its head out. */
        public Ask forAir(final double left) {
            return new Ask(x0, y0, z0, x0, y0, z0, 0, ways, pace, most, precision, null, left, true);
        }

        /** The same at another pace. */
        Ask at(final String other) {
            return new Ask(x0, y0, z0, x1, y1, z1, near, ways, other, most, precision, area, air, up);
        }

        /** The same as a body asks for it: with its precision, and as many places as it looks at. */
        public Ask as(final Body body) {
            return new Ask(x0, y0, z0, x1, y1, z1, near, ways, pace, body.search, body.precision, area, air, up);
        }
    }

    /** It is there within so many blocks above or below. */
    public static final double LEVEL = 2;
    /** How much longer than the straight line the cheap ways must be before the dear ones are looked for. With 1.25 a gorge takes a Leshy less than half the time, and fences a quarter more. */
    private static final double FAR_ROUND = 1.5;
    /** A share of a tick for each block off the straight line, so that of two ways as long the straighter comes first. */
    private static final double ASIDE = 0.001;
    /** Steps of the way so far that a route is given of while it is still looked for: as far as a follower looks ahead. With 24 it costs four times as much. */
    private static final int SO_FAR = 12;
    /** How much more what is left to go weighs than what it cost to come there, with no precision at all: 1 more at the half of it. */
    private static final double HASTE = 2;
    /** No straight line there is tried that is longer than so many blocks. */
    private static final double LONGEST = 64;
    /** Of a goal outside the land it keeps to it comes to within so many blocks of the nearest that this allows. */
    private static final double AS_NEAR = 1.5;
    /** Beside the edge of that land a step costs so many times as much: it goes there only where every other way is far longer, or none. A placeholder. */
    private static final double BESIDE = 8;
    /** So long it goes through water deeper than it wades to get out of it, as that counts, or as long as the nearest way out takes: half of what a breath lasts. A placeholder. */
    private static final double BEARS = 150 * Sweep.SINKS;
    /** Coming out of that it would rather stand on dry land than in water that is less deep, however far that is. */
    private static final double WET = 1e6;
    /** So many columns read count as a place looked at, whatever they were read for: that is what costs. */
    private static final int READ = 32;
    /** A place is one number: nine bits each for x and z, thirteen for the height in sixteenths. */
    static final int BITS = 9;
    static final int ALONG = (1 << BITS) - 1;
    /** Of what is known already it looks through so many places in one piece of work, and so many of them cost as much as a column read. */
    private static final int PART = 512;
    private static final int LIGHT = 4;
    /** Goals so many blocks apart count as the same: a pack that hunts one player asks a little one after the other. A placeholder. */
    private static final int SAME = 8;

    private enum Stage {
        BEGIN, SEEK, PULL, DONE
    }

    private final Floors land;
    private final Going going;
    private final Ask ask;
    private final Sweep sweep;
    private final Here here;
    private Stage stage = Stage.BEGIN;
    private Route.Why why = Route.Why.LOOKING;
    private Straight pull;
    private Route route;

    // the places, each a number: where it is, what it cost to come there, what is left at the least, from which place and by which way
    private int count;
    private int[] at = new int[512];
    private float[] cost = new float[512];
    private float[] rest = new float[512];
    /** The ticks of the step or move that led there, without what was added for turns and the like. */
    private float[] took = new float[512];
    private int[] prev = new int[512];
    private byte[] by = new byte[512];
    private byte[] mark = new byte[512];
    /** How long it has been under water there, as that counts, and elsewhere less than 0 if the last dive on the way there was an {@link #OTHER} one; null for one that never dives. */
    private float[] spent;
    /** What of a place's number, past where it lies, is its height. */
    private int heights;
    private int[] table = new int[1024];
    /** What was done at a place: looked at, found to be where walking is cut short, looked at for the dear ways; and whether every limb held there. */
    private static final int SEEN = 1;
    private static final int CUT = 2;
    private static final int SEEN_FAR = 4;
    static final int FIRM = 8;
    /** What its land says of a place, which is asked once for each: whether it is inside the edge, whether its surface lets it be there, and whether it is that far inside that a way may end there. */
    private static final int NEAR = 16;
    private static final int WELL = 32;
    private static final int ABOVE = 64;
    /** It is under water there, as one that swims. */
    static final int DIVED = 128;
    /**
     * Set in the number of a place under water on every other dive of a way. Somebody who came up for air and dives again comes later to
     * where the dive before came too, and may go on from there when that one had no breath left: so it is another place to it.
     */
    private static final int OTHER = 1 << 31;
    private static final int HIGHEST = OTHER >>> 2 * BITS;
    private static final int ALL = NEAR | WELL | ABOVE;
    private int asked;
    private int answer;

    // those still to be looked at, the most hopeful first
    private float[] hope = new float[512];
    private int[] open = new int[512];
    private int waiting;

    private int kx;
    private int ky;
    private int kz;
    private int first = -1;
    private int best = -1;
    private int last;
    private double bestOff = Double.MAX_VALUE;
    private int looked;
    /** Where it notes what it looks at, for somebody who looks on; null where nobody does. Nothing here reads it. */
    private Trace trace;
    /** Whether the dear ways are looked for by now, and the ticks from which they are. */
    private boolean far;
    private final double farFrom;
    /** What is left to go weighs so much. */
    private final float haste;
    /** How close is there: what was asked, but no less than the way from the goal to the place nearest to it. */
    private final double near;
    private boolean ended;
    private boolean unloaded;
    /** The land it never leaves, or null, and the part of that it keeps to; and whether no place of that part would do. */
    private final Area edge;
    private final Area area;
    private final boolean none;
    /** Whether it begins inside: from outside it may go where one inside may not, so what those know says nothing to it, nor what it learns to them. */
    private final boolean among;
    /** Places it looks at in all: fewer than it was asked for once it is as near as its land lets it come. */
    private int most;
    /** All the places it can come to, as another found, while it looks through them for one that is near enough: how far it is, and the one that lies nearest to its goal. */
    private Reach known;
    /** The last it was told of: the same again is no news, and with something learnt in every tick it would do nothing but look through it. */
    private Reach told;
    private int through;
    private int nearest;
    private double nearestOff;
    /** The land on which one was: whether a way leads there is another matter, for one that fell into a pit of that land, say. */
    private Reach on;
    /** Whether none was, so that it goes to that nearest one; and why no way led on, as the other knew. */
    private boolean aims;
    private Route.Why knew;
    /** Where it goes to: its goal, or that place. */
    private double aimX;
    private double aimY;
    private double aimZ;
    private double aimNear;
    /** The height at which it begins: that of the body, or right over it that of the surface, where one that swims goes straight up to that first. */
    private double beginsAt;
    /** For one that swims under water: whether its goal lies there, once that is settled, and how high the water goes over that, as its body floats; and whether it begins there itself. */
    private boolean settled;
    private boolean sunken;
    private int gulf;
    private boolean dived;
    /** How much of its breath is gone by then, as that counts. Less than 0 for more than one dive takes: to come to air it may use up all it has. */
    private final double gone;
    /** Whether it found all the places it can come to, and none that is near enough; and what had changed on the map as it began. */
    private boolean whole;
    private final int changes;
    private final int unread;

    public Search(final Floors land, final Body body, final Ask ask) {
        this.land = land;
        changes = land.changes;
        this.ask = ask;
        going = new Going(body, ask.ways(), ask.pace(), ask.area());
        sweep = new Sweep(land, going);
        edge = going.edge;
        sweep.inside = edge != null && edge.near(ask.x0(), ask.y0(), ask.z0());
        among = edge == null || edge.holds(ask.x0(), ask.y0(), ask.z0());
        area = going.area;
        unread = edge == null ? 0 : edge.unread();
        here = new Here(this, sweep);
        if (going.dips != null) spent = new float[512];
        gone = going.dips == null || ask.air() == Double.MAX_VALUE || !ask.up() && ask.air() >= body.swim.under() ? 0 : going.breath - ask.air() * going.dipsFor;
        corner();
        beginsAt = ask.y0();
        far = body.always;
        haste = (float) (1 + HASTE * (1 - ask.precision()));
        final double off = here.middle(0);
        near = Math.max(ask.near(), Math.hypot(Math.round(ask.x1() - off) + off - ask.x1(), Math.round(ask.z1() - off) + off - ask.z1()) + 1e-6);
        none = area != null && none(off);
        most = ask.most();
        aimX = ask.x1();
        aimY = ask.y1();
        aimZ = ask.z1();
        aimNear = near;
        farFrom = FAR_ROUND * Math.max(0, Math.hypot(ask.x1() - ask.x0(), ask.z1() - ask.z0()) - near) / going.speed;
        Arrays.fill(table, -1);
    }

    /** Places are counted from the map's corner. */
    private void corner() {
        kx = land.x0 * 16;
        ky = land.y0 * Floors.CUBE;
        kz = land.z0 * 16;
        asked = -1;
        heights = spent != null && land.high * Floors.CUBE <= HIGHEST ? HIGHEST - 1 : -1; // in a map higher than that it dives as if it did so once
    }

    /** Whether no place of the land it keeps to is near enough to the goal, whatever stands there. */
    private boolean none(final double off) {
        final double up = Math.signum(ask.y1() - area.y()) * Math.max(0, Math.abs(ask.y1() - area.y()) - LEVEL); // of the heights that would do the best
        final double beyond = Math.hypot(Math.max(0, Math.hypot(ask.x1() - area.x(), ask.z1() - area.z()) - near), up) - area.radius();
        if (beyond > 0) return true;
        if (beyond < -Math.sqrt(2) && area.land() == null) return false; // so much of the two circles is common to both that a place lies in it
        for (int px = (int) Math.ceil(ask.x1() - near - off); px + off <= ask.x1() + near; px++) {
            for (int pz = (int) Math.ceil(ask.z1() - near - off); pz + off <= ask.z1() + near; pz++) {
                if (Math.hypot(px + off - ask.x1(), pz + off - ask.z1()) <= near && area.near(px + off, area.y() + up, pz + off) && area.lets(px + off, ask.y1(), pz + off, LEVEL, sweep.hint)) return false;
            }
        }
        return true;
    }

    /** What it looks at from now on is noted there. */
    void notes(final Trace to) {
        trace = to;
    }

    /** It has looked at a place. */
    private void looks(final int i) {
        looked++;
        if (trace != null) trace.looks(x(i), y(i), z(i));
    }

    /** Goes on looking, at so many places at the most: it reads no more than {@link #READ} columns for each, but for the last thing it does, which it finishes. */
    public Now work(final int places) {
        int left = places;
        while (stage != Stage.DONE && left > 0) {
            sweep.wants = -1;
            final long before = sweep.looks;
            switch (stage) {
                case BEGIN -> begin();
                case SEEK -> {
                    if (known != null) looksThrough();
                    else seek();
                }
                default -> straighten();
            }
            left -= Math.max(1, (int) ((sweep.looks - before + READ - 1) / READ));
            if (sweep.wants >= 0) return Now.WANTS;
        }
        return stage == Stage.DONE ? Now.DONE : Now.LOOKS;
    }

    /** The cube it is waiting for: x, y and z, in cubes. */
    public int[] wants() {
        return new int[] {land.cubeX(sweep.wants), land.cubeY(sweep.wants), land.cubeZ(sweep.wants)};
    }

    /** Places looked at so far. */
    public int looked() {
        return looked;
    }

    /** Columns read so far. */
    public long read() {
        return sweep.looks;
    }

    /** What the way it found takes, in ticks, as it was found step by step: pulled straight it takes less. */
    public double ticks() {
        return cost[last];
    }

    /** Bytes that it holds, about, without the map. */
    public long size() {
        return 400L + at.length * 22L + table.length * 4L + open.length * 8L;
    }

    // ---- where it begins ----

    /** Straight there, where nothing is in the way and it is not much slower than open ground: no search finds a way so much better that it is worth its time. True where that is all, or a cube is missing. */
    private boolean straight() {
        final double gap = Math.hypot(aimX - ask.x0(), aimZ - ask.z0());
        final double far = gap - (aims ? 0 : ask.near());
        if (far <= 0 || far > LONGEST || none && !aims || !going.near.contains(going.walks)) return false;
        final double toX = ask.x0() + (aimX - ask.x0()) * far / gap;
        final double toZ = ask.z0() + (aimZ - ask.z0()) * far / gap;
        final double t = sweep.go(ask.x0(), ask.z0(), (int) Math.round(beginsAt * Floors.BLOCK), toX, toZ, true);
        if (sweep.wants >= 0) return true;
        if (Double.isNaN(t) || Math.abs(sweep.y / 16.0 - aimY) >= (aims ? 0.01 : LEVEL) || t > slower(ask.precision()) * far / sweep.open() + 1e-6) return false;
        if (area != null && !area.holds(toX, sweep.y / 16.0, toZ)) return false;
        final List<Leg> legs = new ArrayList<>();
        sweep.legs(ask.x0(), ask.z0(), toX, toZ, legs);
        why = aims ? says(toX, sweep.y, toZ, knew) : Route.Why.NONE;
        route = new Route(legs, why, legs.stream().mapToDouble(Leg::ticks).sum(), ++looked, sweep.adrift);
        stage = Stage.DONE;
        return true;
    }

    /** How many times as long as over open ground a straight line may take before a way round is looked for. */
    static double slower(final double precision) {
        return 2 - precision;
    }

    /** For one that swims: finds {@link #sunken}, {@link #beginsAt} and {@link #dived}. False where it cannot begin, or a cube is missing. */
    private boolean settles() {
        final Depths water = sweep.depths();
        if (going.dips != null && !settled && !ask.up()) {
            final int goal = (int) Math.round(ask.y1() * Floors.BLOCK);
            final int top = water.top((int) Math.floor(ask.x1()), (int) Math.floor(ask.z1()), goal);
            sweep.wants = water.wants;
            if (sweep.wants >= 0) return false;
            sunken = top != Floors.NONE && (water.roofed || top - going.draft - goal >= LEVEL * Floors.BLOCK);
            gulf = top - going.draft;
            settled = true;
            if (sunken) known = null; // what others know is of places that are not under water
        }
        final int y = (int) Math.round(ask.y0() * Floors.BLOCK);
        if (!sweep.under(ask.x0(), ask.z0(), y + going.step, 2 * going.step, going.tall)) return false;
        dived = !sweep.floats && sweep.water - y > going.draft;
        if (!dived || sunken) return true;
        final int up = water.surface(ask.x0(), ask.z0(), y);
        sweep.wants = water.wants;
        if (sweep.wants >= 0) return false;
        if (up != Floors.NONE) {
            beginsAt = up / 16.0;
            dived = false;
        } else if (going.dips == null) {
            nowhere(Route.Why.ADRIFT);
            return false;
        }
        return true;
    }

    /** Straight through the water to a goal that lies in it, where nothing is in the way and it has the breath for that. True where that is all, or a cube is missing. */
    private boolean plunges() {
        final double gap = Math.hypot(ask.x1() - ask.x0(), ask.z1() - ask.z0());
        final double share = gap <= ask.near() ? 0 : (gap - ask.near()) / gap;
        final double toX = ask.x0() + (ask.x1() - ask.x0()) * share;
        final double toZ = ask.z0() + (ask.z1() - ask.z0()) * share;
        if (gap > LONGEST || area != null && !area.holds(toX, ask.y1(), toZ)) return false;
        final Depths water = sweep.depths();
        sweep.looks += (int) gap + 1;
        final boolean can = water.line(ask.x0(), beginsAt, ask.z0(), toX, ask.y1(), toZ);
        sweep.wants = water.wants;
        if (sweep.wants >= 0) return true;
        final double left = going.breath - (dived ? gone : 0);
        if (!can || water.counts(gap * share, ask.y1() - beginsAt) > left) return false;
        final Leg there = water.leg(ask.x0(), beginsAt, ask.z0(), toX, ask.y1(), toZ);
        why = Route.Why.NONE;
        route = new Route(List.of(there), why, there.ticks(), ++looked, false);
        stage = Stage.DONE;
        return true;
    }

    /** It begins under water: at the nearest place there that its box can go straight to. */
    private void wades() {
        final Depths water = sweep.depths();
        final double off = here.middle(0);
        final int gx = (int) Math.floor(ask.x0() - off);
        final int gz = (int) Math.floor(ask.z0() - off);
        final int gy = (int) Math.round(ask.y0() * Floors.BLOCK) & -Floors.BLOCK;
        int found = -1;
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < 8; i++) {
            final int px = gx + (i & 1);
            final int pz = gz + (i >> 1 & 1);
            final int py = gy + (i >> 2) * Floors.BLOCK;
            final double d = Math.hypot(Math.hypot(px + off - ask.x0(), pz + off - ask.z0()), py / 16.0 - ask.y0());
            if (d >= nearest || !within(px, pz) || py < ky) continue;
            final boolean can = water.line(ask.x0(), ask.y0(), ask.z0(), px + off, py / 16.0, pz + off);
            sweep.wants = water.wants;
            if (sweep.wants >= 0) return;
            if (!can) continue;
            nearest = d;
            found = i;
        }
        if (found < 0) nowhere(Route.Why.ADRIFT);
        else starts(gx + (found & 1), gy + (found >> 2) * Floors.BLOCK, gz + (found >> 1 & 1), nearest / going.swims(1, 0));
    }

    private void begin() {
        if (going.draft > 0) {
            if (!settles() || sunken && (dived || sweep.floats) && plunges()) return;
            if (dived) {
                wades();
                return;
            }
        }
        final int y = (int) Math.round(beginsAt * Floors.BLOCK);
        if (!sweep.under(ask.x0(), ask.z0(), y + going.step, 2 * going.step, going.tall)) return;
        drifts = sweep.adrift = sweep.sinks() && !going.dives && going.draft == 0;
        if (straight()) return;
        final double off = here.cells % 2 == 0 ? 0 : 0.5;
        final int gx = (int) Math.floor(ask.x0() - off);
        final int gz = (int) Math.floor(ask.z0() - off);
        int found = -1;
        double nearest = Double.MAX_VALUE;
        int fy = 0;
        double ticks = 0;
        for (int i = 0; i < 4; i++) {
            final int px = gx + (i & 1);
            final int pz = gz + (i >> 1);
            final double d = Math.hypot(px + off - ask.x0(), pz + off - ask.z0());
            if (d >= nearest || !within(px, pz)) continue;
            final double t = sweep.go(ask.x0(), ask.z0(), y, px + off, pz + off, false);
            if (sweep.wants >= 0) return;
            if (Double.isNaN(t)) continue;
            ticks = t;
            nearest = d;
            found = i;
            fy = sweep.y;
        }
        if (found < 0) {
            nowhere(Route.Why.ADRIFT);
            return;
        }
        starts(gx + (found & 1), fy, gz + (found >> 1), ticks);
    }

    /** That is its first place, so many ticks from where the body is. */
    private void starts(final int px, final int py, final int pz, final double ticks) {
        first = place(px, py, pz, 0);
        cost[first] = 0;
        took[first] = (float) ticks;
        if (spent != null) spent[first] = dived ? (float) gone : 0;
        mark[first] |= FIRM | (dived ? DIVED : 0);
        prev[first] = -1;
        best = first;
        push(haste * rest[first], first);
        stage = Stage.SEEK;
    }

    /** It stays where it is. */
    private void nowhere(final Route.Why said) {
        route = new Route(List.of(), said, 0, looked, false);
        stage = Stage.DONE;
    }

    // ---- what others know ----

    /** What decides where its body can come to; null where it leaves nothing for others, and can't be told anything ({@link Going#kind}): one on its way out of deep water goes where no other may, and so does one that goes under water for its goal, or comes from there. */
    Reach.Kind kind() {
        return among && !drifts && !sunken && !dived && !ask.up() ? going.kind() : null;
    }

    /** It is told where another like it could come to, over the same land ({@link Reaches#of}): any time before it is done. */
    void learns(final Reach reach) {
        if (reach == told || knows() || stage != Stage.BEGIN && stage != Stage.SEEK) return;
        known = reach;
        told = reach;
        through = 0;
        nearest = -1;
        nearestOff = Double.MAX_VALUE;
    }

    /** Whether nothing that others know is news: it was told that no way leads to its goal, or that its goal is on their land, and it can come to where they began. */
    boolean knows() {
        return aims || known != null || on != null && came(on.x(0), on.y(0), on.z(0));
    }

    /** Looks through all those places. If none is near enough to its goal it goes to the nearest of them and to no other; if one is, it goes on as if it knew nothing. */
    private void looksThrough() {
        if (through == 0 && !known.holds(x(first), y(first), z(first))) { // it begins elsewhere
            known = null;
            return;
        }
        final int until = Math.min(known.count, through + PART);
        sweep.looks += (until - through) / LIGHT;
        for (; through < until; through++) {
            if (!known.is(through)) continue;
            final int px = known.x(through);
            final int py = known.y(through);
            final int pz = known.z(through);
            final double off = left(px, py, pz);
            final boolean there = there(px, py, pz);
            if (!there && off >= nearestOff || area != null && !area.holds(here.middle(px), py / 16.0, here.middle(pz), sweep.hint)) continue; // the land is asked last: it is the dearest
            if (there) {
                on = known;
                known = null;
                return;
            }
            nearestOff = off;
            nearest = through;
        }
        if (through < known.count) return;
        if (nearest < 0) { // all of them lie beside the edge of its land, where no way ends
            known = null;
            return;
        }
        aims = true;
        if (trace != null) trace.told();
        knew = none ? Route.Why.KEPT_IN : known.why;
        aimX = here.middle(known.x(nearest));
        aimY = known.y(nearest) / 16.0;
        aimZ = here.middle(known.z(nearest));
        aimNear = 0;
        land.grow(known.land); // the way there may lead over land that its own map did not hold
        known = null;
        corner();
        count = 0;
        waiting = 0;
        first = -1;
        bestOff = Double.MAX_VALUE;
        Arrays.fill(table, -1);
        stage = Stage.BEGIN;
    }

    /**
     * Whether it looks for about the same as another, over the same land: it has come to where that one began, or to the place nearest to
     * its goal so far. Then mostly both find a way or neither does. Where only the other does, that one waits as long as this one looks.
     */
    boolean meets(final Search other) {
        if (first < 0 || other.first < 0) return false;
        final double dx = ask.x1() - other.ask.x1();
        final double dy = ask.y1() - other.ask.y1();
        final double dz = ask.z1() - other.ask.z1();
        if (dx * dx + dy * dy + dz * dz > SAME * SAME) return false;
        return came(other.x(other.first), other.y(other.first), other.z(other.first)) || came(other.x(other.best), other.y(other.best), other.z(other.best));
    }

    private boolean came(final int px, final int py, final int pz) {
        if (!within(px, pz) || py < ky) return false;
        final int i = known(px, py, pz);
        return i >= 0 && (mark[i] & FIRM) != 0;
    }

    /** Whether a place is near enough to its goal. */
    private boolean there(final int px, final int py, final int pz) {
        return off(px, pz) <= near && Math.abs(py / 16.0 - ask.y1()) < LEVEL;
    }

    /**
     * Everywhere it can come to, for the next one ({@link Reaches#keeps}): once it is done, and found no way because it looked at all of
     * that. Null for any other, and where the land changed meanwhile.
     */
    Reach reach() {
        final Reach.Kind kind = whole && land.changes == changes && (edge == null || edge.unread() == unread) ? kind() : null;
        return kind == null ? null : new Reach(kind, why(), land, here.cells, at, mark, table, count, heights, here.fathomed);
    }

    // ---- the search ----

    /** Whether it is done with that place, which waits in the line only because it was found more than once. */
    private boolean past(final int i) {
        return (mark[i] & SEEN) != 0 && (!far || (mark[i] & (CUT | SEEN_FAR)) != CUT);
    }

    /** Looks at the next place. */
    private void seek() {
        while (waiting > 0 && past(open[0])) pop();
        if (!far && !going.dear.isEmpty() && (waiting == 0 || cost[open[0]] + rest[open[0]] > farFrom)) {
            far = true;
            for (int i = 0; i < count; i++) if ((mark[i] & (SEEN | CUT)) == (SEEN | CUT)) push(cost[i] + haste * rest[i], i);
        }
        if (waiting == 0 || looked >= most) {
            if (waiting > 0 || !strands()) ends();
            return;
        }
        final float f = hope[0];
        final int i = pop();
        final boolean seen = (mark[i] & SEEN) != 0;
        final int px = x(i);
        final int py = y(i);
        final int pz = z(i);
        if (!here.at(px, py, pz, i, i == first)) {
            push(f, i); // a cube is missing: the same place comes first in the next call
            return;
        }
        if (here.sunk && !here.dived && cost[i] > bears) {
            mark[i] |= SEEN;
            looks(i);
            return;
        }
        if (!seen) {
            if ((mark[i] & FIRM) == 0) {
                if (!holds(i, prev[i])) {
                    if (sweep.wants >= 0) push(f, i);
                    else { // no foothold there, as it comes: nobody goes on from it, but from another side it may do
                        mark[i] |= SEEN;
                        cost[i] = Float.MAX_VALUE;
                        looks(i);
                    }
                    return;
                }
                mark[i] |= FIRM | (here.dived ? DIVED : 0);
            }
            ashore |= !here.soaked;
            if (!here.sunk && !going.dives) bears = BEARS;
            final boolean in = (!here.sunk || going.dives || here.dived && sunken && there(px, py, pz)) && (area == null || (mark[i] & WELL) != 0); // no way ends in deep water, but for one that goes along the bottom, or swims to somebody there
            final double off = sweep.adrift ? cost[i] + (here.soaked ? WET : 0) : left(px, py, pz);
            if (in && off < bestOff) {
                bestOff = off;
                best = i;
                out = sweep.adrift;
            }
            if (in && (ask.up() || (aims ? here.middle(px) == aimX && here.middle(pz) == aimZ && py == aimY * 16 : there(px, py, pz)))) {
                looks(i);
                begins(i, aims ? says(aimX, py, aimZ, knew) : Route.Why.NONE);
                return;
            }
            if (in && none && off(px, pz) <= asNear(py)) most = Math.min(most, looked + 1);
        }
        for (final Way w : going.near) here.ask(w); // also where it was seen before: that says where walking is cut short
        if (far && (seen || here.cut())) for (final Way w : going.dear) here.ask(w);
        if (sweep.wants >= 0) {
            push(f, i);
            return;
        }
        mark[i] |= SEEN | (here.cut() ? CUT : 0) | (far ? SEEN_FAR : 0);
        looks(i);
    }

    /** Whether each limb finds a foothold at a place, as the body comes there from another. */
    private boolean holds(final int i, final int from) {
        if (going.body.limbs.isEmpty() || here.dived) return true;
        final int bx = x(i) - x(from);
        final int bz = z(i) - z(from);
        if (bx == 0 && bz == 0) return true; // it came up there
        final double gap = Math.hypot(bx, bz);
        return sweep.holds(here.middle(x(i)), here.middle(z(i)), y(i), bx / gap, bz / gap);
    }

    /** All that it can come to lies in water, amid deeper water: it is on a shoal, and looks for a way off that. False for any other. */
    private boolean strands() {
        if (sweep.adrift || ashore || !sweep.deeper) return false;
        stays = straight(best, Integer.MAX_VALUE);
        drifts = sweep.adrift = true;
        bears = BEARS;
        bestOff = WET; // only for dry land does it leave the place there that lies nearest to its goal
        for (int i = 0; i < count; i++) {
            mark[i] &= ~(SEEN | CUT | SEEN_FAR);
            if (cost[i] < Float.MAX_VALUE) push(cost[i] + haste * rest[i], i);
        }
        return true;
    }

    /** No way leads there: the best is the nearest place that was come to; or, for one in deep water, the one where it is soonest out of that. */
    private void ends() {
        if (sweep.adrift && !out) {
            if (stays == null) {
                nowhere(Route.Why.ADRIFT);
                return;
            }
            sweep.adrift = false; // it stays on its shoal
        }
        final boolean kept = most < ask.most(); // as near as its land lets it come
        whole = waiting == 0 && !kept;
        final Route.Why said = kept ? Route.Why.KEPT_IN : says(here.middle(x(best)), y(best), here.middle(z(best)), waiting > 0 ? Route.Why.TOO_FAR : none ? Route.Why.KEPT_IN : why());
        if (sweep.inside && (mark[best] & NEAR) == 0) { // its first place, where a step lifted it: it stays inside
            nowhere(said);
        } else begins(best, said);
    }

    /** Why it can come no farther, where it looked at all there is. */
    private Route.Why why() {
        return unloaded ? Route.Why.NOT_LOADED : ended ? Route.Why.TOO_FAR : sweep.out ? Route.Why.KEPT_IN : Route.Why.WALLED_IN;
    }

    /** What is said of a way that ends there: that its goal is right over or under it, or else why it can come no farther. */
    private Route.Why says(final double px, final int py, final double pz, final Route.Why other) {
        return Math.hypot(ask.x1() - px, ask.z1() - pz) <= near + 1 && Math.abs(py / 16.0 - ask.y1()) >= LEVEL ? Route.Why.TOO_HIGH : other;
    }

    private void begins(final int end, final Route.Why said) {
        why = said;
        last = end;
        pull = stays != null && !sweep.adrift ? stays : straight(end, Integer.MAX_VALUE);
        stage = Stage.PULL;
    }

    private void straighten() {
        pull.next();
        if (sweep.wants >= 0 || !pull.done()) return;
        route = pull.route(why, looked);
        stage = Stage.DONE;
    }

    /** Whether it has looked for a way out of deep water; whether it found one; what one may cost while it is still in there; and whether it can come to dry land. */
    private boolean drifts;
    private boolean out;
    private double bears = Double.MAX_VALUE;
    private boolean ashore;
    /** For one on a shoal: the way to where it stays on that, as it was before deep water was open to it. A cheaper one may lead through that since. */
    private Straight stays;

    @Override
    void ends(final boolean notLoaded) {
        if (notLoaded) unloaded = true;
        else ended = true;
    }

    /** What its land says of a place: {@link #NEAR}, {@link #ABOVE} and {@link #WELL}. */
    private int says(final int px, final int py, final int pz) {
        if (edge == null) return ALL;
        final int n = known(px, py, pz);
        if (n >= 0) return mark[n];
        final int key = key(px, py, pz);
        if (key == asked) return answer;
        asked = key;
        final double mx = here.middle(px);
        final double mz = here.middle(pz);
        answer = (edge.near(mx, py / 16.0, mz) ? NEAR : 0) | (edge.lets(mx, py / 16.0, mz, 0, sweep.hint) ? ABOVE : 0);
        if (answer == (NEAR | ABOVE) && area.holds(mx, py / 16.0, mz, sweep.hint)) answer |= WELL;
        return answer;
    }

    /**
     * Whether going to a place of which its land says that leads over the edge of that, by what the edge lets pass, or under its floor. One
     * who came from beyond either may go anywhere there, and once in not out again. For one who began beyond the edge there is no floor
     * out there: how high that land lies says nothing, and far out it is not even read.
     */
    private boolean leadsOut(final int from, final int px, final int py, final int pz, final int says) {
        final boolean over = (says & NEAR) == 0 && (sweep.inside ? sweep.strays(here.middle(x(from)), here.middle(z(from)), here.middle(px), py, here.middle(pz)) : (mark[from] & NEAR) != 0);
        final boolean under = (says & ABOVE) == 0 && (mark[from] & ABOVE) != 0 && (sweep.inside || (mark[from] & NEAR) != 0);
        if (!over && !under) return false;
        sweep.out = true;
        return true;
    }

    /** What going there costs beside the ticks it takes: for a turn, and beside the edge of its land. */
    private double beside(final int from, final int px, final int pz, final double ticks, final int says) {
        return turn(from, px, pz) + ((says & WELL) != 0 ? 0 : (BESIDE - 1) * ticks);
    }

    /** How near over the ground it is to come to a goal outside the land it keeps to: about as near as that goes at such a height. */
    private double asNear(final int py) {
        final double up = py / 16.0 - area.y();
        final double wide = Math.sqrt(Math.max(0, area.radius() * area.radius() - up * up));
        return Math.max(0, Math.hypot(ask.x1() - area.x(), ask.z1() - area.z()) - wide) + AS_NEAR;
    }

    @Override
    double off(final int px, final int pz) {
        return Math.hypot(ask.x1() - here.middle(px), ask.z1() - here.middle(pz));
    }

    private double left(final int px, final int py, final int pz) {
        final double flat = off(px, pz);
        final double up = py / 16.0 - ask.y1();
        return Math.sqrt(flat * flat + up * up);
    }

    @Override
    boolean sunken() {
        return sunken;
    }

    @Override
    double spent(final int at) {
        return (mark[at] & DIVED) == 0 ? 0 : spent[at];
    }

    /** What is left at the least, in ticks: the shortest that eight ways about allow, at its fastest; and through the water down to its goal, or up. */
    private float rest(final int px, final int py, final int pz) {
        if (ask.up()) return 0; // nobody knows where that is
        final double dx = aimX - here.middle(px);
        final double dz = aimZ - here.middle(pz);
        final double ax = Math.abs(dx);
        final double az = Math.abs(dz);
        final double way = Math.max(ax, az) + (Math.sqrt(2) - 1) * Math.min(ax, az);
        final double sx = aimX - ask.x0();
        final double sz = aimZ - ask.z0();
        final double line = Math.hypot(sx, sz);
        final double aside = line < 1 ? 0 : Math.abs(dx * sz - dz * sx) / line;
        double through = 0;
        if (sunken) {
            final double up = aimY - Math.min(py, gulf) / 16.0;
            through = Math.max(0, Math.abs(up) - LEVEL) / (up > 0 ? going.body.swim.up() : going.body.swim.down()) * going.dipsFor;
        }
        return (float) (Math.max(0, way - aimNear * Math.sqrt(2)) / going.speed + aside * ASIDE + through);
    }

    /** What the turn costs that it takes at a place to go on to another: next to nothing for a little one. */
    private double turn(final int from, final int px, final int pz) {
        final int p = prev[from];
        if (p < 0 || going.body.turns == 0) return 0;
        final double ax = x(from) - x(p);
        final double az = z(from) - z(p);
        final double bx = px - x(from);
        final double bz = pz - z(from);
        final double both = (ax * ax + az * az) * (bx * bx + bz * bz);
        if (both == 0) return 0; // straight up or down is no turn
        final double straight = (ax * bx + az * bz) / Math.sqrt(both);
        return 90 * (1 - straight) / going.body.turn * going.body.turns; // 0 degrees for none, 90 for a corner, 180 for right about
    }

    /** Whether coming to a place in so many ticks from another would be sooner than any way there so far. */
    @Override
    boolean sooner(final int from, final int px, final int py, final int pz, final double ticks) {
        if (!within(px, pz) || py < ky) return false;
        final int says = says(px, py, pz);
        if (leadsOut(from, px, py, pz, says)) return false;
        final int n = known(px, py, pz);
        return n < 0 || cost[from] + ticks + beside(from, px, pz, ticks, says) < cost[n] - 1e-4f;
    }

    @Override
    void offer(final int from, final Way way, final int px, final int py, final int pz, final double ticks, final double more) {
        if (!within(px, pz) || py < ky) return;
        final int says = says(px, py, pz);
        if (leadsOut(from, px, py, pz, says)) return;
        final boolean dives = spent != null;
        final boolean other = dives && ((mark[from] & DIVED) != 0 ? at[from] < 0 : spent[from] < 0);
        final boolean dips = dives && way == going.dips && Ways.Under.sunken(py);
        final int n = place(px, py, pz, dips && heights > 0 && ((mark[from] & DIVED) != 0) == other ? OTHER : 0);
        final float c = (float) (cost[from] + ticks + more + beside(from, px, pz, ticks, says));
        if (c >= cost[n] - 1e-4f) return;
        if ((mark[n] & (FIRM | DIVED)) == FIRM && !holds(n, from)) return; // others went on from there as it was come to: that stays good
        if (dives) {
            final float under = dips ? (float) (spent(from) + ticks) : other ? -1 : 0;
            if ((mark[n] & (SEEN | DIVED)) == (SEEN | DIVED) && under > spent[n]) return; // and so does the breath they have
            spent[n] = under;
        }
        cost[n] = c;
        took[n] = (float) ticks;
        prev[n] = from;
        by[n] = (byte) going.body.ways.indexOf(way);
        // looked at already, it is not looked at again: with less than all precision that costs more than it finds, most of all where there is no way
        if ((mark[n] & (SEEN | FIRM)) == (SEEN | FIRM)) return;
        mark[n] &= FIRM | ALL | DIVED;
        push(c + haste * rest[n], n);
    }

    // ---- the way it came ----

    /** The way to a place, to be pulled straight; only its first steps where there are more than {@code steps}. */
    private Straight straight(final int end, final int steps) {
        int n = 0;
        for (int i = end; i != first; i = prev[i]) n++;
        int i = end;
        for (; n > steps; n--) i = prev[i];
        final double[] px = new double[n + 2];
        final double[] pz = new double[n + 2];
        final int[] py = new int[n + 2];
        final Way[] ways = new Way[n + 1];
        final double[] ticks = new double[n + 1];
        for (int k = n + 1; k > 0; k--) {
            px[k] = here.middle(x(i));
            pz[k] = here.middle(z(i));
            py[k] = y(i);
            ways[k - 1] = i == first && dived ? going.dips : going.body.ways.get(i == first ? 0 : by[i]);
            ticks[k - 1] = took[i];
            i = prev[i];
        }
        px[0] = ask.x0();
        pz[0] = ask.z0();
        py[0] = (int) Math.round(beginsAt * Floors.BLOCK);
        return new Straight(sweep, px, py, pz, ways, ticks);
    }

    /**
     * The route: as found once it is done, before that the first steps towards the nearest place so far, but none through deep water
     * while no way out of that is known. These it pulls straight in
     * this call, beside any budget: about what the largest single thing in {@link #work} costs. So ask when it is to set out, not every tick.
     */
    public Route route() {
        if (stage == Stage.DONE) return route;
        if (first < 0 || sweep.adrift && !out) return new Route(List.of(), Route.Why.LOOKING, 0, looked, false);
        final int waits = sweep.wants;
        final Straight s = straight(best, SO_FAR);
        while (!s.done()) {
            sweep.wants = -1;
            s.next();
            if (sweep.wants >= 0) s.skip();
        }
        sweep.wants = waits;
        return s.route(Route.Why.LOOKING, looked);
    }

    // ---- the places, and those waiting ----

    private boolean within(final int px, final int pz) {
        return px >= kx && pz >= kz && px - kx <= Math.min(ALONG, land.wide * 16) && pz - kz <= Math.min(ALONG, land.deep * 16);
    }

    private int x(final int i) {
        return (at[i] & ALONG) + kx;
    }

    private int z(final int i) {
        return (at[i] >> BITS & ALONG) + kz;
    }

    private int y(final int i) {
        return (at[i] >>> 2 * BITS & heights) + ky;
    }

    @Override
    int cameBy(final int px, final int py, final int pz) {
        if (!within(px, pz) || py < ky) return -1;
        final int i = known(px, py, pz);
        return i >= 0 && (mark[i] & SEEN) != 0 && cost[i] < Float.MAX_VALUE ? i : -1;
    }

    /** The number of a place, or -1 if nobody came there yet. Under water that is for the first dive. */
    private int known(final int px, final int py, final int pz) {
        return find(table, at, key(px, py, pz));
    }

    private int key(final int px, final int py, final int pz) {
        return px - kx | pz - kz << BITS | py - ky << 2 * BITS;
    }

    static int find(final int[] table, final int[] at, final int key) {
        int h = slot(key, table.length);
        while (table[h] >= 0 && at[table[h]] != key) h = h + 1 & table.length - 1;
        return table[h];
    }

    /** The number of a place, a new one if nobody came there yet. */
    private int place(final int px, final int py, final int pz, final int other) {
        final int key = key(px, py, pz) | other;
        final int says = says(px, py, pz);
        int h = slot(key, table.length);
        while (table[h] >= 0) {
            if (at[table[h]] == key) return table[h];
            h = h + 1 & table.length - 1;
        }
        if (count == at.length) {
            at = Arrays.copyOf(at, count * 2);
            cost = Arrays.copyOf(cost, count * 2);
            rest = Arrays.copyOf(rest, count * 2);
            took = Arrays.copyOf(took, count * 2);
            prev = Arrays.copyOf(prev, count * 2);
            by = Arrays.copyOf(by, count * 2);
            mark = Arrays.copyOf(mark, count * 2);
            if (spent != null) spent = Arrays.copyOf(spent, count * 2);
        }
        final int n = count++;
        at[n] = key;
        mark[n] = (byte) (says & ALL); // it may have begun anew
        cost[n] = Float.MAX_VALUE;
        rest[n] = rest(px, py, pz);
        table[h] = n;
        if (count * 2 > table.length) {
            table = new int[table.length * 2];
            Arrays.fill(table, -1);
            for (int i = 0; i < count; i++) {
                int k = slot(at[i], table.length);
                while (table[k] >= 0) k = k + 1 & table.length - 1;
                table[k] = i;
            }
        }
        return n;
    }

    static int slot(final int key, final int many) {
        final int h = key * 0x9E3779B9;
        return (h ^ h >>> 15) & many - 1;
    }

    private void push(final float f, final int i) {
        if (waiting == open.length) {
            open = Arrays.copyOf(open, waiting * 2);
            hope = Arrays.copyOf(hope, waiting * 2);
        }
        int k = waiting++;
        while (k > 0) {
            final int up = k - 1 >> 1;
            if (hope[up] <= f) break;
            hope[k] = hope[up];
            open[k] = open[up];
            k = up;
        }
        hope[k] = f;
        open[k] = i;
    }

    private int pop() {
        final int top = open[0];
        final float f = hope[--waiting];
        final int i = open[waiting];
        int k = 0;
        while (true) {
            int c = 2 * k + 1;
            if (c >= waiting) break;
            if (c + 1 < waiting && hope[c + 1] < hope[c]) c++;
            if (f <= hope[c]) break;
            hope[k] = hope[c];
            open[k] = open[c];
            k = c;
        }
        hope[k] = f;
        open[k] = i;
        return top;
    }
}
