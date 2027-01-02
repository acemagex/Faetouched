package dev.acemagex.instinct.tool;

import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Floors;
import dev.acemagex.instinct.way.Follower;
import dev.acemagex.instinct.way.Leg;
import dev.acemagex.instinct.way.Route;
import dev.acemagex.instinct.way.Search;

/**
 * Takes a body over drawn land as the game would move it, a tick at a time, told where to go by a {@link Follower}: along x, then
 * along z, up a step where there is one, falling where there is nothing under it. It reads the drawn blocks and not the map, so it
 * also shows where the two disagree.
 */
public final class Trip {
    private static final int LONGEST = 6000;
    private static final double HAIR = 1e-6;

    private final Lands.Drawn land;
    private final Body body;
    private final double half;

    public double x;
    public double y;
    public double z;
    public double yaw;
    /** The height of its box now. */
    private double high;
    /** Blocks it fell in the last tick; less than 0 while it rises, 0 where it stands. */
    private double falls;
    /** What the game gives one that jumps, and one that is to rise in water, in blocks a tick. */
    private static final double JUMPS = 0.42;
    private static final double RISES = 0.175;

    /** Ticks it took, crossings too, and those in which it ran into something. */
    public double ticks;
    public int bumps;
    /** Ticks in which something held it up while it was in the air: a step up that it comes to before it has landed from one down. */
    public int brushes;
    /** Degrees it turned, blocks it went, and moves it played. */
    public double turned;
    public double gone;
    public int crossings;
    /** Ticks in which its box was in something, or it stood where it must not. Never more than 0 if all is well. */
    public int inside;
    public int harmed;
    /** The greatest distance it fell. */
    public double fell;
    /** Ticks in which one that swims had its eyes under water, the most of them in a row, and those in which it was to float where there is no water. */
    public int dived;
    public int longest;
    public int dry;
    private int since;

    public Trip(final Lands.Drawn land, final Body body, final double x, final double y, final double z, final double yaw) {
        this.land = land;
        this.body = body;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        half = body.wide / 2;
        high = body.paces.get(0).high();
    }

    /** Follows a route to its end or until the follower asks for another; what the last tick came to. */
    public Follower.Now follow(final Floors map, final Search.Ask ask, final Route route) {
        final Follower f = new Follower(map, body, ask, route);
        for (int i = 0; i < LONGEST; i++) {
            final Follower.Now now = f.tick(x, y, z, yaw);
            if (now == Follower.Now.THERE || now == Follower.Now.ASKS) {
                why = f.why();
                return now;
            }
            if (now == Follower.Now.CROSSES) {
                plays(f.crossing());
                f.crossed();
                continue;
            }
            tick(f);
        }
        return Follower.Now.GOES;
    }

    /** Why the last route was not enough. */
    public Follower.Why why = Follower.Why.NONE;

    /** One tick as the follower wants it. */
    public void tick(final Follower f) {
        tick(f.yaw(), f.course(), f.pace(), f.pose().high(), f.jumps(), f.rise(), f.lifts());
    }

    /**
     * @param rise  blocks it goes up in water, less than 0 for down, or not a number for one that the game alone moves up and down
     * @param lifts whether that takes it out of the water
     */
    public void tick(final double looks, final double course, final double pace, final double box, final boolean jumps, final double rise, final boolean lifts) {
        if (Double.isNaN(rise)) {
            tick(looks, course, pace, box, jumps);
            since = 0;
            return;
        }
        if (!lifts && !wet(y + HAIR) && !(rise < 0 && wet(y - 0.5))) dry++; // it may come down into the water
        swims(looks, course, pace, box, rise);
    }

    /** Whether its feet are in water. */
    public boolean wet() {
        return wet(y + HAIR);
    }

    /** One tick in water, or out of that: up or down by so much first, as the game moves it, and then on. Only one that stands steps up. */
    private void swims(final double looks, final double course, final double pace, final double box, final double rise) {
        turned += Math.abs(Math.IEEEremainder(looks - yaw, 360));
        yaw = looks;
        high = box;
        ticks++;
        if (hits(x, y, z)) inside++;
        if (rise < 0) y = Math.max(Math.min(y, top(x, y, z)), y + rise);
        for (double up = rise; up > 0; up -= 1 / 64.0) {
            if (hits(x, y + up, z)) continue;
            y += up;
            break;
        }
        falls = y == top(x, y, z) ? 0 : HAIR;
        final double way = Math.toRadians(course);
        final double x0 = x;
        final double z0 = z;
        final boolean along = goes(-Math.sin(way) * pace, 0);
        final boolean across = goes(0, Math.cos(way) * pace);
        if (!along || !across) bumps++;
        gone += Math.hypot(x - x0, z - z0);
        if (harm()) harmed++;
        since = wet(y + high * EYES) ? since + 1 : 0;
        if (since > 0) dived++;
        longest = Math.max(longest, since);
    }

    /** Where its eyes are, as a share of its height. */
    private static final double EYES = 0.85;

    private boolean wet(final double at) {
        final int is = land.at(floor(x), floor(at), floor(z));
        return Lands.water(is) && (is != Floors.FALLS || body.swim == null);
    }

    /** One tick: it looks there, goes so many blocks along a course, and its box is so high. */
    public void tick(final double looks, final double course, final double pace, final double box) {
        tick(looks, course, pace, box, false);
    }

    /** @param jumps whether it jumps if it stands, or rises if it is in water */
    public void tick(final double looks, final double course, final double pace, final double box, final boolean jumps) {
        turned += Math.abs(Math.IEEEremainder(looks - yaw, 360));
        yaw = looks;
        high = box;
        ticks++;
        if (hits(x, y, z)) inside++;
        final boolean wet = wet(y + HAIR);
        if (jumps && (wet || falls == 0 && top(x, y, z) == y)) falls = -(wet ? RISES : JUMPS) / 0.98 - 0.08;
        final boolean rises = falls < 0;
        if (rises) falls(); // the game moves it up before it goes on
        final double way = Math.toRadians(course);
        final double dx = -Math.sin(way) * pace;
        final double dz = Math.cos(way) * pace;
        final double x0 = x;
        final double z0 = z;
        final boolean along = goes(dx, 0);
        final boolean across = goes(0, dz);
        if (!along || !across) {
            if (falls != 0) brushes++;
            else bumps++;
        }
        gone += Math.hypot(x - x0, z - z0);
        if (!rises) falls();
        if (harm()) harmed++;
    }

    /** A leg played as one move ends where it says. */
    private void plays(final Leg leg) {
        crossings++;
        ticks += leg.ticks();
        x = leg.x1();
        y = leg.y1();
        z = leg.z1();
        falls = 0;
    }

    private boolean goes(final double dx, final double dz) {
        if (dx == 0 && dz == 0) return true;
        if (!hits(x + dx, y, z + dz)) {
            x += dx;
            z += dz;
            return true;
        }
        // up onto what is in its way, if that is no more than a stride and there is room
        final double up = falls != 0 ? y : top(x + dx, y + body.step, z + dz);
        if (up > y && !hits(x, up, z) && !hits(x + dx, up, z + dz)) {
            x += dx;
            z += dz;
            y = up;
            return true;
        }
        // else as far as it goes, up against it
        final double nx = dx > 0 ? Math.min(x + dx, floor(x + half - HAIR) + 1 - half) : dx < 0 ? Math.max(x + dx, floor(x - half + HAIR) + half) : x;
        final double nz = dz > 0 ? Math.min(z + dz, floor(z + half - HAIR) + 1 - half) : dz < 0 ? Math.max(z + dz, floor(z - half + HAIR) + half) : z;
        if (!hits(nx, y, nz)) {
            x = nx;
            z = nz;
        }
        return false;
    }

    /** Down onto what is beneath it, as things fall in the game: it goes on meanwhile. */
    private void falls() {
        final double ground = top(x, y, z);
        if (falls >= 0 && y <= ground) {
            falls = 0;
            return;
        }
        if (falls <= 0) from = y;
        falls = (falls + 0.08) * 0.98;
        if (falls < 0) {
            for (double up = -falls; up > 0; up -= 1 / 64.0) {
                if (hits(x, y + up, z)) continue; // its head is at the roof
                y += up;
                if (up < -falls) falls = HAIR;
                return;
            }
            falls = HAIR;
            return;
        }
        y = Math.max(ground, y - falls);
        if (y > ground) return;
        fell = Math.max(fell, from - y);
        falls = 0;
    }

    private double from;

    private static int floor(final double v) {
        return (int) Math.floor(v);
    }

    /** The part of a block that is in the way of a box in the middle of px, pz, or null for none. */
    private int[] stops(final int bx, final int by, final int bz, final double px, final double pz) {
        final int what = land.at(bx, by, bz);
        if (what == Lands.AIR || Lands.water(what)) return null;
        final int[] p = Lands.part(what);
        return bx + p[0] / 16.0 < px + half - HAIR && bx + p[3] / 16.0 > px - half + HAIR && bz + p[2] / 16.0 < pz + half - HAIR && bz + p[5] / 16.0 > pz - half + HAIR ? p : null;
    }

    /** Whether its box there is in anything. */
    public boolean hits(final double px, final double py, final double pz) {
        for (int bz = floor(pz - half + HAIR); bz <= floor(pz + half - HAIR); bz++) {
            for (int bx = floor(px - half + HAIR); bx <= floor(px + half - HAIR); bx++) {
                for (int by = floor(py + HAIR) - 1; by <= floor(py + high - HAIR); by++) { // from the block beneath: a fence stands out of it
                    final int[] p = stops(bx, by, bz, px, pz);
                    if (p != null && by + p[4] / 16.0 > py + HAIR) return true;
                }
            }
        }
        return false;
    }

    /** The top of the highest thing under its box that is not above {@code limit}. */
    private double top(final double px, final double limit, final double pz) {
        double best = -64;
        for (int bz = floor(pz - half + HAIR); bz <= floor(pz + half - HAIR); bz++) {
            for (int bx = floor(px - half + HAIR); bx <= floor(px + half - HAIR); bx++) {
                for (int by = floor(limit + HAIR); by > -64; by--) {
                    final int[] p = stops(bx, by, bz, px, pz);
                    if (p == null || by + p[4] / 16.0 > limit + HAIR) continue;
                    best = Math.max(best, by + p[4] / 16.0);
                    break;
                }
            }
        }
        return best;
    }

    /** Whether there is ground right under it, and nothing that harms. */
    public boolean stands() {
        return top(x, y, z) == y && !harm();
    }

    /** Whether it stands on something that harms, or in water deeper than half its height if it does not swim. */
    private boolean harm() {
        boolean on = false;
        for (int bz = floor(z - half + HAIR); bz <= floor(z + half - HAIR); bz++) {
            for (int bx = floor(x - half + HAIR); bx <= floor(x + half - HAIR); bx++) {
                if (land.at(bx, floor(y + HAIR) - 1, bz) == Floors.HARM) on = true;
                if (body.swim == null && Lands.water(land.at(bx, floor(y + body.paces.get(0).high() * 0.55), bz))) return true;
            }
        }
        return on;
    }
}
