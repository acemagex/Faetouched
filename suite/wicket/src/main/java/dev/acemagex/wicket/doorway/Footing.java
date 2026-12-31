package dev.acemagex.wicket.doorway;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Whether somebody who comes through a door may stand a little beside the place where they were last, and walk on from there.
 * That place may be the top of a pillar or a bridge over lava. So the way is walked in thought first, a hand's breadth at a
 * time, and whatever is in doubt counts as harm.
 *
 * @param body where they were last
 * @param step how high they step up without a jump
 * @param drop how far they may come down with one step
 */
public record Footing(Land land, AABB body, double step, double drop) {

    /** What the land over there says. */
    public interface Land {

        /** Nothing solid is in it. */
        boolean free(AABB body);

        /** How far it would fall before it stands, {@code most} at the most. */
        double falls(AABB body, double most);

        /** Something in it burns, hurts, drowns or holds, or isn't known. */
        boolean harms(AABB body);
    }

    private static final double PACE = 0.2;
    /** Still the same height. */
    private static final double LEVEL = 0.07;
    /** What one stands on begins right under the feet. */
    private static final double UNDER = 0.1;
    /** One step to every side, and as far ahead as somebody runs before they see where they are. */
    private static final double AROUND = 1, AHEAD = 3;
    private static final int SIDES = 8;

    /** Straight on by this much, up and down the steps of the land. Null: harm or an edge. Before a wall it ends early. */
    private AABB walk(final AABB from, final double x, final double z) {
        final int n = Math.max(1, (int) Math.ceil(Math.hypot(x, z) / PACE));
        AABB at = from;
        for (int i = 0; i < n; i++) {
            AABB next = at.move(x / n, 0, z / n);
            if (!land.free(next)) {
                next = next.move(0, step, 0);
                if (!land.free(next) || !land.free(at.move(0, step, 0))) return at;
            }
            final double most = next.minY - at.minY + drop, falls = land.falls(next, most);
            if (falls >= most) return null;
            next = next.move(0, -falls, 0);
            if (harms(next)) return null;
            at = next;
        }
        return at;
    }

    private boolean harms(final AABB at) {
        return land.harms(at.expandTowards(0, -UNDER, 0));
    }

    private boolean around(final AABB at) {
        for (int i = 0; i < SIDES; i++) {
            final double a = 2 * Math.PI * i / SIDES;
            if (walk(at, AROUND * Math.cos(a), AROUND * Math.sin(a)) == null) return false;
        }
        return true;
    }

    /** They stand on something there, and nothing harms them. */
    private boolean stands() {
        return land.free(body) && land.falls(body, LEVEL) < LEVEL && !harms(body);
    }

    /** They may be put so far beside: the way there is level and free, and no edge or harm is within a step of it. */
    public boolean beside(final double x, final double z) {
        if (!stands()) return false;
        final AABB at = walk(body, x, z);
        return at != null && Math.abs(at.minY - body.minY) < LEVEL && Math.hypot(at.minX - body.minX - x, at.minZ - body.minZ - z) < 1e-6 && around(at);
    }

    /** From so far beside they may go on in this direction without looking first. */
    public boolean goesOn(final double x, final double z, final Vec3 way) {
        if (!stands()) return false;
        final AABB at = body.move(x, 0, z);
        if (!around(at)) return false;
        final double far = way.horizontalDistance();
        if (far < 1e-6) return true;
        for (final int aside : new int[] {-25, 0, 25}) {
            final Vec3 w = way.yRot((float) Math.toRadians(aside)).scale(AHEAD / far);
            if (walk(at, w.x, w.z) == null) return false;
        }
        return true;
    }
}
