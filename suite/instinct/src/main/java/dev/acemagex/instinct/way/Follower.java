package dev.acemagex.instinct.way;

import java.util.List;

/**
 * Takes a body along a route, a tick at a time: it is told where the body is, and says how it turns and how fast it goes. It aims
 * a few blocks ahead along the route, leaves a corner only once the whole body can go straight on, and never goes faster than its
 * turning circle allows. It looks again at the land just ahead, and says so when it cannot go on.
 *
 * <p>Yaw is the game's: 0 looks along z, 90 against x.
 */
public final class Follower {
    /** What a tick came to. */
    public enum Now {
        /** Turn to {@link #yaw}, and go {@link #pace} along {@link #course}. */
        GOES,
        /** It stands where {@link #crossing} begins and faces along it: play that move, then call {@link #crossed}. */
        CROSSES,
        /** The end of a route that leads all the way. */
        THERE,
        /** It stands, and needs another route: {@link #why}. */
        ASKS
    }

    /** Why it needs another route. */
    public enum Why {
        NONE,
        /** This one ended before where it was going. */
        SHORT,
        /** The land changed, and it is cut. */
        CHANGED,
        /** It was told to go on and did not come any farther, not even after a step aside. */
        STUCK,
        /** It is off its route, and cannot go straight back to it. */
        LOST
    }

    /** How far ahead along the route it aims, in blocks. */
    private static final double AHEAD = 4;
    /** From how near a corner on it may be left. */
    private static final double EARLY = 2;
    /** How far along a new route the body may be already. */
    private static final double JOINS = 8;
    /** How near is there, for the end of the route; and for a corner, where a tall wall may leave its box as little room as this. */
    private static final double THERE = 0.2;
    private static final double EXACT = 0.05;
    /** How far it may stray from its line while it turns, and from how many degrees off on it turns where it stands. */
    private static final double STRAYS = 0.25;
    private static final double TURNS = 60;
    /** How far off its line it may be before it looks whether it can still go straight. */
    private static final double OFF = 0.04;
    /** Where it gets back to its line, in blocks on from the nearest point of it: the ground there may be another than beside it. */
    private static final double[] BACK = {0.5, 0, -0.5, -1, -2};
    /** It looks at so many blocks ahead every so many ticks. */
    private static final double LOOKS = 12;
    private static final int EVERY = 10;
    /** It is stuck when so many ticks brought it less than this share of the way it was told. */
    private static final int WHILE = 20;
    private static final double SHARE = 0.25;
    /** A step aside, and how much farther it must be before it may take the next. */
    private static final double ASIDE = 1;
    private static final double SINCE = 4;
    /** Ticks it stands off its route before it says so, and ticks it falls. */
    private static final int WAITS = 5;
    private static final int FALLS = 100;
    /** Ticks without coming any nearer to the end, from which on it is stuck whatever it does. */
    private static final int NOWHERE = 200;

    private final Floors land;
    private final Body body;
    private final Going going;
    private final Sweep sweep;
    private final List<Leg> legs;
    private final boolean leads;
    /** Blocks from the end of each leg to the end of the route. */
    private final double[] rest;
    private final double rad;

    /** The leg it is on; -1 before the first tick. */
    private int at = -1;
    /** Blocks of the route still before it. */
    private double remains;
    private int ticks;
    private Why why = Why.NONE;
    /** How much of the route is left where the land has cut it, or -1. */
    private double cut = -1;
    private int wants = -1;

    // what this tick came to
    private double yaw;
    private double course;
    private double pace;
    /** The room over the ground where it is and where it goes next, in blocks. */
    private double room;

    // where it aims
    private double aimX;
    private double aimZ;
    /** Whether it must come to just where it aims, and not only that way. */
    private boolean exact;
    /** Whether it goes there as it stands, without turning to it. */
    private boolean shuffles;
    /** Where on its leg it gets back to its line, in blocks along it, or -1. */
    private double back = -1;
    /** Set while the next step cannot be gone: it then trusts no line that it has not looked at from where it stands. */
    private boolean strict;
    /** Ticks for which it could aim nowhere, and for which nothing was under it. */
    private int off;
    private int air;

    // whether it comes on: blocks it was told to go, in how many ticks, and what of the route there was before it then
    private double told;
    private int since;
    private double was;
    /** What there was before it when it last stepped aside, and the ticks and the place of that step. */
    private double helped = Double.MAX_VALUE;
    private int aside;
    private double asideX;
    private double asideZ;
    /** The least of the route there ever was before it, and ticks since. */
    private double nearest = Double.MAX_VALUE;
    private int idle;

    /** @param ask what the route was looked for with: the ways and the pace that the body may go now */
    public Follower(final Floors land, final Body body, final Search.Ask ask, final Route route) {
        this.land = land;
        this.body = body;
        going = new Going(body, ask.ways(), ask.pace());
        sweep = new Sweep(land, going);
        legs = route.legs();
        leads = route.found();
        rest = new double[legs.size() + 1];
        for (int i = legs.size() - 2; i >= 0; i--) rest[i] = rest[i + 1] + legs.get(i + 1).far();
        rad = Math.toRadians(body.turn);
        remains = legs.isEmpty() ? 0 : rest[0] + legs.get(0).far();
    }

    /** Where the body looks from this tick on. */
    public double yaw() {
        return yaw;
    }

    /** Which way it goes, as a yaw: where it looks, but for a small step to the side or back, which it takes as it stands. */
    public double course() {
        return course;
    }

    /** Blocks it goes along {@link #course} this tick: 0 while it turns where it stands. */
    public double pace() {
        return pace;
    }

    /** The pace whose box it takes there: the highest that fits under the roof, of those as fast as it goes. So nobody stoops for going slowly. */
    public Body.Pace pose() {
        Body.Pace fits = null;
        for (int i = 0; i < going.paces(); i++) { // from the slowest
            final Body.Pace p = body.paces.get(i);
            if (p.high() > room + 1e-6) continue;
            if (fits == null || fits.speed() < pace - 1e-6 || p.high() > fits.high()) fits = p;
        }
        return fits == null ? body.paces.get(0) : fits;
    }

    public Why why() {
        return why;
    }

    /** Whether the land has cut the route farther on: look for another, while it goes on as far as this one leads. */
    public boolean cut() {
        return cut >= 0;
    }

    /** Blocks of the route still before it, as it was after the last tick. */
    public double left() {
        return remains;
    }

    /** The leg it is on, or null at the end. */
    public Leg leg() {
        return at >= 0 && at < legs.size() ? legs.get(at) : null;
    }

    /** The leg to be played as one move, after {@link Now#CROSSES}. */
    public Leg crossing() {
        return leg();
    }

    /** The move is over: it goes on from where that leg ends. */
    public void crossed() {
        at++;
        fresh();
    }

    /** A cube of the map it came upon that is missing, x, y and z in cubes, or null. Until it is given, it takes what it cannot see for open. */
    public int[] wants() {
        return wants < 0 ? null : new int[] {land.cubeX(wants), land.cubeY(wants), land.cubeZ(wants)};
    }

    /** One tick: where the body is now, and where it looks. */
    public Now tick(final double x, final double y, final double z, final double looks) {
        yaw = looks;
        wants = -1;
        if (why != Why.NONE) return asks(why);
        final int feet = ground(x, y, z);
        if (feet == Floors.NONE && at >= 0 && ++air < FALLS) return Now.GOES; // nothing under it: on as it was, until it lands
        course = looks;
        pace = 0;
        shuffles = false;
        if (feet == Floors.NONE) return asks(Why.LOST);
        air = 0;
        if (at < 0) join(x, feet, z);
        Leg leg;
        double left;
        while (true) {
            if (at >= legs.size()) return leads ? Now.THERE : asks(Why.SHORT);
            leg = legs.get(at);
            if (!goes(leg)) {
                final double aside = Math.hypot(leg.x0() - x, leg.z0() - z);
                if (aside <= THERE || aside > EARLY || at == 0 || !legs.get(at - 1).way().foot) return crosses(leg, x, feet, z);
                at--; // pushed a little aside before its move: back to where that begins
                leg = legs.get(at);
                left = aside;
                break;
            }
            left = Math.hypot(leg.x1() - x, leg.z1() - z);
            if (left < (at + 1 == legs.size() ? THERE : EXACT) || at + 1 < legs.size() && legs.get(at + 1).way().foot && beyond(left, x, feet, z)) {
                if (leg.way() instanceof Ways.Drop && y > leg.y1() + 0.5) break; // still in the air
                at++;
                back = -1;
                continue;
            }
            break;
        }
        remains = left + rest[at];
        if (cut < 0 && ticks++ % EVERY == 0) look(leg, x, z);
        if (cut >= 0 && remains <= cut) return asks(Why.CHANGED);
        if (remains < nearest - 0.1) {
            nearest = remains;
            idle = 0;
        } else if (++idle > NOWHERE) return asks(Why.STUCK);

        double toX = leg.x1();
        double toZ = leg.z1();
        exact = true;
        if (leg.way() instanceof Ways.Drop) off = 0;
        else {
            if (aside == 0 && !comesOn() && !stepsAside(leg, x, feet, z)) return asks(Why.STUCK);
            if (aside > 0) {
                aside--;
                toX = asideX;
                toZ = asideZ;
                shuffles = true;
                if (Math.hypot(toX - x, toZ - z) < THERE) aside = 0;
                if (aside == 0) fresh();
            } else if (aim(leg, x, feet, z)) {
                toX = aimX;
                toZ = aimZ;
            } else if (++off > WAITS) return asks(Why.LOST);
            else return Now.GOES;
        }

        final double gap = Math.hypot(toX - x, toZ - z);
        final double want = shuffles ? turned(leg.x1() - leg.x0(), leg.z1() - leg.z0(), looks) : turned(toX - x, toZ - z, looks);
        yaw = looks + Math.max(-body.turn, Math.min(body.turn, want));
        course = yaw;
        final double angle = Math.toRadians(Math.abs(want));
        if (shuffles) {
            course = looks + turned(toX - x, toZ - z, looks);
            pace = Math.min(body.paces.get(0).speed(), gap);
        } else if (Math.abs(want) <= TURNS) {
            pace = leg.pace();
            if (left < 1 && at + 1 < legs.size()) pace = Math.min(pace, legs.get(at + 1).pace());
            // on the circle it turns in it must still come to where it aims, and stay by its line
            pace = Math.min(pace, gap * rad / (2 * Math.max(0.01, Math.sin(angle))));
            pace = Math.min(pace, STRAYS * rad / Math.max(1e-4, 1 - Math.cos(angle)));
            if (exact) pace = Math.min(pace, Math.max(gap, 0.01));
        }
        if (pace > 0 && !(leg.way() instanceof Ways.Drop)) { // it turns on a circle, so where it goes is not where it aims: never off an edge
            final double way = Math.toRadians(course);
            if (!straight(x, feet, z, x - Math.sin(way) * pace, z + Math.cos(way) * pace, false)) {
                pace = 0;
                strict = true;
                if (yaw == looks && ++off > WAITS) return asks(Why.LOST);
            } else {
                off = 0;
                strict = false;
                room = Math.min(room, sweep.least / 16.0);
            }
        }
        room = Math.min(room, leg.room());
        final double near = body.cells() + pace;
        if (at + 1 < legs.size() && left < near) room = Math.min(room, legs.get(at + 1).room());
        if (at > 0 && leg.far() - left < near) room = Math.min(room, legs.get(at - 1).room());
        told += pace;
        since++;
        return Now.GOES;
    }

    /** The ground it stands on, or comes down on within a stride or so; NONE if there is none so near. */
    private int ground(final double x, final double y, final double z) {
        final int feet = (int) Math.round(y * Floors.BLOCK);
        if (!sweep.under(x, z, feet + Floors.BLOCK / 4, going.step + Floors.BLOCK / 2, going.tall)) {
            wants = sweep.wants;
            return feet;
        }
        room = (sweep.roof - (double) sweep.top) / 16;
        return sweep.top;
    }

    /** Whether it goes that leg itself, a tick at a time: on foot, or off an edge. Any other is a move to be played. */
    private static boolean goes(final Leg leg) {
        return leg.way().foot || leg.way() instanceof Ways.Drop;
    }

    private Now asks(final Why said) {
        why = said;
        pace = 0;
        return Now.ASKS;
    }

    /** The degrees from where it looks to a point so far off. */
    private static double turned(final double dx, final double dz, final double looks) {
        final double d = (Math.toDegrees(Math.atan2(-dx, dz)) - looks) % 360;
        return d >= 180 ? d - 360 : d < -180 ? d + 360 : d;
    }

    /** Before a move it turns to face along it, and looks once more whether it can stand where that ends. */
    private Now crosses(final Leg leg, final double x, final int y, final double z) {
        if (Math.hypot(leg.x0() - x, leg.z0() - z) > EARLY || Math.abs(y - leg.ground(0)) > going.step) return asks(Why.LOST);
        remains = leg.far() + rest[at];
        final double want = turned(leg.x1() - leg.x0(), leg.z1() - leg.z0(), yaw);
        if (Math.abs(want) < 1) return lands(leg) ? Now.CROSSES : asks(Why.CHANGED);
        yaw += Math.max(-body.turn, Math.min(body.turn, want));
        return Now.GOES;
    }

    /** Whether the body can still stand where a move ends. */
    private boolean lands(final Leg leg) {
        final int ground = leg.ground(leg.far());
        if (sweep.under(leg.x1(), leg.z1(), ground + going.step, 2 * going.step, going.tall)) return sweep.top == ground && sweep.stands();
        wants = sweep.wants;
        return true;
    }

    /** The body may have gone on while its route was looked for: it begins with the farthest leg whose end it can go straight to. */
    private void join(final double x, final int y, final double z) {
        at = 0;
        double far = 0;
        for (int i = 0; i < legs.size() && legs.get(i).way().foot && far < JOINS; i++) {
            far += legs.get(i).far();
            if (i > 0 && straight(x, y, z, legs.get(i).x1(), legs.get(i).z1(), true) && level(legs.get(i), legs.get(i).far())) at = i;
        }
        fresh();
    }

    private boolean straight(final double x, final int y, final double z, final double toX, final double toZ, final boolean footing) {
        sweep.wants = -1;
        final boolean can = !Double.isNaN(sweep.go(x, z, y, toX, toZ, footing));
        if (sweep.wants >= 0) wants = sweep.wants;
        return can;
    }

    /** Whether it is near the corner, or past it, and can go straight on from here to some way along the next leg. */
    private boolean beyond(final double left, final double x, final int y, final double z) {
        final Leg next = legs.get(at + 1);
        final double along = next.along(x, z);
        if (left >= EARLY && (along == 0 || left > AHEAD)) return false;
        return straight(x, y, z, next.x(along + AHEAD), next.z(along + AHEAD), true) && level(next, along + AHEAD);
    }

    /** Whether the line swept last came to the ground of a leg there, and not to a floor over or under it. */
    private boolean level(final Leg leg, final double along) {
        return Math.abs(sweep.y - leg.ground(along)) <= going.step;
    }

    /** Where it goes to now: some blocks ahead along the route, else the corner, else back to its line; false if it can go to none of them. */
    private boolean aim(final Leg leg, final double x, final int y, final double z) {
        final double along = leg.along(x, z);
        final boolean onLine = !strict && Math.hypot(leg.x(along) - x, leg.z(along) - z) < OFF && Math.abs(y - leg.ground(along)) <= going.step;
        if (back >= 0) { // on its way back to its line: there first
            aimX = leg.x(back);
            aimZ = leg.z(back);
            if (Math.hypot(aimX - x, aimZ - z) > OFF / 2 && straight(x, y, z, aimX, aimZ, false)) {
                exact = shuffles = true;
                return true;
            }
            back = -1;
        }
        int i = at;
        double s = along + AHEAD;
        while (s > legs.get(i).far() && i + 1 < legs.size() && legs.get(i + 1).way().foot) s -= legs.get(i++).far();
        final Leg on = legs.get(i);
        aimX = on.x(s);
        aimZ = on.z(s);
        exact = i == at && s >= on.far();
        if (i == at && onLine) return true; // the line was swept when the route was found, and is looked at again as it goes
        if (straight(x, y, z, aimX, aimZ, i > at) && level(on, s)) return true;
        exact = true;
        aimX = leg.x1();
        aimZ = leg.z1();
        if (onLine || straight(x, y, z, aimX, aimZ, false) && level(leg, leg.far())) return true;
        shuffles = true;
        for (final double by : BACK) {
            final double spot = leg.looked(along + by);
            aimX = leg.x(spot);
            aimZ = leg.z(spot);
            if (!straight(x, y, z, aimX, aimZ, false) || sweep.y != leg.ground(spot)) continue; // it must stand there as high as its line does
            back = spot;
            return true;
        }
        return false;
    }

    /** Looks at the land ahead again, and notes where the route is cut. */
    private void look(final Leg leg, final double x, final double z) {
        double gone = 0;
        for (int i = at; i < legs.size() && gone < LOOKS; i++) {
            final Leg l = legs.get(i);
            if (!l.way().foot) {
                if (!lands(l)) cut = l.far() + rest[i];
                return;
            }
            final double from = l == leg ? l.looked(l.along(x, z)) : 0;
            final double to = Math.min(l.far(), from + LOOKS - gone);
            if (to - from > 1e-3 && !straight(l.x(from), l.ground(from), l.z(from), l.x(to), l.z(to), false)) {
                if (sweep.wants < 0) cut = Math.max(0, l.far() - from - sweep.came + 1 + rest[i]);
                return;
            }
            gone += to - from;
        }
    }

    private void fresh() {
        told = 0;
        since = 0;
        was = remains;
    }

    /** Whether it comes on as it is told to. */
    private boolean comesOn() {
        if (since == 0) was = remains;
        if (since < WHILE || told < 0.5) return true;
        final boolean on = was - remains >= told * SHARE;
        fresh();
        return on;
    }

    /** Stuck: a step to the side that is clear, unless it took one just before. */
    private boolean stepsAside(final Leg leg, final double x, final int y, final double z) {
        if (helped - remains < SINCE) return false;
        helped = remains;
        final double far = Math.max(1e-6, leg.far());
        final double ux = (leg.x1() - leg.x0()) / far;
        final double uz = (leg.z1() - leg.z0()) / far;
        back = -1;
        for (int side = -1; side <= 1; side += 2) {
            asideX = x - uz * side * ASIDE;
            asideZ = z + ux * side * ASIDE;
            if (!straight(x, y, z, asideX, asideZ, true)) continue;
            aside = 2 * WHILE;
            return true;
        }
        return false;
    }
}
