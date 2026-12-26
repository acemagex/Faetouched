package dev.acemagex.instinct.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Where a creature can stand well: on the ground, dry and out of harm, with room for its whole body, and inside its area. */
final class Stands {
    /** Blocks from home, to every side, up and down, within which a place is looked for. */
    private static final int ROUND = 8;
    /** The steps from home to all of those, the shortest first; and the first of all is none. */
    private static final List<Vec3> NEAREST = nearest();

    private final Life life;
    private final Ground land;

    Stands(final Life life) {
        this.life = life;
        double wide = life.mob.getBbWidth();
        double high = life.mob.getBbHeight();
        for (final Object box : life.grown.tree().body.boxes.values()) { // it may be low just now, and rise there
            wide = Math.max(wide, (Double) ((List<?>) box).get(0));
            high = Math.max(high, (Double) ((List<?>) box).get(1));
        }
        land = new Ground(life.mob, wide, high);
    }

    private static List<Vec3> nearest() {
        final List<Vec3> out = new ArrayList<>();
        for (int x = -ROUND; x <= ROUND; x++) {
            for (int y = -ROUND; y <= ROUND; y++) {
                for (int z = -ROUND; z <= ROUND; z++) if (x * x + y * y + z * z <= ROUND * ROUND) out.add(new Vec3(x, y, z));
            }
        }
        out.sort(Comparator.comparingDouble(Vec3::lengthSqr));
        return out;
    }

    /** The place on the ground there, no more than so far above or below; null if it cannot stand on it. */
    @Nullable
    Vec3 on(final Vec3 at, final double far) {
        final double y = land.ground(at.x, at.y, at.z, far, far);
        final Vec3 there = new Vec3(at.x, y, at.z);
        return Double.isNaN(y) || !land.room(at.x, y, at.z) || !life.inArea(there) ? null : there;
    }

    /** Whether it has no room where it is, and its home cannot be looked at yet. Elsewhere it goes home by itself. */
    boolean waits() {
        final Vec3 at = life.mob.position();
        return !homeKnown() && !land.room(at.x, at.y, at.z);
    }

    /** Whether the land at its home can be looked at yet. */
    boolean homeKnown() {
        return land.known(life.kept.home);
    }

    /**
     * Where it is to be as its land is back: where it last stood well, for as long as that holds; else at home; else at the
     * nearest place to it. Null where there is none.
     */
    @Nullable
    Vec3 back() {
        final Vec3 stood = life.kept.stood;
        final Vec3 there = stood == null ? null : on(stood, 1);
        if (there != null) return there;
        if (stood == null || !land.known(stood) || !homeKnown()) { // no word of it, or that land is not back: it stays, if it can
            final Vec3 here = on(life.mob.position(), 1);
            if (here != null) return here;
        }
        if (homeKnown()) for (final Vec3 step : NEAREST) {
            final Vec3 near = on(life.kept.home.add(step), step.equals(Vec3.ZERO) ? 1 : 0.5);
            if (near != null) return near;
        }
        return null;
    }
}
