package dev.acemagex.wicket.doorway;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Whether somebody who comes through a door may stand a little beside the place where they were last, and walk on from there.
 * That place may be the top of a pillar or a bridge over lava. So every place that they could come to at first is gone to in
 * thought, a hand's breadth at a time, and whatever is in doubt counts as harm.
 *
 * @param body where they were last
 * @param step how high they step up without a jump
 * @param jump how high with one, by themselves or by the game's setting
 */
public record Footing(Land land, AABB body, double step, double jump) {

    /** What the land over there says. */
    public interface Land {

        /** Nothing solid is in it. */
        boolean free(AABB body);

        /** How far it would fall before it stands, {@code most} at the most. */
        double falls(AABB body, double most);

        /** Something in it burns, hurts, drowns or holds, or isn't known. */
        boolean harms(AABB body);
    }

    private static final double PACE = 0.25, RISE = 0.25;
    /** Still the same height. */
    private static final double LEVEL = 0.07;
    /** What one stands on begins right under the feet. */
    private static final double UNDER = 0.1;
    /** They come down at once by this share of their height, which is a block for the usual one, and nobody by more than that. */
    private static final double DROP = 0.6, DEEPEST = 1.08;
    /** One step to every side, and as far ahead as somebody runs before they see where they are. */
    private static final double AROUND = 1, AHEAD = 3;
    /** More places than this are looked at for nobody. Only someone tiny has so many. */
    private static final int MOST = 2000;

    /** The way that keys lead somebody who looks there. Zero if they lead nowhere. */
    public static Vec3 way(final float yaw, final double forward, final double left) {
        return Doorway.ahead(yaw).scale(forward).subtract(Doorway.right(yaw).scale(left));
    }

    /** No longer than half of the body, so that it never gets past a thin wall. */
    private double pace() {
        return Math.min(PACE, body.getXsize() / 2);
    }

    /** One pace, up and down the steps of the land. The same place: a wall. Null: harm or an edge. */
    private AABB pace(final AABB at, final double x, final double z, final double rise) {
        final AABB next = at.move(x, 0, z);
        double up = 0;
        while (!land.free(next.move(0, up, 0))) {
            if (up >= rise) return at;
            up = Math.min(up + RISE, rise);
            if (!land.free(at.move(0, up, 0))) return at;
        }
        final double most = up + Math.min(DEEPEST, DROP * body.getYsize()), falls = land.falls(next.move(0, up, 0), most);
        if (falls >= most) return null;
        final AABB there = next.move(0, up - falls, 0);
        return harms(there) ? null : there;
    }

    private boolean harms(final AABB at) {
        return land.harms(at.inflate(pace(), 0, pace()).expandTowards(0, -UNDER, 0));
    }

    private record Cell(int x, int z, long y) {
    }

    /** Wherever they get to from here within so far, along walls and over them, there is no edge and no harm. With a way: only what lies before them on it. */
    private boolean safe(final AABB from, final double far, final Vec3 way) {
        final double p = pace(), len = way.horizontalDistance();
        final Deque<Cell> cells = new ArrayDeque<>();
        final Deque<AABB> places = new ArrayDeque<>();
        final Set<Cell> seen = new HashSet<>();
        cells.add(new Cell(0, 0, Math.round(from.minY / RISE)));
        seen.add(cells.peek());
        // a little slimmer: between the places that are tried it would fit through a gap that none of them fits
        places.add(from.deflate(p / 2, 0, p / 2));
        while (!cells.isEmpty()) {
            final Cell c = cells.poll();
            final AABB at = places.poll();
            for (int side = 0; side < 4; side++) {
                final int dx = side == 0 ? 1 : side == 1 ? -1 : 0, dz = side == 2 ? 1 : side == 3 ? -1 : 0;
                final double x = (c.x + dx) * p, z = (c.z + dz) * p;
                if (x * x + z * z > far * far || x * way.x + z * way.z < -p * len) continue;
                final AABB next = pace(at, dx * p, dz * p, jump);
                if (next == null) return false;
                if (next == at) continue;
                final Cell n = new Cell(c.x + dx, c.z + dz, Math.round(next.minY / RISE));
                if (!seen.add(n)) continue;
                if (seen.size() > MOST) return false;
                cells.add(n);
                places.add(next);
            }
        }
        return true;
    }

    /** They may be put so far beside: the way there is level and free, and no edge or harm is within a step of it. */
    public boolean beside(final double x, final double z) {
        final int n = Math.max(1, (int) Math.ceil(Math.hypot(x, z) / pace()));
        AABB at = body;
        for (int i = 0; i < n; i++) {
            final AABB next = pace(at, x / n, z / n, step);
            if (next == null || next == at) return false;
            at = next;
        }
        return Math.abs(at.minY - body.minY) < LEVEL && safe(at, AROUND, Vec3.ZERO);
    }

    /** From so far beside they may go on in this direction without looking first; with none, stand there. */
    public boolean goesOn(final double x, final double z, final Vec3 way) {
        if (!land.free(body) || land.falls(body, LEVEL) >= LEVEL || harms(body)) return false;
        final AABB at = body.move(x, 0, z);
        return safe(at, AROUND, Vec3.ZERO) && (way.horizontalDistance() < 1e-6 || safe(at, AHEAD, way));
    }
}
