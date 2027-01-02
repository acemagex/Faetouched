package dev.acemagex.instinct.way;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * One body on its way to one goal, which may move: it has a way looked for and follows it. As the goal moves it keeps its way and
 * takes the end of it along ({@link Mends}), and looks for a whole new one only where that cannot be done, where the way has come
 * to be clearly longer than it need be, or where the land has cut it. Where a look takes long it sets out on the best way so far,
 * but takes no step on it that it cannot take back, and once the answer is there it goes over to that from where it is by then.
 * Where no way leads to the goal it goes as near as it can, stands there, and looks seldom.
 *
 * <p>It is told each tick where the body is, and says how it turns and how fast it goes, as {@link Follower} does.
 */
public final class Journey {
    /** A look for a way that somebody goes on with, a little in each tick. */
    public interface Look {
        /** The land it looks at, to be followed over as well. */
        Floors land();

        /** Puts a cube that is missing into it: x, y and z, in cubes. */
        void give(int... cube);

        /** Once a tick while a way over it is followed: the land in it may be another by now. */
        void renew();

        boolean done();

        /** The answer once it is done; null where it broke off. */
        Route route();

        /** The best way so far; null while there is none. The first call asks for it, and it is there as soon as the look had its turn. */
        Route soFar();

        /** Nobody wants it any more. */
        void stop();
    }

    /** Who begins a look. */
    public interface Looker {
        /** @param x where the body is, which its land must hold as well */
        Look look(Search.Ask ask, double x, double y, double z);
    }

    /** Where it is to go: to within so many blocks of a point, at no more than a pace of its body's (null for its fastest), by land it keeps to (null for one that goes anywhere), and by the ways it may go now (null for all its body has); with so many ticks of its breath left, if it is under water; and whether it goes not there, but {@code up} to the nearest air. */
    public record Goal(double x, double y, double z, double within, String pace, Area area, Set<String> ways, double air, boolean up) {
        public Goal(final double x, final double y, final double z, final double within, final String pace, final Area area, final Set<String> ways) {
            this(x, y, z, within, pace, area, ways, Double.MAX_VALUE, false);
        }

        /** For one that runs out of air under water at that point: from there to the nearest place where it has its head out. */
        public static Goal air(final double x, final double y, final double z, final double left) {
            return new Goal(x, y, z, 0, null, null, null, left, true);
        }

        public Goal(final double x, final double y, final double z, final double within, final String pace, final Area area) {
            this(x, y, z, within, pace, area, null);
        }

        public Goal(final double x, final double y, final double z, final double within, final String pace) {
            this(x, y, z, within, pace, null);
        }
    }

    /** How it stands. */
    public enum Now {
        /** It has not set out yet. */
        LOOKING, UNDER_WAY,
        /** It is there; or right over or under it, where no way leads nearer. */
        ARRIVED,
        /** No way leads there, and it is as near as it can come. It goes on looking now and then. */
        NO_WAY
    }

    // placeholders all, in ticks and blocks
    /** A look may take so long before it sets out on the best way so far, if that is as long as this. */
    static final int SOON = 4;
    private static final double WORTH = 1;
    /** Ticks between two whole looks: while it goes, for a body half as eager as can be; at the least, and within so many ticks of the end of a way whose goal has gone on; and after one in vain, twice as long each time up to a most. */
    private static final int EVERY = 10;
    private static final int LAST = 2;
    private static final int LEAD = 3;
    private static final int VAIN = 20;
    private static final int VAIN_MOST = 160;
    /** So far the goal may move before its way is taken along, and so much farther for each block that is left of it, for a body half as eager as can be; and so many ticks lie between two such tries. */
    private static final double MOVES = 0.5;
    private static final double MOVES_FAR = 0.1;
    private static final int TRIES = 2;
    /** Where no straight line takes its end along, a short look does that: if so much of the way is left, the goal moved no more than such a share of that, and it finds it within so many places. */
    private static final double KEEPS = 8;
    private static final double KEEPS_SHARE = 0.5;
    private static final int SHORT = 300;
    /** A way whose end was taken along is longer than it need be if it is so many blocks and such a share longer than it was, both against the straight line, when it was last looked for; and another is taken in its place if it takes less than such a share of the ticks. */
    private static final double SPARE = 4;
    private static final double LONGER = 0.25;
    private static final double CLEARLY = 0.9;
    /** At another pace it goes on by the same way at once. Only once it has held that for so many ticks does it look for a better one: a tree that goes from pace to pace, each with a best way of its own, would turn it round each time. */
    private static final int HOLDS = 12;
    /** Farther than this over the ground in one tick no body goes: somebody set it elsewhere. */
    private static final double SET = 4;
    /** That it counts as another place. */
    private static final double ELSEWHERE = 3;
    /** A place counts as nearer to the goal if it is so much nearer: else it would go to and fro. */
    private static final double NEARER = 1;
    /** Once there it stays there while the goal goes no farther off than this. */
    private static final double STAYS = 1;
    /** How much nearer than asked a way ends, so that whoever followed it is there. */
    private static final double INSIDE = 0.25;
    /** Told to go so many blocks, it does not come on where it is less than such a share of them from where its last look began, and less than so far. For so many ticks no other look begins then: its follower is about to get past what no map knows, and one that began anew would not. */
    private static final double TOLD = 0.5;
    private static final double SHARE = 0.25;
    private static final double NOT_ON = 0.9;
    private static final int HELD = 60;
    /** It has failed for good when it did so many times about the same place. */
    private static final int FAILS = 3;
    private static final double SAME = 2;
    /** Its trail is noted wherever it left a straight line by more than this: it went round corners by a hair. And so far it may have gone before the best way so far begins too far behind it. */
    private static final double BENDS = 0.005;
    private static final double GONE = 0.5;
    /** For so many ticks it looks for no way with a kind of move that came to nothing, twice as many each time that this happens again before it is there, but no more than so often; and on for as long as it and its goal are about where they were. While it goes a way round, that is until it is so far from there. */
    private static final int FORGETS = 100;
    private static final int TWICE = 2;
    private static final double AWAY = 16;

    private Body body;
    private final Looker looker;
    private Now now = Now.LOOKING;
    private int ticks;

    // the look that goes on, or null; else what the last one was for, and when it began
    private Look look;
    private Search.Ask asked;
    private int begun = -VAIN;
    /** Blocks it was told to go since. */
    private double told;
    /** Whether it has set out on the best way so far of this look, or will not. */
    private boolean guessed;
    /** Whether this look is only for the end of its way, and from where to where. */
    private boolean tail;
    private Search.Ask tailAsk;
    /** Whether its look began as one for the end of its way, and sees less than a whole one: that it finds nothing says little. */
    private boolean small;
    /** Where it has been since that look began, x and z: where it began, each bend, and where it is now. */
    private final List<double[]> trail = new ArrayList<>();
    /** When it may look again, and how long it waited after the last one in vain. */
    private int again;
    private int wait;

    // the way it is on: null while it stands
    private Follower follower;
    private Look over;
    private Search.Ask to;
    /** The pace that it was last looked for with; the one it is told, and since when. */
    private String sought;
    private String paced;
    private int pacedAt;
    /** The pace that its way is gone at now, which may be another: whether that was looked into, and whether the way has no room for the one it is told, or may be too steep for it. */
    private String gone;
    private boolean weighed;
    private boolean tight;
    private Route.Why end;
    private boolean guess;
    /** Whether its end was taken along since it was looked for, whether that could not be done the last time, and when and for where that was tried. */
    private boolean mended;
    private boolean lost;
    private int tried;
    private Goal triedFor;
    /** How many times as long as the straight line its way was, when it was last looked for or shorter since. */
    private double winds = 1;

    // once it is there: how far off that was where no way led nearer, else 0; and its own height and the goal's
    private double beside;
    private double thereY;
    private double goalY;
    // where it was in the last tick; not a number before the first, and while a move is played
    private double wasX = Double.NaN;
    private double wasZ;
    // where it failed last, and how often
    private double failX = Double.NaN;
    private double failZ;
    private int fails;

    /** The ways that its last look, and the way it is on, were allowed by whoever sent it. */
    private Set<String> askedBy;
    private Set<String> toBy;
    /** Kinds of moves that came to nothing; how often that happened since it was last there; and the last time, where it stood or waits since, and where it was going. */
    private final Set<String> refused = new HashSet<>();
    private int refusals;
    private int refusedAt;
    private double refusedX;
    private double refusedZ;
    private double refusedY;
    private Goal refusedFor;
    /** Whether a way round leads there since: it does not turn back near where that was. */
    private boolean round;

    private double yaw;
    private double course;
    private double pace;
    private boolean steep;
    private boolean ready;
    private boolean jumps;
    private double rise = Double.NaN;
    private boolean lifts;

    public Journey(final Body body, final Looker looker) {
        this.body = body;
        this.looker = looker;
    }

    public Now now() {
        return now;
    }

    /** Where the body looks from this tick on, which way it goes, both as the game's yaw, and how many blocks. */
    public double yaw() {
        return yaw;
    }

    public double course() {
        return course;
    }

    public double pace() {
        return pace;
    }

    /** Whether it is to jump in this tick if it stands on the ground, or to rise if it is in water: {@link Follower#jumps}. */
    public boolean jumps() {
        return jumps;
    }

    /** Blocks it goes up in this tick, for one that swims: {@link Follower#rise}. Not a number where it says nothing of that. */
    public double rise() {
        return rise;
    }

    /** Whether it goes up by that out of the water: {@link Follower#lifts}. */
    public boolean lifts() {
        return lifts;
    }

    /** Whether it is on the best way so far, and does not know yet whether that leads there. */
    public boolean guesses() {
        return follower != null && guess;
    }

    // ---- the moves of its way: somebody else plays them ----

    /** The next move of its way, once it goes straight into that or stands before it; null for none so near. */
    public Leg move() {
        return follower == null || !follower.straightIn() ? null : follower.move();
    }

    /** Blocks of its way to where the next move leaves the ground; more than any for none. */
    public double toMove() {
        return follower == null ? Double.MAX_VALUE : follower.toMove();
    }

    /** Whether it stands where that begins and faces along it, as of its last tick. */
    public boolean ready() {
        return ready;
    }

    /** The next move is over, and it goes on from wherever that left it. */
    public void crossed() {
        ready = false;
        wasX = Double.NaN;
        if (follower == null) return;
        final Leg made = follower.move();
        if (made != null) refused.remove(made.way().name); // of another kind this says nothing
        if (refused.isEmpty()) forgets();
        follower.crossed();
        fails = 0;
        if (look == null) return;
        drops(); // it began on the other side
        triedFor = null;
        again = ticks;
    }

    /** Whether a body there has made the next move: it is nearer to where that ends than to the edge where it leaves the ground. */
    public boolean across(final double x, final double y, final double z) {
        return follower != null && follower.across(x, y, z);
    }

    /** Nothing comes of the next move: for a while it goes no way that has such a one. */
    public void refuses(final double x, final double z, final Goal goal) {
        final Leg move = follower == null ? null : follower.move();
        if (move == null) return;
        refused.add(move.way().name);
        refusals++;
        refusedAt = ticks;
        refusedX = x;
        refusedZ = z;
        refusedFor = goal;
        round = false;
        stop();
        again = ticks;
    }

    private void forgets() {
        refused.clear();
        refusals = 0;
        round = false;
    }

    /** What came to nothing for the one before this comes to nothing for this one, for as long as it would have for that. */
    public void remembers(final Journey before) {
        refused.addAll(before.refused);
        refusals = before.refusals;
        refusedAt = before.refusedAt - before.ticks;
        refusedX = before.refusedX;
        refusedZ = before.refusedZ;
        refusedFor = before.refusedFor;
        round = before.round;
    }

    /** It did not go as it was told in this tick: whoever plays its next move has it stand. */
    public void held() {
        pace = 0;
        if (follower != null) follower.held();
    }

    /** Its box is another from now on: it goes on by its way where that has the room, and what it looks for it looks for anew. */
    public void wears(final Body now) {
        body = now;
        if (look != null) {
            lost = follower != null;
            drops();
            begun = ticks - VAIN;
            again = Math.min(again, ticks);
        }
        weighed = false;
        if (follower != null && follower.wears(now, to.at(gone))) return;
        follower = null;
        over = null;
        again = ticks; // one that stands may have the room by now
    }

    // ---- for somebody who looks on: what it has written down, and nothing worked out ----

    /** Its way, leg by leg; none while it stands. */
    public List<Leg> legs() {
        return follower == null ? List.of() : Collections.unmodifiableList(follower.legs());
    }

    /** The leg it is on; -1 before its first tick on that way. */
    public int at() {
        return follower == null ? -1 : follower.at();
    }

    /** Ticks until its way has it up at the surface, for one that is under water by it; more than any where it ends down there, or while it has none. */
    public double surfaces() {
        if (now != Now.UNDER_WAY || follower == null) return Double.MAX_VALUE;
        double in = 0;
        final List<Leg> legs = follower.legs();
        for (int i = Math.max(0, follower.at()); i < legs.size(); i++) {
            if (!(legs.get(i).way() instanceof Ways.Under)) return in;
            in += legs.get(i).ticks();
        }
        return legs.isEmpty() || Ways.Under.sunken((int) Math.round(legs.get(legs.size() - 1).y1() * Floors.BLOCK)) ? Double.MAX_VALUE : in;
    }

    /** Whether its way leads to its goal, as far as it knows. */
    public boolean leads() {
        return follower != null && end == Route.Why.NONE;
    }

    /** What it was last asked for: the goal of its way, or while it stands that of its last look; null before the first. */
    public Search.Ask aim() {
        return follower == null ? asked : to;
    }

    /** The land it goes over, as it knows it; null while it stands. */
    public Floors land() {
        return over == null ? null : over.land();
    }

    // ---- as it goes on ----

    /** What is hardest of the next blocks of its way. */
    public Follower.Ahead ahead(final double far) {
        final Follower.Ahead a = follower == null ? Follower.Ahead.OPEN : follower.ahead(far, body.steep, steep);
        steep = a == Follower.Ahead.STEEP;
        return a;
    }

    public void stop() {
        if (look != null) look.stop();
        look = null;
        tail = false;
        follower = null;
        over = null;
    }

    /**
     * One tick.
     *
     * @param looks  the yaw it looks in now
     * @param able   the most it can go in this tick; 0 where it is to stand
     * @param stands whether there is ground under it: no look begins in the air
     */
    public void tick(final double x, final double y, final double z, final double looks, final double able, final boolean stands, final Goal goal) {
        ticks++;
        yaw = course = looks;
        final double went = pace;
        told += went;
        pace = 0;
        ready = false;
        jumps = false;
        rise = Double.NaN;
        lifts = false;
        if (Math.hypot(x - wasX, z - wasZ) > SET) { // its way, and what it looks for, began elsewhere
            stop();
            now = Now.LOOKING;
            again = ticks;
        }
        wasX = x;
        wasZ = z;
        final double off = Math.hypot(goal.x - x, goal.z - z);
        final boolean level = Math.abs(goal.y - y) < Search.LEVEL;
        if (now == Now.ARRIVED) {
            if (!goal.up && off <= Math.max(goal.within, beside) + STAYS && (level || Math.abs(goal.y - goalY) < STAYS && Math.abs(y - thereY) < STAYS)) return;
            now = Now.LOOKING;
            again = ticks;
        }
        if (!goal.up && level && off <= goal.within) {
            forgets();
            arrives(off, y, goal);
            return;
        }
        paces(goal);
        if (tail && follower != null && follower.cut()) drops(); // the end of a way that leads there no more
        if (look != null && stands) {
            if (!tail) notes(x, z);
            if (look.done()) {
                if (tail) lengthens();
                else answers(x, y, z, goal);
            }
        }
        if (stands && able > 0) keepsUp(x, y, z, goal, went);
        if (look == null && stands && now != Now.ARRIVED && (able > 0 || follower == null) && due(x, y, z, goal, went)) begins(x, y, z, goal);
        if (look != null && follower == null && !guessed && now != Now.NO_WAY && ticks - begun >= SOON) setsOut(x, z);
        if (follower == null) return;
        over.renew();
        if (able > 0) follows(x, y, z, looks, able, goal);
    }

    // ---- looking ----

    private double moved(final Goal goal, final Search.Ask since) {
        return Math.sqrt(Math.pow(goal.x - since.x1(), 2) + Math.pow(goal.y - since.y1(), 2) + Math.pow(goal.z - since.z1(), 2));
    }

    /** Told another pace, it goes on by the way it is on, each leg of it as fast as it may go there now. Where it can't, it needs another way, and goes on as before until it has one. */
    private void paces(final Goal goal) {
        if (!Objects.equals(goal.pace, paced)) {
            paced = goal.pace;
            pacedAt = ticks;
            weighed = false;
        }
        if (follower == null || weighed) return;
        weighed = true;
        to = to.at(paced);
        tight = !Objects.equals(paced, gone) && !follower.paces(to);
        if (!tight) gone = paced;
    }

    /** Its goal has moved: it takes the end of its way along, by straight lines if they lead there, else by a short look; or it is lost, and needs another way. */
    private void keepsUp(final double x, final double y, final double z, final Goal goal, final double went) {
        if (follower == null || guess || tight || follower.cut() || others(goal) || ticks - tried < TRIES) return;
        final double left = follower.left();
        final double moved = moved(goal, to);
        final double slack = left < LEAD * went ? MOVES : MOVES + MOVES_FAR * 2 * (1 - body.eager) * left;
        if (moved < slack && to.near() <= goal.within) return;
        if (triedFor != null && Math.hypot(goal.x - triedFor.x, goal.z - triedFor.z) < MOVES && triedFor.within == goal.within && Math.abs(goal.y - triedFor.y) < MOVES) return;
        tried = ticks;
        triedFor = goal;
        final double near = Math.max(0, goal.within - INSIDE);
        if (new Mends(over, new Going(body, null, goal.pace, goal.area), Search.slower(body.precision)).takes(follower, x, y, z, goal, near)) {
            if (tail) drops();
            leadsTo(ask(to.x0(), to.y0(), to.z0(), goal, body.search));
            winds = Math.max(1, Math.min(winds, winds(x, z, goal)));
            return;
        }
        if (look != null) return;
        if (end != Route.Why.NONE || lost || left < KEEPS || moved > KEEPS_SHARE * left) {
            lost = true;
            return;
        }
        final Leg last = follower.legs().get(follower.legs().size() - 1);
        if (last.way() instanceof Ways.Under && body.swim.under() < Double.MAX_VALUE) { // how much breath it has left there only a whole look knows
            lost = true;
            return;
        }
        tailAsk = ask(last.x1(), last.y1(), last.z1(), goal, Math.min(SHORT, body.search));
        tail = true;
        look = looker.look(tailAsk, x, y, z);
    }

    /** It wants the end of its way no more that is being looked for. */
    private void drops() {
        look.stop();
        look = null;
        tail = false;
    }

    /** Its way leads there now. */
    private void leadsTo(final Search.Ask now) {
        to = now;
        end = Route.Why.NONE;
        mended = true;
        lost = false;
        triedFor = null;
    }

    /** The look for the end of its way is done. */
    private void lengthens() {
        final Look l = look;
        look = null;
        tail = false;
        final Route r = l.route();
        if (r == null || !r.found() || !Objects.equals(tailAsk.pace(), to.pace())) {
            lost = true;
            triedFor = null;
            return;
        }
        knows(l, over.land());
        final int last = follower.legs().size() - 1;
        follower.turnsOff(l.land(), last, follower.legs().get(last).far(), r.legs());
        over = l;
        leadsTo(tailAsk);
    }

    /** A look from the end of a way has not seen the land where the body is: it gets what the last one knew of it, or the body would stand before each cube of it for a tick. */
    private static void knows(final Look now, final Floors old) {
        final Floors f = now.land();
        for (int y = Math.max(f.y0, old.y0); y < Math.min(f.y0 + f.high, old.y0 + old.high); y++) {
            for (int z = Math.max(f.z0, old.z0); z < Math.min(f.z0 + f.deep, old.z0 + old.deep); z++) {
                for (int x = Math.max(f.x0, old.x0); x < Math.min(f.x0 + f.wide, old.x0 + old.wide); x++) {
                    if (old.get(x, y, z) != null && f.get(x, y, z) == null) now.give(x, y, z);
                }
            }
        }
    }

    /** How many times as long as the straight line there its way is. */
    private double winds(final double x, final double z, final Goal goal) {
        return follower.left() / Math.max(1, Math.hypot(goal.x - x, goal.z - z));
    }

    /** It came to the end of its way, and a look goes on from there: that is its own look now. */
    private void looksFromHere() {
        if (!tail) return;
        tail = false;
        small = tailAsk.most() < body.search;
        asked = tailAsk;
        begun = ticks;
        told = 0;
        guessed = false;
        trail.clear();
        trail.add(new double[] {asked.x0(), asked.z0()});
    }

    /** Whether its way has come to be clearly longer than it need be: its goal led it about. */
    private boolean longer(final double x, final double z, final Goal goal) {
        return mended && follower.left() - SPARE > Math.hypot(goal.x - x, goal.z - z) * winds * (1 + LONGER * 2 * (1 - body.eager));
    }

    /** Whether another way is to be looked for. */
    private boolean due(final double x, final double y, final double z, final Goal goal, final double went) {
        final int since = ticks - begun;
        if (ticks < again) return now == Now.NO_WAY && (y < refusedY - body.step || since >= VAIN && moved(goal, asked) >= ELSEWHERE || !Objects.equals(goal.area, asked.area()) || !Objects.equals(goal.ways, askedBy));
        if (follower == null) return true;
        final boolean last = moved(goal, to) >= MOVES && follower.left() < LEAD * went;
        if (since < (end != Route.Why.NONE ? VAIN : last ? LAST : Math.max(LAST, EVERY * 2 * (1 - body.eager)))) return false;
        if (since < HELD && !follower.cut() && told >= TOLD && Math.hypot(x - asked.x0(), z - asked.z0()) < Math.min(NOT_ON, told * SHARE)) return false;
        return guess || lost || tight || follower.cut() || others(goal) || longer(x, z, goal);
    }

    /** Whether its way was looked for by other ways, to keep to other land, or with another pace than the one it has held for a while. */
    private boolean others(final Goal goal) {
        return !Objects.equals(paced, sought) && ticks - pacedAt >= HOLDS || !Objects.equals(goal.area, to.area()) || !Objects.equals(goal.ways, toBy);
    }

    /** The ways it looks for one by now: those it may go, without the moves that came to nothing just now. */
    private Set<String> ways(final Goal goal) {
        if (refused.isEmpty()) return goal.ways;
        final Set<String> out = new HashSet<>();
        for (final Way w : body.ways) if (goal.ways == null || goal.ways.contains(w.name)) out.add(w.name);
        out.removeAll(refused);
        return out;
    }

    private void begins(final double x, final double y, final double z, final Goal goal) {
        asks(x, y, z, goal);
        look = looker.look(asked, x, y, z);
        tail = false;
        small = false;
        guessed = false;
        trail.clear();
        trail.add(new double[] {x, z});
    }

    private void asks(final double x, final double y, final double z, final Goal goal) {
        if (asked != null && (moved(goal, asked) >= ELSEWHERE || !Objects.equals(goal.area, asked.area()))) wait = 0;
        if (follower != null && follower.cut()) round = false; // that way leads there no more
        if (!refused.isEmpty() && triesAgain(x, z, goal)) refused.clear();
        asked = ask(x, y, z, goal, body.search);
        askedBy = goal.ways;
        begun = ticks;
        told = 0;
    }

    /** Whether what came to nothing may be tried once more. */
    private boolean triesAgain(final double x, final double z, final Goal goal) {
        if (ticks - refusedAt < FORGETS << Math.min(TWICE, refusals - 1)) return false;
        final double off = Math.hypot(x - refusedX, z - refusedZ);
        if (round) return off >= AWAY;
        return off >= ELSEWHERE || Math.hypot(goal.x - refusedFor.x, goal.z - refusedFor.z) >= ELSEWHERE;
    }

    private Search.Ask ask(final double x, final double y, final double z, final Goal goal, final int places) {
        return new Search.Ask(x, y, z, goal.x, goal.y, goal.z, Math.max(0, goal.within - INSIDE), ways(goal), goal.pace, places, body.precision, goal.area, goal.air, goal.up);
    }

    private void notes(final double x, final double z) {
        final double[] last = trail.get(trail.size() - 1);
        if (Math.hypot(x - last[0], z - last[1]) < 1e-3) return;
        if (trail.size() > 1) {
            final double[] was = trail.get(trail.size() - 2);
            final double dx = x - was[0];
            final double dz = z - was[1];
            final double far = Math.hypot(dx, dz);
            final double on = (last[0] - was[0]) * dx + (last[1] - was[1]) * dz;
            if (on > 0 && on < far * far && Math.abs((last[0] - was[0]) * dz - (last[1] - was[1]) * dx) < BENDS * far) trail.remove(trail.size() - 1);
        }
        trail.add(new double[] {x, z});
    }

    /** The look takes long: off on the best way so far, once for each look, up to the first step that could not be taken back. */
    private void setsOut(final double x, final double z) {
        final boolean gone = Math.hypot(x - asked.x0(), z - asked.z0()) > GONE; // that way begins where the look did
        final Route r = gone ? null : look.soFar();
        guessed = gone || r != null;
        if (r == null) return;
        final List<Leg> legs = new ArrayList<>();
        double far = 0;
        for (final Leg l : r.legs()) {
            if (!l.way().foot && !(l.way() instanceof Ways.Under) && !(l.way() instanceof Ways.Jump && body.drops(l.y1() - l.y0()))) break;
            legs.add(l);
            far += l.length();
        }
        if (far < WORTH) return;
        goes(legs, look, asked, Route.Why.LOOKING, r.adrift());
        guess = true;
    }

    /** The look is done. */
    private void answers(final double x, final double y, final double z, final Goal goal) {
        final Look l = look;
        final Route r = l.route();
        look = null;
        triedFor = null;
        if (r != null && r.why() == Route.Why.CHANGED) { // under its eyes: it says nothing
            again = ticks + EVERY;
            return;
        }
        if (small && (r == null || !r.found())) { // a whole look, then
            again = ticks;
            return;
        }
        final List<Leg> kept = follower != null && !guess && end == Route.Why.NONE && !lost && !follower.cut() && Objects.equals(asked.area(), to.area()) && Objects.equals(askedBy, toBy) ? follower.at(asked) : null;
        final boolean leads = kept != null;
        if (leads && (r == null || !r.found())) { // it was only to be a better one
            sought = asked.pace();
            winds = Math.max(1, winds(x, z, goal));
            return;
        }
        if (r == null || !r.found() && !nearer(r, x, y, z, goal)) {
            fruitless(x, y, z, goal);
            return;
        }
        List<Leg> legs = r.legs();
        if (Math.hypot(x - asked.x0(), z - asked.z0()) > Follower.THERE) {
            legs = new Joins(l.land(), new Going(body, asked.ways(), asked.pace(), asked.area()), l::give, legs, r.adrift(), trail).from(x, y, z);
            if (legs == null) { // from where it is now, then; meanwhile it goes on as it went, if it knew where to
                if (guess) follower = null;
                again = ticks;
                return;
            }
        }
        if (leads && legs.stream().mapToDouble(Leg::ticks).sum() + moved(goal, asked) / body.paces.get(body.paces.size() - 1).speed() > CLEARLY * (follower.ticks(kept) + moved(goal, to) / body.paces.get(body.paces.size() - 1).speed())) { // no better: it does not go to and fro between two
            sought = asked.pace();
            winds = Math.max(1, winds(x, z, goal));
            return;
        }
        goes(legs, l, asked, r.why(), r.adrift());
    }

    /** Whether a way that does not lead there ends so much nearer to the goal than it stands now that it is worth going; or leads into its area from outside, or out of deep water. */
    private static boolean nearer(final Route r, final double x, final double y, final double z, final Goal goal) {
        if (r.legs().isEmpty()) return false;
        if (r.adrift()) return true;
        final Leg last = r.legs().get(r.legs().size() - 1);
        if (goal.area != null && !goal.area.holds(x, y, z) && goal.area.holds(last.x1(), last.y1(), last.z1())) return true;
        return far(last.x1(), last.y1(), last.z1(), goal) < far(x, y, z, goal) - NEARER;
    }

    private static double far(final double x, final double y, final double z, final Goal goal) {
        return Math.sqrt((goal.x - x) * (goal.x - x) + (goal.y - y) * (goal.y - y) + (goal.z - z) * (goal.z - z));
    }

    // ---- going ----

    private void goes(final List<Leg> legs, final Look on, final Search.Ask ask, final Route.Why why, final boolean adrift) {
        follower = new Follower(on.land(), body, ask, new Route(legs, why, 0, 0, adrift));
        over = on;
        to = ask;
        sought = ask.pace();
        gone = ask.pace();
        weighed = false;
        tight = false;
        toBy = askedBy;
        end = why;
        guess = false;
        mended = false;
        lost = false;
        triedFor = null;
        winds = Math.max(1, follower.left() / Math.max(1, Math.hypot(ask.x1() - ask.x0(), ask.z1() - ask.z0())));
        now = Now.UNDER_WAY;
        round |= why == Route.Why.NONE && !refused.isEmpty();
    }

    private void follows(final double x, final double y, final double z, final double looks, final double able, final Goal goal) {
        final Follower.Now f = follower.tick(x, y, z, looks, able);
        if (follower.wants() != null) over.give(follower.wants()); // it stands until the next tick
        switch (f) {
            case GOES -> {
                yaw = follower.yaw();
                course = follower.course();
                pace = follower.pace();
                jumps = follower.jumps();
                rise = follower.rise();
                lifts = follower.lifts();
                if (end == Route.Why.NONE && Math.hypot(x - to.x0(), z - to.z0()) > SAME) wait = 0; // it does come on
            }
            case THERE -> {
                follower = null;
                looksFromHere();
                if (moved(goal, to) < MOVES && to.near() <= goal.within) {
                    forgets();
                    arrives(Math.hypot(goal.x - x, goal.z - z), y, goal);
                } else again = ticks;
            }
            case CROSSES -> ready = true; // it stands until somebody has played that
            case ASKS -> {
                if (follower.why() != Follower.Why.SHORT) fails(x, y, z, goal);
                else if (look != null || guess || end == Route.Why.TOO_FAR || end == Route.Why.NOT_LOADED) { // it waits for an answer; or the land the last look knew ended here, and the next goes on
                    follower = null;
                    again = ticks;
                } else fruitless(x, y, z, goal);
            }
        }
    }

    private void arrives(final double off, final double y, final Goal goal) {
        stop();
        now = Now.ARRIVED;
        beside = off > goal.within ? off : 0;
        thereY = y;
        goalY = goal.y;
        wait = 0;
        fails = 0;
    }

    /** It is as near as it can come. */
    private void fruitless(final double x, final double y, final double z, final Goal goal) {
        refusedX = x; // from where it stands now, though that is elsewhere, the same would come to nothing
        refusedZ = z;
        refusedY = y;
        round = false;
        final double off = Math.hypot(goal.x - x, goal.z - z);
        if (off <= goal.within) { // right over or under it
            arrives(off, y, goal);
            return;
        }
        stop();
        now = Now.NO_WAY;
        wait = Math.min(VAIN_MOST, wait == 0 ? VAIN : 2 * wait);
        again = ticks + wait;
    }

    /** It cannot go on as it was: another way, from here; and if that happens here again and again, there is none. */
    private void fails(final double x, final double y, final double z, final Goal goal) {
        if (tail) {
            look.stop();
            look = null;
            tail = false;
        }
        follower = null;
        over = null; // what it knew of the land was wrong, or is old
        fails = Math.hypot(x - failX, z - failZ) < SAME ? fails + 1 : 1;
        failX = x;
        failZ = z;
        if (fails < FAILS) again = Math.max(ticks, begun + EVERY);
        else {
            fails = 0;
            fruitless(x, y, z, goal);
        }
    }
}
