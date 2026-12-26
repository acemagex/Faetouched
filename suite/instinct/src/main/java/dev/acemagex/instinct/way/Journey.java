package dev.acemagex.instinct.way;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * One body on its way to one goal, which may move: it has a way looked for, follows it, and has another looked for as the goal moves
 * or the land changes. Where a look takes long it sets out on the best way so far, but takes no step on it that it cannot take back,
 * and once the answer is there it goes over to that from where it is by then. Where no way leads to the goal it goes as near as it
 * can, stands there, and looks seldom.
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
        Look look(Search.Ask ask);
    }

    /** Where it is to go: to within so many blocks of a point, at no more than a pace of its body's (null for its fastest). */
    public record Goal(double x, double y, double z, double within, String pace) {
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
    /** Ticks between two looks: while it goes; within so many ticks of the end of a way whose goal has gone on; and after one in vain, twice as long each time up to a most. */
    private static final int EVERY = 10;
    private static final int LAST = 2;
    private static final int LEAD = 3;
    private static final int VAIN = 20;
    private static final int VAIN_MOST = 160;
    /** So far the goal may move before another way is looked for, and so much farther for each block it is away; and so far that it counts as another place. */
    private static final double MOVES = 0.5;
    private static final double MOVES_FAR = 0.1;
    private static final double ELSEWHERE = 3;
    /** So near its goal it goes straight there where it can, and needs no look for that. */
    private static final double NEAR = 8;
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
    private static final int PLACES = 20000;
    /** Its trail is noted wherever it left a straight line by more than this: it went round corners by a hair. And so far it may have gone before the best way so far begins too far behind it. */
    private static final double BENDS = 0.005;
    private static final double GONE = 0.5;

    private final Body body;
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
    /** Where it has been since that look began, x and z: where it began, each bend, and where it is now. */
    private final List<double[]> trail = new ArrayList<>();
    /** When it may look again, and how long it waited after the last one in vain. */
    private int again;
    private int wait;

    // the way it is on: null while it stands
    private Follower follower;
    private Look over;
    private Search.Ask to;
    private Route.Why end;
    private boolean guess;

    // once it is there: how far off that was where no way led nearer, else 0; and its own height and the goal's
    private double beside;
    private double thereY;
    private double goalY;
    // where it failed last, and how often
    private double failX = Double.NaN;
    private double failZ;
    private int fails;

    private double yaw;
    private double course;
    private double pace;
    private boolean steep;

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

    /** Whether it is on the best way so far, and does not know yet whether that leads there. */
    public boolean guesses() {
        return follower != null && guess;
    }

    /** What is hardest of the next blocks of its way. */
    public Follower.Ahead ahead(final double far) {
        final Follower.Ahead a = follower == null ? Follower.Ahead.OPEN : follower.ahead(far, body.steep, steep);
        steep = a == Follower.Ahead.STEEP;
        return a;
    }

    public void stop() {
        if (look != null) look.stop();
        look = null;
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
        final double off = Math.hypot(goal.x - x, goal.z - z);
        final boolean level = Math.abs(goal.y - y) < Search.LEVEL;
        if (now == Now.ARRIVED) {
            if (off <= Math.max(goal.within, beside) + STAYS && (level || Math.abs(goal.y - goalY) < STAYS && Math.abs(y - thereY) < STAYS)) return;
            now = Now.LOOKING;
            again = ticks;
        }
        if (level && off <= goal.within) {
            arrives(off, y, goal);
            return;
        }
        if (look != null && stands) {
            notes(x, z);
            if (look.done()) answers(x, y, z, goal);
        }
        if (look == null && stands && now != Now.ARRIVED && (able > 0 || follower == null) && due(x, z, goal, went) && !straight(x, y, z, goal)) begins(x, y, z, goal);
        if (look != null && follower == null && !guessed && now != Now.NO_WAY && ticks - begun >= SOON) setsOut(x, z);
        if (follower == null) return;
        over.renew();
        if (able > 0) follows(x, y, z, looks, able, goal);
    }

    // ---- looking ----

    private double moved(final Goal goal, final Search.Ask since) {
        return Math.sqrt(Math.pow(goal.x - since.x1(), 2) + Math.pow(goal.y - since.y1(), 2) + Math.pow(goal.z - since.z1(), 2));
    }

    /** Whether another way is to be looked for. */
    private boolean due(final double x, final double z, final Goal goal, final double went) {
        final int since = ticks - begun;
        if (ticks < again) return now == Now.NO_WAY && since >= VAIN && moved(goal, asked) >= ELSEWHERE;
        if (follower == null) return true;
        final boolean last = moved(goal, to) >= MOVES && follower.left() < LEAD * went;
        if (since < (end != Route.Why.NONE ? VAIN : last ? LAST : EVERY)) return false;
        if (since < HELD && !follower.cut() && told >= TOLD && Math.hypot(x - asked.x0(), z - asked.z0()) < Math.min(NOT_ON, told * SHARE)) return false;
        return guess || last || follower.cut() || !Objects.equals(goal.pace, to.pace()) || to.near() > goal.within || moved(goal, to) >= MOVES + MOVES_FAR * follower.left();
    }

    private void begins(final double x, final double y, final double z, final Goal goal) {
        asks(x, y, z, goal);
        look = looker.look(asked);
        guessed = false;
        trail.clear();
        trail.add(new double[] {x, z});
    }

    private void asks(final double x, final double y, final double z, final Goal goal) {
        if (asked != null && moved(goal, asked) >= ELSEWHERE) wait = 0;
        asked = new Search.Ask(x, y, z, goal.x, goal.y, goal.z, Math.max(0, goal.within - INSIDE), null, goal.pace, PLACES);
        begun = ticks;
        told = 0;
    }

    /** Straight there over the land that the last look knew, if it is near and nothing is in the way: a look would find no better, and one that goes on would never be come up with if every few steps waited for an answer. */
    private boolean straight(final double x, final double y, final double z, final Goal goal) {
        if (over == null || guess || Math.hypot(goal.x - x, goal.z - z) > NEAR) return false;
        final List<Leg> legs = new Joins(over.land(), new Going(body, null, goal.pace), over::give, List.of(), List.of()).straight(x, y, z, goal.x, goal.y, goal.z);
        if (legs == null) return false;
        asks(x, y, z, goal);
        goes(legs, over, asked, Route.Why.NONE);
        return true;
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
            if (!l.way().foot) break;
            legs.add(l);
            far += l.far();
        }
        if (far < WORTH) return;
        goes(legs, look, asked, Route.Why.LOOKING);
        guess = true;
    }

    /** The look is done. */
    private void answers(final double x, final double y, final double z, final Goal goal) {
        final Look l = look;
        final Route r = l.route();
        look = null;
        if (r != null && r.why() == Route.Why.CHANGED) { // under its eyes: it says nothing
            again = ticks + EVERY;
            return;
        }
        if (r == null || !r.found() && !nearer(r, x, y, z, goal)) {
            fruitless(x, y, z, goal);
            return;
        }
        List<Leg> legs = r.legs();
        if (Math.hypot(x - asked.x0(), z - asked.z0()) > Follower.THERE) {
            legs = new Joins(l.land(), new Going(body, asked.ways(), asked.pace()), l::give, legs, trail).from(x, y, z);
            if (legs == null) { // from where it is now, then; meanwhile it goes on as it went, if it knew where to
                if (guess) follower = null;
                again = ticks;
                return;
            }
        }
        goes(legs, l, asked, r.why());
    }

    /** Whether a way that does not lead there ends so much nearer to the goal than it stands now that it is worth going. */
    private static boolean nearer(final Route r, final double x, final double y, final double z, final Goal goal) {
        if (r.legs().isEmpty()) return false;
        final Leg last = r.legs().get(r.legs().size() - 1);
        return far(last.x1(), last.y1(), last.z1(), goal) < far(x, y, z, goal) - NEARER;
    }

    private static double far(final double x, final double y, final double z, final Goal goal) {
        return Math.sqrt((goal.x - x) * (goal.x - x) + (goal.y - y) * (goal.y - y) + (goal.z - z) * (goal.z - z));
    }

    // ---- going ----

    private void goes(final List<Leg> legs, final Look on, final Search.Ask ask, final Route.Why why) {
        follower = new Follower(on.land(), body, ask, new Route(legs, why, 0, 0));
        over = on;
        to = ask;
        end = why;
        guess = false;
        now = Now.UNDER_WAY;
    }

    private void follows(final double x, final double y, final double z, final double looks, final double able, final Goal goal) {
        final Follower.Now f = follower.tick(x, y, z, looks, able);
        if (follower.wants() != null) over.give(follower.wants()); // it stands until the next tick
        switch (f) {
            case GOES -> {
                yaw = follower.yaw();
                course = follower.course();
                pace = follower.pace();
                if (end == Route.Why.NONE && Math.hypot(x - to.x0(), z - to.z0()) > SAME) wait = 0; // it does come on
            }
            case THERE -> {
                follower = null;
                if (moved(goal, to) < MOVES && to.near() <= goal.within) arrives(Math.hypot(goal.x - x, goal.z - z), y, goal);
                else again = ticks;
            }
            case CROSSES -> fails(x, y, z, goal); // it has no moves: no way asks for one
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
