package dev.acemagex.instinct.way;

import java.util.ArrayList;
import java.util.List;

/**
 * Takes a way to where its goal is by now, with a few straight lines and no search: straight there from where the body is, else
 * from the end of its way, or from as early a point of it as can be. Each line is looked at with the body's whole box, over the
 * land that the last look knew.
 */
final class Mends {
    // placeholders, in blocks
    /** No line is longer than this. */
    private static final double LONGEST = 24;
    /** The way may be left at points so far apart. */
    private static final double PART = 4;
    /** So many lines in all, at the most; and what leaving the way earlier must save to be looked at. */
    private static final int LINES = 6;
    private static final double GAINS = 0.5;

    /** A point of the way: on which leg, how far along it, how far along the way from where the body is, and its ground. */
    private record Spot(int leg, double along, double gone, double x, int y, double z) {
    }

    private final Journey.Look over;
    private final Sweep sweep;
    private final double slower;
    private int lines;
    /** The last line that could be gone. */
    private List<Leg> line;

    /** @param slower how many times as long as over open ground a line may take: else a look may find something better */
    Mends(final Journey.Look over, final Going going, final double slower) {
        this.over = over;
        this.slower = slower;
        sweep = new Sweep(over.land(), going);
    }

    /**
     * Whether it could: the follower then goes to within {@code near} of the goal.
     *
     * @param x where the body is
     */
    boolean takes(final Follower on, final double x, final double y, final double z, final Journey.Goal goal, final double near) {
        if (goes(x, (int) Math.round(y * Floors.BLOCK), z, goal, near)) {
            on.turnsOff(over.land(), x, z, line);
            return true;
        }
        final List<Spot> spots = spots(on, x, z);
        if (spots.isEmpty()) return false;
        // from its end first: that is where the goal was. Then from other points, and where one was found from about halfway to it, and so on
        int best = -1;
        List<Leg> then = null;
        for (int k = spots.size() - 1, n = 4; n > 0; k = spots.size() * --n / 4) {
            if (!goes(spots.get(k), goal, near)) continue;
            best = k;
            then = line;
            break;
        }
        if (best < 0) return false;
        int shut = -1;
        while (best - shut > 1 && lines < LINES && blocks(spots.get(best), goal) - blocks(spots.get(shut + 1), goal) > GAINS) {
            final int k = (best + shut) / 2;
            if (goes(spots.get(k), goal, near)) {
                best = k;
                then = line;
            } else shut = k;
        }
        on.turnsOff(over.land(), spots.get(best).leg, spots.get(best).along, then);
        return true;
    }

    /** What is left of the way in points, the nearest first. */
    private static List<Spot> spots(final Follower on, final double x, final double z) {
        final List<Spot> out = new ArrayList<>();
        double gone = 0;
        for (int i = Math.max(0, on.at()); i < on.legs().size(); i++) {
            final Leg l = on.legs().get(i);
            final double from = i == on.at() ? l.along(x, z) : 0;
            if (l.way().foot) for (double s = from + PART; s < l.far() - PART / 2; s += PART) out.add(spot(l, i, l.looked(s), gone - from));
            out.add(spot(l, i, l.far(), gone - from));
            gone += l.far() - from;
        }
        return out;
    }

    private static Spot spot(final Leg l, final int i, final double s, final double gone) {
        return new Spot(i, s, gone + s, l.x(s), l.ground(s), l.z(s));
    }

    /** What the way would be long if it were left there. */
    private static double blocks(final Spot s, final Journey.Goal goal) {
        return s.gone + Math.hypot(goal.x() - s.x, goal.z() - s.z);
    }

    private boolean goes(final Spot s, final Journey.Goal goal, final double near) {
        return goes(s.x, s.y, s.z, goal, near);
    }

    /** Whether it can go straight from there to within so many blocks of the goal, on its level, and in good time. */
    private boolean goes(final double px, final int py, final double pz, final Journey.Goal goal, final double near) {
        final double gap = Math.hypot(goal.x() - px, goal.z() - pz);
        final double far = gap - near;
        if (far <= 0) {
            line = List.of();
            return Math.abs(py / 16.0 - goal.y()) < Search.LEVEL;
        }
        if (far > LONGEST) return false;
        final double toX = px + (goal.x() - px) * far / gap;
        final double toZ = pz + (goal.z() - pz) * far / gap;
        while (lines++ < LINES) {
            sweep.wants = -1;
            final double t = sweep.go(px, pz, py, toX, toZ, true);
            if (sweep.wants >= 0) {
                over.give(sweep.land.cubeX(sweep.wants), sweep.land.cubeY(sweep.wants), sweep.land.cubeZ(sweep.wants));
                continue;
            }
            if (Double.isNaN(t) || Math.abs(sweep.y / 16.0 - goal.y()) >= Search.LEVEL || t > slower * far / sweep.going.speed + 1e-6) return false;
            if (sweep.going.area != null && !sweep.going.area.holds(toX, sweep.y / 16.0, toZ)) return false;
            line = new ArrayList<>();
            sweep.legs(px, pz, toX, toZ, line);
            return true;
        }
        return false;
    }
}
