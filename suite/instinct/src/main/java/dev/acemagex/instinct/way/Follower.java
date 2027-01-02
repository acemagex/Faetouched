package dev.acemagex.instinct.way;

import java.util.ArrayList;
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
    static final double THERE = 0.2;
    private static final double EXACT = 0.05;
    /** How far it may stray from its line while it turns, and from how many degrees off on it turns where it stands. */
    private static final double STRAYS = 0.25;
    private static final double TURNS = 60;
    /** So near it must come to the end where the ground beside that is another: a hair of its box may still lie on a block two higher. */
    private static final double HAIR = 0.01;
    /** So many sixteenths over its ground it is in the air. */
    private static final int AIR = 1;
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
    /** Ticks without coming any nearer to the end, and degrees turned meanwhile, from which on it is stuck whatever it does. */
    private static final int NOWHERE = 200;
    private static final double ROUND = 720;
    /** It jumps so many ticks before it comes to a ledge: the game has lifted it by a whole block in the third. A placeholder. */
    private static final double BEFORE = 2;
    /** So many ticks it tries to come up a ledge, and so many more for each block of that: in deep water it rises slowly. */
    private static final int TRIES_UP = 45;
    private static final int TRIES_MORE = 10;
    /** Two legs that meet in fewer degrees go straight on; and how far apart, in blocks, the ground ahead is looked at for how steep it is. */
    private static final double CORNER = 20;
    private static final double PART = 0.5;
    /** Under water so near is there; and where it gets back to its line, in blocks on from the nearest point of it. */
    private static final double NEAR = 0.25;
    private static final double[] ONTO = {1, 0.5, 0, -0.5};

    /** From so near a move, or twice as far as that begins before the edge, it looks whether it can go straight to where that is, every so many ticks; and a leg leads straight into a move if that goes on within so many degrees of it. */
    private static final double RUNS = 12;
    private static final int TRIES = 5;
    private static final double INTO = 30;

    private Floors land;
    private Body body;
    private Going going;
    private Sweep sweep;
    /** Whether its way leads out of deep water. */
    private final boolean adrift;
    private List<Leg> legs;
    private boolean leads;
    /** Blocks from the end of each leg to the end of the route. */
    private double[] rest;
    private double rad;

    /** The leg it is on; -1 before the first tick. */
    private int at = -1;
    /** A move is just over: it goes on with whichever of the legs after it leads on from where that left it. */
    private boolean landed;
    /** The move of which it was settled where its run-up begins, and how many blocks before the edge that is. */
    private Leg runs;
    private double before;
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
    /** Whether it is to jump, or to rise where it is in water; and the ticks for which it has been at the foot of the ledge that it is on now. */
    private boolean jumps;
    private int below;
    /** Blocks it goes up in this tick, less than 0 for down; not a number where its height is not its own to say. Whether it floats where it is; and whether it was afloat as it came to the bank it is on now. */
    private double rise = Double.NaN;
    private boolean floats;
    private boolean heaves;
    /** It lifts itself out of the water in this tick, higher than it floats. */
    private boolean lifts;
    /** It is in water, with something over it that keeps it from going straight up. */
    private boolean roofed;
    /** The room it has where it is, which may be in the air, and over the ground where it goes next, in blocks. */
    private double room;

    // where it aims
    private double aimX;
    private double aimZ;
    private int aimY;
    /** Where it aimed last. Every step it takes leaves it a straight way there, so there it can go when the turn took it where it can go nowhere else. */
    private double keptX = Double.NaN;
    private double keptZ;
    private int keptY;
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
    /** The least of the route there ever was before it; the ticks since, but for those it turned in, and the degrees it turned. */
    private double nearest = Double.MAX_VALUE;
    private int idle;
    private double spun;
    /** Where it looked in the last tick. */
    private double looked = Double.NaN;
    /** The most it can go in this tick. */
    private double most = Double.MAX_VALUE;

    /** @param ask what the route was looked for with: the ways and the pace that the body may go now */
    public Follower(final Floors land, final Body body, final Search.Ask ask, final Route route) {
        this.land = land;
        this.body = body;
        going = new Going(body, ask.ways(), ask.pace(), ask.area()); // it leaves its way by a little: not over the edge
        adrift = route.adrift();
        sweep = sweeps();
        legs = new ArrayList<>(route.legs());
        leads = route.found();
        measure();
        rad = Math.toRadians(body.turn);
        remains = legs.isEmpty() ? 0 : rest[0] + legs.get(0).length();
    }

    private Sweep sweeps() {
        final Sweep s = new Sweep(land, going);
        s.adrift = adrift;
        return s;
    }

    private void measure() {
        rest = new double[legs.size() + 1];
        for (int i = legs.size() - 2; i >= 0; i--) rest[i] = rest[i + 1] + legs.get(i + 1).length();
    }

    /** The same right from where it is, at x, z: what it came on since the last tick is counted before it forgets the leg it is on. */
    void turnsOff(final Floors over, final double x, final double z, final List<Leg> then) {
        if (leg() != null) remains = Math.hypot(leg().x1() - x, leg().z1() - z) + rest[at];
        turnsOff(over, -1, 0, then);
    }

    /**
     * The rest of its route is another from now on, and leads all the way: where it was going has moved. It goes on counting as if that
     * had always been its route, so that whoever does not come on is still found out, however often this happens.
     *
     * @param over  the map it goes over from now on
     * @param from  the leg it leaves the old route on, -1 for right from where it is
     * @param along how far along that, where its ground was looked at, and no nearer than where it is
     * @param then  the legs from there on
     */
    void turnsOff(final Floors over, final int from, final double along, final List<Leg> then) {
        final double before = remains;
        final double onLeg = leg() == null ? 0 : remains - rest[at];
        final List<Leg> all = new ArrayList<>();
        double less = 0;
        boolean anew = from < 0 || at < 0;
        if (from >= 0) {
            all.addAll(legs.subList(0, from));
            final Leg until = legs.get(from).until(along);
            if (until != null) all.add(until);
            if (from == at) less = legs.get(from).far() - along;
            anew |= from == at && until == null;
        } else if (at > 0) at = 0;
        all.addAll(then);
        legs = all;
        leads = true;
        measure();
        final int on = Math.min(Math.max(0, at), legs.size());
        remains = rest[on] + (on == legs.size() ? 0 : anew ? legs.get(on).length() : Math.max(0, onLeg - less));
        final double more = remains - before;
        was += more;
        nearest += more; // the first of all is beyond all sums
        helped += more;
        back = -1;
        cut = -1;
        if (over == land) return;
        land = over;
        sweep = sweeps();
    }

    /** It may go at another pace from now on, by the same way. False where that has no room for it: then it needs another. */
    boolean paces(final Search.Ask ask) {
        final List<Leg> then = at(ask);
        if (then == null) return false;
        legs = then;
        going = new Going(body, ask.ways(), ask.pace(), ask.area());
        sweep = sweeps();
        return true;
    }

    /** Its legs from where it is, each as fast as it may go there at the pace it is asked for; null where one has no room for that, or where nobody noted what is too steep for it. */
    List<Leg> at(final Search.Ask ask) {
        final Going now = new Going(body, ask.ways(), ask.pace(), ask.area());
        if (now.speed <= 0 || going.steep == going.speed && now.steep < now.speed) return null;
        final List<Leg> out = new ArrayList<>(legs);
        for (int i = Math.max(0, at); i < out.size(); i++) {
            final Leg l = out.get(i);
            if (!goes(l)) continue; // whoever plays that says how fast
            if (!l.way().foot && !dips(l)) {
                out.set(i, l.over(now.speed));
                continue;
            }
            final int room = (int) Math.round(l.room() * Floors.BLOCK);
            final byte how = now.how(l.way());
            double pace = now.speed(room, false, how);
            if (pace <= 0) return null;
            if (l.pace() < going.speed(room, false, how) - 1e-9) pace = Math.min(pace, l.pace()); // slower than its roof makes it: it is steep, or lies beside a slow one
            out.set(i, l.at(pace));
        }
        return out;
    }

    /** Its route, and the leg of it that it is on, -1 before the first tick. */
    List<Leg> legs() {
        return legs;
    }

    int at() {
        return at;
    }

    /** Ticks that what is left of its route takes, with those legs for its own: the same at another pace. */
    double ticks(final List<Leg> legs) {
        double t = 0;
        for (int i = Math.max(0, at); i < legs.size(); i++) t += legs.get(i).ticks() * (i == at && legs.get(i).length() > 1e-6 ? Math.min(1, (remains - rest[at]) / legs.get(i).length()) : 1);
        return t;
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

    /** Whether it jumps in this tick if it stands on the ground, or rises if it is in water: a ledge is right before it. */
    public boolean jumps() {
        return jumps;
    }

    /** How many blocks up it goes in this tick, less than 0 for down: for one that swims, in water or as it heaves itself out of that. Not a number for any other, whose height is the game's. */
    public double rise() {
        return rise;
    }

    /** Whether it goes up by that out of the water: higher than it floats. */
    public boolean lifts() {
        return lifts;
    }

    /** The pace whose box it takes there: the highest that fits under the roof, of those as fast as it goes, so nobody stoops for going slowly; the lowest if none fits. */
    public Body.Pace pose() {
        Body.Pace fits = null;
        Body.Pace low = body.paces.get(0);
        for (int i = 0; i < going.paces(); i++) { // from the slowest
            final Body.Pace p = body.paces.get(i);
            if (p.high() < low.high()) low = p;
            if (p.high() > room + 1e-6) continue;
            if (fits == null || fits.speed() < pace - 1e-6 || p.high() > fits.high()) fits = p;
        }
        return fits == null ? low : fits;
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

    /** The move is over: it goes on from where that left it. It may have begun before the body stood right before it. */
    public void crossed() {
        final Leg move = move();
        if (move == null) return;
        at = legs.indexOf(move) + 1;
        landed = true;
        back = -1;
        fresh();
    }

    /** The next move of its way, played as one: the one it stands before, or a later one; null for none. */
    Leg move() {
        for (int i = Math.max(0, at); i < legs.size(); i++) if (!goes(legs.get(i))) return legs.get(i);
        return null;
    }

    /** Blocks of its way to where that move leaves the ground, as it was after the last tick; more than any for none. */
    double toMove() {
        final Leg move = move();
        if (move == null) return Double.MAX_VALUE;
        final int i = legs.indexOf(move);
        return Math.max(0, remains - rest[i] - move.far()) + (move == runs ? before : 0);
    }

    /** Whether it goes straight into that move, on the last leg before it; or stands before it. */
    boolean straightIn() {
        final Leg on = leg();
        final Leg move = move();
        if (on == null || move == null) return false;
        if (on == move) return true;
        if (legs.get(at + 1) != move || !on.way().foot) return false;
        final double dot = (on.x1() - on.x0()) * (move.x1() - move.x0()) + (on.z1() - on.z0()) * (move.z1() - move.z0());
        return dot >= Math.cos(Math.toRadians(INTO)) * on.far() * move.far();
    }

    /** It did not go in this tick, for whoever plays the next move had it stand: that tick does not count as one in which it did not come on. */
    void held() {
        told = Math.max(0, told - pace);
        since = Math.max(0, since - 1);
        idle = Math.max(0, idle - 1);
        pace = 0;
    }

    /** Whether a body there is nearer to where its next move ends than to the edge where that leaves the ground. */
    boolean across(final double x, final double y, final double z) {
        final Leg move = move();
        if (move == null) return false;
        final double part = move == runs ? before / Math.max(1e-6, move.far()) : 0;
        return off(move.x1() - x, move.y1() - y, move.z1() - z) < off(move.x(part * move.far()) - x, move.y0() - y, move.z(part * move.far()) - z);
    }

    private static double off(final double x, final double y, final double z) {
        return x * x + y * y + z * z;
    }

    /** It is in another box from now on. False where its way may not have the room for that: then it needs another. */
    boolean wears(final Body now, final Search.Ask ask) {
        final Going next = new Going(now, ask.ways(), ask.pace(), ask.area());
        for (int i = Math.max(0, at); i < legs.size(); i++) if (legs.get(i).room() * Floors.BLOCK < next.low) return false;
        body = now;
        going = next;
        sweep = sweeps();
        rad = Math.toRadians(body.turn);
        return true;
    }

    /** A cube of the map it came upon that is missing, x, y and z in cubes, or null. Where its next step would lead there, it stands until it is given. */
    public int[] wants() {
        return wants < 0 ? null : new int[] {land.cubeX(wants), land.cubeY(wants), land.cubeZ(wants)};
    }

    /** One tick: where the body is now, and where it looks. */
    public Now tick(final double x, final double y, final double z, final double looks) {
        return tick(x, y, z, looks, Double.MAX_VALUE);
    }

    /** @param able the most it can go in this tick, more than 0, where something slows it: else it would be told more than it can do, and be taken for stuck */
    public Now tick(final double x, final double y, final double z, final double looks, final double able) {
        most = able;
        yaw = looks;
        wants = -1;
        jumps = false;
        rise = Double.NaN;
        floats = false;
        roofed = false;
        if (why != Why.NONE) return asks(why);
        if (!Double.isFinite(x + y + z + looks)) return asks(Why.LOST);
        final double turned = Double.isNaN(looked) ? 0 : Math.abs(Math.IEEEremainder(looks - looked, 360));
        looked = looks;
        spun += turned;
        if (pace > 0 || turned < 1e-6) idle++;
        if (at < 0 && !legs.isEmpty() && dips(legs.get(0))) {
            at = 0;
            fresh();
        }
        if (leg() != null && dips(leg())) {
            final Now now = dips(x, y, z);
            if (now != null) return now;
        }
        final boolean was = lifts;
        lifts = false;
        final int feet = ground(x, y, z);
        if (wants >= 0) return waits();
        if (roofed) return asks(Why.LOST);
        floats |= was && sweep.floats; // on its way up a bank that is higher than the water
        if (feet == Floors.NONE) { // nothing under it: on to where its leg ends, at the pace it has, until it lands
            if (at < 0 || ++air >= FALLS) return asks(Why.LOST);
            if (leg() != null) toward(leg().x1() - x, leg().z1() - z, heaves ? y < leg().y1() ? 0 : Math.min(leg().pace(), most) : pace); // in the air nothing slows it
            if (leg() != null && leg().way() instanceof Ways.Jump) {
                below++;
                jumps = y < leg().y1();
                if (heaves) lifts(leg().y1() - y);
            }
            return Now.GOES;
        }
        air = 0;
        if (floats) { // it lies as deep in the water as it floats, or comes back to that
            final double off = feet / 16.0 - y;
            rise = Math.max(-body.swim.down(), Math.min(body.swim.up(), off));
        }
        if (sweep.adrift && sweep.water <= sweep.top && legs.stream().skip(Math.max(0, at)).noneMatch(l -> l.way() instanceof Ways.Wade)) sweep.adrift = false; // out for good: it keeps out of deep water as ever
        course = looks;
        pace = 0;
        shuffles = false;
        if (at < 0 || landed) join(x, feet, z);
        runsUp(x, feet, z);
        Leg leg;
        double left;
        while (true) {
            if (at >= legs.size()) return leads ? ends(x, feet, z) ? Now.THERE : asks(Why.LOST) : asks(Why.SHORT);
            leg = legs.get(at);
            if (dips(leg)) {
                final Now now = dips(x, y, z);
                if (now != null) return now;
                continue;
            }
            if (!goes(leg)) {
                final double aside = Math.hypot(leg.x0() - x, leg.z0() - z);
                if (aside <= THERE && Math.abs(feet - leg.ground(0)) <= going.step) return crosses(leg, looks);
                if (aside <= EARLY && returns(x, feet, z, leg)) continue; // a little aside before its move: first to where that begins
                return wants >= 0 ? waits() : asks(Why.LOST);
            }
            if (!leg.way().foot && astray(leg, x, feet, z)) {
                if (wants < 0 && Math.hypot(leg.x0() - x, leg.z0() - z) <= EARLY && returns(x, feet, z, leg)) continue;
                return wants >= 0 ? waits() : asks(Why.LOST);
            }
            left = Math.hypot(leg.x1() - x, leg.z1() - z);
            if (left < (at + 1 < legs.size() ? dips(legs.get(at + 1)) ? THERE : EXACT : ends(x, feet, z) ? THERE : HAIR) || at + 1 < legs.size() && legs.get(at + 1).way().foot && beyond(left, x, feet, z)) {
                if (leg.way() instanceof Ways.Drop && y > leg.y1() + 0.5) break; // still in the air
                at++;
                below = 0;
                heaves = false;
                back = -1;
                continue;
            }
            break;
        }
        remains = left + rest[at];
        if (nowhere()) return asks(Why.STUCK);
        if (cut < 0 && ticks++ % EVERY == 0) look(leg, x, z);
        if (cut >= 0 && remains <= cut) return asks(Why.CHANGED);
        if (leg.way() instanceof Ways.Drop) return drops(leg, x, feet, z);
        if (leg.way() instanceof Ways.Jump) return jumps(leg, x, y, feet, z);

        double toX = leg.x1();
        double toZ = leg.z1();
        exact = true;
        if (aside == 0 && !comesOn() && !stepsAside(leg, x, feet, z)) return asks(Why.STUCK);
        if (aside > 0) {
            aside--;
            toX = asideX;
            toZ = asideZ;
            shuffles = true;
            if (Math.hypot(toX - x, toZ - z) < THERE) aside = 0;
            if (aside == 0) fresh();
        } else if (aim(leg, x, feet, z)) {
            toX = keptX = aimX;
            toZ = keptZ = aimZ;
            keptY = aimY;
        } else if (wants >= 0) return waits();
        else return ++off > WAITS ? asks(Why.LOST) : Now.GOES;

        final double gap = Math.hypot(toX - x, toZ - z);
        final double want = shuffles ? turned(leg.x1() - leg.x0(), leg.z1() - leg.z0(), looks) : turned(toX - x, toZ - z, looks);
        yaw = turns(want);
        course = yaw;
        final double angle = Math.toRadians(Math.abs(want));
        if (shuffles) toward(toX - x, toZ - z, Math.min(body.paces.get(0).speed(), most));
        else if (Math.abs(want) <= TURNS) {
            pace = Math.min(leg.pace(), most);
            if (left < 1 && at + 1 < legs.size()) pace = Math.min(pace, legs.get(at + 1).pace());
            // on the circle it turns in it must still come to where it aims, and stay by its line
            pace = Math.min(pace, gap * rad / (2 * Math.max(0.01, Math.sin(angle))));
            pace = Math.min(pace, STRAYS * rad / Math.max(1e-4, 1 - Math.cos(angle)));
            if (exact) pace = Math.min(pace, Math.max(gap, 0.01));
        }
        if (pace > 0) {
            // it turns on a circle, so where it goes is not where it aims: never off an edge, nor to where it could not go on from
            final int high = (int) Math.floor(y * Floors.BLOCK + 0.5);
            sweep.reach = floats ? Math.max(high, feet) : high > feet + AIR ? high : feet + going.step; // the game takes one step up in a move, and none in the air or in water
            boolean can = steps(x, feet, z);
            if (floats && can && sweep.lifts != Floors.NONE) lifts(sweep.lifts / 16.0 - y);
            else if (floats && can && !sweep.floats && sweep.y > feet) lifts(sweep.y / 16.0 - y); // it is over that by now: not down again before it stands there
            if (can && sweep.reaches < pace) {
                pace = sweep.reaches;
                can = steps(x, feet, z);
            }
            strict = !can;
            can = can && (shuffles || Math.abs(want) <= body.turn || goesOn(x, z, toX, toZ));
            if (!can && !shuffles && sweep.wants < 0) { // straight there then, as it stands
                toward(toX - x, toZ - z, Math.min(body.paces.get(0).speed(), most));
                can = steps(x, feet, z);
                if (can) pace = Math.min(pace, sweep.reaches);
            }
            sweep.reach = Integer.MAX_VALUE;
            if (can) {
                off = 0;
                room = Math.min(room, sweep.least / 16.0);
            } else {
                if (sweep.wants >= 0) return waits();
                pace = 0;
                if (yaw == looks && ++off > WAITS) return asks(Why.LOST);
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

    /** What is hardest of the next stretch of its way. */
    public enum Ahead {
        OPEN,
        /** It rises or falls too much to run. */
        STEEP,
        /** It goes round something. */
        ROUND
    }

    /**
     * What lies ahead of where it was in the last tick, as far as the next edge or move.
     *
     * @param far how many blocks ahead a corner counts
     * @param was whether it was steep the last time: then it is until fewer than {@link Line.Steep#level} blocks of it are left
     */
    public Ahead ahead(final double far, final Line.Steep steep, final boolean was) {
        if (leg() == null || !leg().way().foot) return Ahead.OPEN;
        final List<Integer> high = new ArrayList<>(); // the ground every half block from here on
        double s = Math.max(0, leg().far() - (remains - rest[at]));
        double gone = 0;
        for (int i = at; i < legs.size() && legs.get(i).way().foot; i++) {
            final Leg l = legs.get(i);
            if (i > at && gone <= far && bends(legs.get(i - 1), l)) return Ahead.ROUND;
            for (; s <= l.far(); s += PART) high.add(l.ground(s));
            gone += l.far() - (i == at ? l.far() - (remains - rest[at]) : 0);
            s -= l.far();
            if (gone > Math.max(far, steep.ahead() + steep.within())) break;
        }
        final int within = (int) Math.round(Math.min(steep.within(), 1e3) / PART);
        for (int i = 0; i < high.size() && i * PART <= steep.ahead(); i++) {
            final int climb = Math.abs(high.get(Math.min(high.size() - 1, i + within)) - high.get(i));
            if (climb >= steep.rise() * Floors.BLOCK || i == 0 && was && climb >= steep.level() * Floors.BLOCK && climb > 0) return Ahead.STEEP;
        }
        return Ahead.OPEN;
    }

    /** Whether two legs meet in a corner, and not only where the ground or the roof is another. */
    private static boolean bends(final Leg a, final Leg b) {
        final double dot = (a.x1() - a.x0()) * (b.x1() - b.x0()) + (a.z1() - a.z0()) * (b.z1() - b.z0());
        return dot < Math.cos(Math.toRadians(CORNER)) * a.far() * b.far();
    }

    /** Goes straight that way, wherever it looks. */
    private void toward(final double dx, final double dz, final double by) {
        final double gap = Math.hypot(dx, dz);
        pace = Math.min(by, gap);
        if (gap > 1e-6) course = yaw + turned(dx, dz, yaw);
    }

    /** Where it looks after it has turned as far as it can in a tick. */
    private double turns(final double want) {
        return yaw + Math.max(-body.turn, Math.min(body.turn, want));
    }

    /** Whether the way it goes in this tick can be gone. */
    private boolean steps(final double x, final int y, final double z) {
        final double way = Math.toRadians(course);
        return straight(x, y, z, x - Math.sin(way) * pace, z + Math.cos(way) * pace, false);
    }

    /** Whether it can still go straight to where it aims from where the step swept last takes it. */
    private boolean goesOn(final double x, final double z, final double toX, final double toZ) {
        final double way = Math.toRadians(course);
        final int least = sweep.least;
        final boolean can = straight(x - Math.sin(way) * pace, sweep.y, z + Math.cos(way) * pace, toX, toZ, false);
        sweep.least = least;
        return can;
    }

    /** It stands until the cube that is missing is given. */
    private Now waits() {
        pace = 0;
        return idle > NOWHERE ? asks(Why.STUCK) : Now.GOES;
    }

    /** Whether it has come no nearer to the end for so long that it never will. */
    private boolean nowhere() {
        if (remains < nearest - 0.1) {
            nearest = remains;
            idle = 0;
            spun = 0;
        }
        return idle > NOWHERE || spun > ROUND;
    }

    /** Whether it is where the route ends: after a move it may not be. */
    private boolean ends(final double x, final int y, final double z) {
        if (legs.isEmpty()) return true;
        final Leg last = legs.get(legs.size() - 1);
        return Math.hypot(last.x1() - x, last.z1() - z) <= 1 && Math.abs(y - last.ground(last.far())) <= going.step;
    }

    /**
     * Whether it was thrown off the line of a jump or a fall, between which and its end nobody looks at the ground. Not where it can go
     * straight to that end, nor beside that line within a block of clear ground: a current or a crowd that pushes it there all the while
     * would send it back for ever.
     */
    private boolean astray(final Leg leg, final double x, final int y, final double z) {
        final double along = leg.along(x, z);
        final double off = Math.hypot(leg.x(along) - x, leg.z(along) - z);
        if (off <= THERE || straight(x, y, z, leg.x1(), leg.z1(), false) && level(leg, leg.far())) return false;
        return !(along > 0 && off <= 1 && straight(x, y, z, leg.x(along), leg.z(along), false));
    }

    /** Off an edge: straight to where it lands, all the way down. */
    private Now drops(final Leg leg, final double x, final int y, final double z) {
        if (y - leg.ground(leg.far()) > going.step && !lands(leg)) return wants >= 0 ? waits() : asks(Why.CHANGED);
        off = 0;
        final double want = turned(leg.x1() - leg.x0(), leg.z1() - leg.z0(), yaw);
        yaw = turns(want);
        if (Math.abs(want) <= TURNS) toward(leg.x1() - x, leg.z1() - z, Math.min(leg.pace(), most));
        return Now.GOES;
    }

    /** Up a ledge: to its foot, off the ground shortly before that, and straight on to where it lands. */
    private Now jumps(final Leg leg, final double x, final double y, final int feet, final double z) {
        final boolean under = leg.ground(leg.far()) - feet > going.step;
        if (under && ++below > TRIES_UP + TRIES_MORE * (leg.y1() - leg.y0())) return asks(Why.STUCK);
        off = 0;
        final double want = turned(leg.x1() - leg.x0(), leg.z1() - leg.z0(), yaw);
        yaw = turns(want);
        if (Math.abs(want) > TURNS) return Now.GOES;
        toward(leg.x1() - x, leg.z1() - z, Math.min(leg.pace(), most));
        if (!under) return Now.GOES;
        final double far = Math.max(1e-6, Math.hypot(leg.x1() - x, leg.z1() - z));
        final double ahead = Math.min(1, pace * BEFORE / far);
        heaves |= floats;
        jumps = y * Floors.BLOCK > feet + AIR || !straight(x, feet, z, x + (leg.x1() - x) * ahead, z + (leg.z1() - z) * ahead, false);
        if (jumps && heaves) {
            lifts(leg.y1() - y);
            if (y < leg.y1() && !steps(x, feet, z)) pace = 0; // up first: the game throws one up that swims against a bank
        }
        return wants >= 0 ? waits() : Now.GOES;
    }

    /** The ground it stands on, or comes down on within a stride or so; NONE if there is none so near. For one that swims the surface is one, and where it is beneath that in open water it counts as being there, and rises. */
    private int ground(final double x, final double y, final double z) {
        final int feet = (int) Math.round(y * Floors.BLOCK);
        if (!sweep.under(x, z, feet + Floors.BLOCK / 4, going.step + Floors.BLOCK / 2, going.tall)) {
            wants = sweep.wants;
            return feet;
        }
        if (going.draft > 0 && !sweep.floats && sweep.water - feet > going.draft) {
            final int up = sweep.depths().surface(x, z, feet);
            if (sweep.depths().wants >= 0) wants = sweep.depths().wants;
            else if (up == Floors.NONE) roofed = true;
            else if (!sweep.under(x, z, up, 0, going.tall)) wants = sweep.wants;
            if (wants >= 0 || roofed) return feet;
        }
        floats = sweep.floats && feet < sweep.water;
        room = sweep.roof / 16.0 - Math.max(y, sweep.top / 16.0);
        return sweep.top;
    }

    /** Whether it goes that leg itself, a tick at a time: on foot, off an edge, or up one. Any other is a move to be played. */
    private static boolean goes(final Leg leg) {
        return leg.way().foot || dips(leg) || leg.way() instanceof Ways.Drop || leg.way() instanceof Ways.Jump;
    }

    /** Up out of the water, so many blocks at the most; where it is that high it stays so, and does not sink. */
    private void lifts(final double most) {
        rise = Math.max(0, Math.min(Ways.Swim.HEAVES, most + HAIR));
        lifts = true;
    }

    private static boolean dips(final Leg leg) {
        return leg.way() instanceof Ways.Under;
    }

    /**
     * Under water: straight on to where its leg ends, up or down as well, and round a corner once it can go straight on. It looks at the
     * water before it in every tick. Null once the leg it is on is none of these any more: then it is at the surface.
     */
    private Now dips(final double x, final double y, final double z) {
        final Depths water = sweep.depths();
        pace = 0;
        course = yaw;
        back = -1;
        Leg leg = leg();
        for (; leg != null && dips(leg); leg = leg()) {
            final double left = Math.sqrt(off(leg.x1() - x, leg.y1() - y, leg.z1() - z));
            final Leg next = at + 1 < legs.size() ? legs.get(at + 1) : null;
            if (left > NEAR && !(next != null && dips(next) && left < EARLY && Ways.Under.sunken((int) Math.round(leg.y1() * Floors.BLOCK)) && water.line(x, y, z, next.x1(), next.y1(), next.z1()))) break;
            at++;
            fresh();
        }
        if (leg == null) return leads ? Now.THERE : asks(Why.SHORT);
        if (!dips(leg)) return null;
        final double left = Math.sqrt(off(leg.x1() - x, leg.y1() - y, leg.z1() - z));
        remains = left + rest[at];
        if (nowhere() || !comesOn()) return asks(Why.STUCK);
        room = leg.room();
        // where it is aside of its line, to a point of that from where it can go on
        double toX = leg.x1();
        double toY = leg.y1();
        double toZ = leg.z1();
        final double far = Math.max(1e-6, leg.length());
        final double along = ((x - leg.x0()) * (toX - leg.x0()) + (y - leg.y0()) * (toY - leg.y0()) + (z - leg.z0()) * (toZ - leg.z0())) / far;
        boolean can = open(water, x, y, z, toX, toY, toZ, left);
        for (int i = 0; i < ONTO.length && !can && wants < 0; i++) {
            final double s = Math.max(0, Math.min(1, (along + ONTO[i]) / far));
            toX = leg.x0() + (leg.x1() - leg.x0()) * s;
            toY = leg.y0() + (leg.y1() - leg.y0()) * s;
            toZ = leg.z0() + (leg.z1() - leg.z0()) * s;
            final double gap = Math.sqrt(off(toX - x, toY - y, toZ - z));
            can = gap > HAIR && open(water, x, y, z, toX, toY, toZ, gap);
        }
        rise = 0;
        if (wants >= 0) return waits();
        if (!can && y > Math.max(leg.y0(), leg.y1()) + NEAR) { // it is still coming down into the water
            rise = -body.swim.down();
            return ++air >= FALLS ? asks(Why.LOST) : Now.GOES;
        }
        air = 0;
        if (!can) return ++off > WAITS ? asks(Why.LOST) : Now.GOES;
        off = 0;
        final double flat = Math.hypot(toX - x, toZ - z);
        final double up = toY - y;
        if (flat > NEAR) {
            final double want = turned(toX - x, toZ - z, yaw);
            yaw = turns(want);
            if (Math.abs(want) > TURNS) return Now.GOES; // it turns first
        }
        final double takes = Math.max(1, Math.max(flat / Math.min(leg.pace(), most), up > 0 ? up / body.swim.up() : -up / body.swim.down()));
        toward(toX - x, toZ - z, flat / takes);
        rise = up / takes;
        told += Math.hypot(pace, rise);
        since++;
        return Now.GOES;
    }

    /** Whether the next blocks of the way to a point so far off are open water. */
    private boolean open(final Depths water, final double x, final double y, final double z, final double toX, final double toY, final double toZ, final double far) {
        final double s = Math.min(1, LOOKS / far);
        final boolean is = water.line(x, y, z, x + (toX - x) * s, y + (toY - y) * s, z + (toZ - z) * s);
        if (water.wants >= 0) wants = water.wants;
        return is;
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
    private Now crosses(final Leg leg, final double looks) {
        remains = leg.far() + rest[at];
        if (nowhere()) return asks(Why.STUCK);
        final double want = turned(leg.x1() - leg.x0(), leg.z1() - leg.z0(), looks);
        if (Math.abs(want) < 1) {
            if (!lands(leg)) return wants >= 0 ? waits() : asks(Why.CHANGED);
            idle = 0; // how long it stands there is for whoever plays that to say
            return Now.CROSSES;
        }
        yaw = turns(want);
        return Now.GOES;
    }

    /** Puts a way before a move, from where it is to where that begins, if it can go straight there. */
    private boolean returns(final double x, final int y, final double z, final Leg move) {
        if (!straight(x, y, z, move.x0(), move.z0(), false) || !level(move, 0)) return false;
        final List<Leg> there = new ArrayList<>();
        sweep.legs(x, z, move.x0(), move.z0(), there);
        legs.addAll(at, there);
        measure();
        back = -1;
        return true;
    }

    /** Whether the body can still stand where a move ends; false too where a cube is missing. */
    private boolean lands(final Leg leg) {
        final int ground = leg.ground(leg.far());
        if (sweep.under(leg.x1(), leg.z1(), ground + going.step, 2 * going.step, going.tall)) return sweep.top == ground && sweep.stands();
        wants = sweep.wants;
        return false;
    }

    /**
     * Before a move that begins with a run-up, that is where it goes, and not to the edge: straight there from where it is, once it
     * is near; or from the edge back, where it came along that.
     */
    private void runsUp(final double x, final int y, final double z) {
        final Leg move = move();
        if (move == null || move == runs || move.way().begins() <= 0) return;
        final int i = legs.indexOf(move);
        if (i > at + 1 || i == at + 1 && (!legs.get(at).way().foot || ticks % TRIES != 0 || Math.hypot(move.x0() - x, move.z0() - z) > Math.max(RUNS, 2 * move.way().begins()))) return;
        final double far = Math.max(1e-6, move.far());
        final double bx = move.x0() - (move.x1() - move.x0()) / far * move.way().begins();
        final double bz = move.z0() - (move.z1() - move.z0()) / far * move.way().begins();
        final boolean can = straight(x, y, z, bx, bz, false);
        final int ground = sweep.y;
        // where there is no room for that it begins at the edge after all
        if (!can || Math.abs(ground - move.ground(0)) > going.step) {
            if (i > at || wants >= 0) return;
            runs = move;
            before = 0;
            return;
        }
        final List<Leg> there = new ArrayList<>();
        sweep.legs(x, z, bx, bz, there);
        runs = new Leg(move.way(), bx, ground / 16.0, bz, move.x1(), move.y1(), move.z1(), move.pace(), move.ticks(), move.room(), new int[] {ground, move.ground(move.far())});
        before = move.way().begins();
        legs.set(i, runs);
        if (i > at) legs.remove(at);
        legs.addAll(at, there);
        measure();
        back = -1;
        cut = -1;
        final double more = legs.get(at).far() + rest[at] - remains;
        remains += more;
        nearest += more; // the way back for its run-up is no way that it did not come on
        helped += more;
        fresh();
    }

    /** The body may have gone on while its route was looked for, or a move have left it elsewhere: it goes on with the farthest leg whose end it can go straight to. */
    private void join(final double x, final int y, final double z) {
        at = Math.max(0, at);
        landed = false;
        final int from = at;
        double far = 0;
        for (int i = from; i < legs.size() && legs.get(i).way().foot && far < JOINS; i++) {
            far += legs.get(i).far();
            if (i > from && straight(x, y, z, legs.get(i).x1(), legs.get(i).z1(), true) && level(legs.get(i), legs.get(i).far())) at = i;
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
        aimY = on.ground(s);
        exact = i == at && s >= on.far();
        if (i == at && onLine) return true; // the line was swept when the route was found, and is looked at again as it goes
        if (straight(x, y, z, aimX, aimZ, i > at) && level(on, s)) return true;
        exact = true;
        aimX = leg.x1();
        aimZ = leg.z1();
        aimY = leg.ground(leg.far());
        if (onLine || straight(x, y, z, aimX, aimZ, false) && level(leg, leg.far())) return true;
        if (Math.hypot(keptX - x, keptZ - z) > OFF && straight(x, y, z, keptX, keptZ, false) && Math.abs(sweep.y - keptY) <= going.step) {
            aimX = keptX;
            aimZ = keptZ;
            aimY = keptY;
            return true;
        }
        shuffles = true;
        for (final double by : BACK) {
            final double spot = leg.looked(along + by);
            aimX = leg.x(spot);
            aimZ = leg.z(spot);
            if (!straight(x, y, z, aimX, aimZ, false) || sweep.y != leg.ground(spot)) continue; // it must stand there as high as its line does
            aimY = leg.ground(spot);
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
            if (dips(l)) return; // under water it looks as it goes
            if (!l.way().foot) {
                if (!lands(l) && wants < 0) cut = l.far() + rest[i];
                return;
            }
            final double from = l == leg ? l.looked(l.along(x, z)) : 0;
            final double to = Math.min(l.far(), from + LOOKS - gone);
            if (to - from > 1e-3 && !straight(l.x(from), l.ground(from), l.z(from), l.x(to), l.z(to), false)) {
                if (wants < 0) cut = Math.max(0, l.far() - from - sweep.came + 1 + rest[i]);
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
