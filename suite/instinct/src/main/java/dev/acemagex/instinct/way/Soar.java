package dev.acemagex.instinct.way;

import java.util.List;

/**
 * Takes one that flies to a goal that may move: when it looks for a way, how fast it goes along it, and when it looks again. Each tick
 * it is told where the body is, and says how far that goes in the tick.
 */
public final class Soar {
    /** Ticks between two looks for a goal that moves. Placeholders, as all numbers here are. */
    private static final int AGAIN = 10;
    /** Ticks it waits after a look in vain, twice as long after each, and the most. */
    private static final int WAITS = 20;
    private static final int LONGEST = 320;
    /** A goal has moved once it is so many blocks from where it was at the last look, or such a share of the way to it. */
    private static final double MOVES = 0.75;
    private static final double SHARE = 0.1;
    /** One that came to nothing looks for another goal at once, if that lies so far from the last. */
    private static final double OTHER = 4;
    /** Blocks that a goal may move off before one that is there goes after it. */
    private static final double SLACK = 1;
    /** Blocks ahead at which it sees that something came in its way. */
    private static final double AHEAD = 6;
    /** What is left of its pace at the sharpest corner, and the slowest it goes to its end, in blocks a tick. */
    private static final double CORNER = 0.15;
    private static final double LEAST = 0.02;
    /** So near a corner it is there: the game moves nothing by less than 0.003 blocks a tick along any side. */
    private static final double THERE = 0.01;
    /** Cubes it is given in one tick for the look ahead. */
    private static final int CUBES = 8;

    /** A look for a way that goes on in each tick, and the land that it sees. */
    public interface Look {
        boolean done();

        /** What it found; null where it broke off. */
        AirRoute route();

        Floors land();

        void give(int... cube);

        /** Keeps the land as it is now, once a tick. */
        void renew();

        void stop();
    }

    /** Begins a look. */
    public interface Looks {
        Look look(AirSearch.Ask ask);
    }

    /** How the body flies: its height over ground or water, blocks a tick up and down, how much faster it gets in a tick; what is left to go counts so many times; places a look sees. */
    public record Wings(double over, double up, double down, double gather, double weight, int most) {
    }

    /** Where it goes: a point, how near counts as there, how high over the ground it is to be there, whether it settles to that, and the area that it keeps to. */
    public record Goal(double x, double y, double z, double near, double over, boolean settles, Area area) {
    }

    public enum Now { LOOKING, UNDER_WAY, ARRIVED, NO_WAY }

    private final Looks looks;
    private final Wings wings;
    private Now now = Now.LOOKING;
    private int tick;
    /** The look that goes on, the goal it is for, and when it began; and the look whose way it goes, for the land. */
    private Look look;
    private Goal asked;
    private int began = -AGAIN;
    private Look by;
    private AirRoute route;
    private Goal aim;
    private int at;
    private int vain;
    private int again;
    private double speed;
    private double vx;
    private double vy;
    private double vz;
    /** For the land of its way and the box it has now. */
    private Air air;
    private double wide;
    private double high;

    public Soar(final Wings wings, final Looks looks) {
        this.wings = wings;
        this.looks = looks;
    }

    /**
     * One tick.
     *
     * @param pace how fast it may go over the ground, in blocks a tick: with 0 it stays where it is
     * @param full the pace it looks for a way at, above 0
     */
    public void tick(final double x, final double y, final double z, final double wide, final double high, final double pace, final double full, final Goal goal) {
        tick++;
        if (wide != this.wide || high != this.high) air = null;
        this.wide = wide;
        this.high = high;
        final double before = speed;
        speed = vx = vy = vz = 0;
        if (look != null && look.done()) takes(x, y, z);
        if (now == Now.ARRIVED && off(x, y, z, goal) > goal.near + SLACK) now = Now.LOOKING;
        if (now == Now.UNDER_WAY && route.found() && at == route.points().size() - 1 && off(x, y, z, goal) <= goal.near) now = Now.ARRIVED;
        if (look == null && wants(x, y, z, goal)) {
            began = tick;
            asked = goal;
            look = looks.look(new AirSearch.Ask(x, y, z, goal.x, goal.y, goal.z, goal.near, goal.over, goal.settles, full, wings.up, wings.down, wings.weight, wings.most, goal.area));
        }
        if (now == Now.UNDER_WAY) goes(x, y, z, pace, before);
    }

    /** Whether it is to look for a way now. */
    private boolean wants(final double x, final double y, final double z, final Goal goal) {
        if (now == Now.ARRIVED || route != null && tick - began < AGAIN) return false;
        if (now == Now.LOOKING) return true;
        final double moved = Math.sqrt((goal.x - aim.x) * (goal.x - aim.x) + (goal.y - aim.y) * (goal.y - aim.y) + (goal.z - aim.z) * (goal.z - aim.z));
        if (now == Now.NO_WAY) return tick >= again || moved > OTHER;
        return moved > Math.max(MOVES, SHARE * off(x, y, z, goal));
    }

    private void takes(final double x, final double y, final double z) {
        final AirRoute is = look.route();
        if (by != null) by.stop();
        by = look;
        look = null;
        air = null;
        route = is;
        aim = asked;
        at = 0;
        if (is != null && !is.points().isEmpty()) {
            now = Now.UNDER_WAY;
            if (is.found()) vain = 0;
        } else if (is != null && is.found()) {
            now = Now.ARRIVED;
            vain = 0;
        } else fails();
    }

    /** It came as near as it can. */
    private void fails() {
        now = Now.NO_WAY;
        again = tick + Math.min(LONGEST, WAITS << Math.min(vain++, 8));
    }

    /** Blocks to where the goal is now, as high as it was last taken to be. */
    private double off(final double x, final double y, final double z, final Goal goal) {
        final double gx = route == null ? goal.x : goal.x + route.x() - aim.x;
        final double gy = route == null ? goal.y : goal.y + route.y() - aim.y;
        final double gz = route == null ? goal.z : goal.z + route.z() - aim.z;
        return Math.sqrt((gx - x) * (gx - x) + (gy - y) * (gy - y) + (gz - z) * (gz - z));
    }

    private void goes(final double x, final double y, final double z, final double pace, final double before) {
        by.renew();
        final List<double[]> points = route.points();
        double[] to = points.get(at);
        double left = far(x, y, z, to);
        while (left < THERE) {
            if (++at == points.size()) {
                if (route.found()) now = Now.ARRIVED;
                else fails();
                return;
            }
            to = points.get(at);
            left = far(x, y, z, to);
        }
        if (pace <= 0) return;
        final double dx = (to[0] - x) / left;
        final double dy = (to[1] - y) / left;
        final double dz = (to[2] - z) / left;
        final double ahead = Math.min(left, AHEAD);
        final Air.Is free = free(x, y, z, x + dx * ahead, y + dy * ahead, z + dz * ahead, at == 0 && route.out());
        if (free == Air.Is.WANTS) return; // it waits for its land
        if (free != Air.Is.FREE) {
            now = Now.LOOKING;
            return;
        }
        double most = top(dx, dy, dz, pace);
        double end = 0;
        if (at + 1 < points.size()) {
            final double[] next = points.get(at + 1);
            final double on = Math.max(1e-6, far(to[0], to[1], to[2], next));
            final double nx = (next[0] - to[0]) / on;
            final double ny = (next[1] - to[1]) / on;
            final double nz = (next[2] - to[2]) / on;
            end = Math.max(CORNER, dx * nx + dy * ny + dz * nz) * Math.min(most, top(nx, ny, nz, pace));
        }
        most = Math.min(most, Math.max(LEAST, Math.sqrt(end * end + 2 * wings.gather * left)));
        speed = Math.min(left, Math.min(most, before + wings.gather));
        vx = dx * speed;
        vy = dy * speed;
        vz = dz * speed;
        sides(x, y, z, at == 0 && route.out());
    }

    /**
     * The game moves a body up or down first, then along the longer of the two sides, then along the shorter: so on a slanting line close
     * past an edge it would touch that. What would is left out for this tick, unless nothing were left.
     */
    private void sides(final double x, final double y, final double z, final boolean walls) {
        if ((vx == 0 ? 0 : 1) + (vy == 0 ? 0 : 1) + (vz == 0 ? 0 : 1) < 2) return;
        final boolean zFirst = Math.abs(vx) < Math.abs(vz);
        final double up = vy != 0 && free(x, y, z, x, y + vy, z, walls) == Air.Is.FREE ? vy : 0;
        double sx = 0;
        double sz = 0;
        for (int i = 0; i < 2; i++) {
            final boolean alongZ = zFirst == (i == 0);
            final double by = alongZ ? vz : vx;
            if (by == 0 || free(x + sx, y + up, z + sz, x + sx + (alongZ ? 0 : by), y + up, z + sz + (alongZ ? by : 0), walls) != Air.Is.FREE) continue;
            if (alongZ) sz = by;
            else sx = by;
        }
        if (sx == 0 && up == 0 && sz == 0) return;
        vx = sx;
        vy = up;
        vz = sz;
    }

    /** The fastest it goes along a line of length one. */
    private double top(final double dx, final double dy, final double dz, final double pace) {
        final double flat = Math.hypot(dx, dz);
        return Math.min(flat < 1e-6 ? Double.MAX_VALUE : pace / flat, Math.abs(dy) < 1e-6 ? Double.MAX_VALUE : (dy > 0 ? wings.up : wings.down) / Math.abs(dy));
    }

    private Air.Is free(final double x0, final double y0, final double z0, final double x1, final double y1, final double z1, final boolean walls) {
        if (air == null) air = new Air(by.land(), wide, high);
        Air.Is is = air.line(x0, y0, z0, x1, y1, z1, walls);
        for (int i = 0; i < CUBES && is == Air.Is.WANTS; i++) {
            by.give(air.wants());
            is = air.line(x0, y0, z0, x1, y1, z1, walls);
        }
        return is;
    }

    private static double far(final double x, final double y, final double z, final double[] to) {
        return Math.sqrt((to[0] - x) * (to[0] - x) + (to[1] - y) * (to[1] - y) + (to[2] - z) * (to[2] - z));
    }

    /** It goes there no longer, and forgets its way. */
    public void stop() {
        if (look != null) look.stop();
        if (by != null) by.stop();
        look = null;
        by = null;
        route = null;
        air = null;
        now = Now.LOOKING;
        vain = 0;
        speed = vx = vy = vz = 0;
    }

    public Now now() {
        return now;
    }

    /** How far it goes in this tick, along x, y and z. */
    public double x() {
        return vx;
    }

    public double y() {
        return vy;
    }

    public double z() {
        return vz;
    }

    /** What it found last; null before that. */
    public AirRoute route() {
        return route;
    }

    /** Which corner of that it goes to. */
    public int at() {
        return at;
    }

    /** Whether a corner lies on its way within so many blocks. */
    public boolean turns(final double x, final double y, final double z, final double within) {
        return now == Now.UNDER_WAY && at < route.points().size() - 1 && far(x, y, z, route.points().get(at)) < within;
    }
}
