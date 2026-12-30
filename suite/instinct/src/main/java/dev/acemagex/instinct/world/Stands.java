package dev.acemagex.instinct.world;

import dev.acemagex.instinct.core.Tree;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Where a creature can stand well: on the ground, dry and out of harm, with room for its whole body, and inside its area. */
final class Stands {
    /** Blocks from home, to every side, up and down, within which a place is looked for. */
    private static final int ROUND = 8;
    /** The steps from home to all of those, the shortest first; and the first of all is none. */
    private static final List<Vec3> NEAREST = nearest();

    final Mob mob;
    private final Predicate<Vec3> area;
    private final Vec3 home;
    @Nullable private final Vec3 stood;
    private final Ground land;
    /** The next of the nearest to look at, or -1 before the first look at all. */
    private int next = -1;
    /** Where it is to be, once {@link #seek} is done; null where there is no such place. */
    @Nullable Vec3 found;

    Stands(final Life life) {
        this(life.mob, life.grown.tree(), life::inArea, life.kept.home, life.kept.stood);
    }

    /** For one that need not be in the world yet. */
    Stands(final Mob mob, final Tree tree, final Predicate<Vec3> area, final Vec3 home, @Nullable final Vec3 stood) {
        this.mob = mob;
        this.area = area;
        this.home = home;
        this.stood = stood;
        double wide = mob.getBbWidth();
        double high = mob.getBbHeight();
        for (final Object box : tree.body.boxes.values()) { // it may be low just now, and rise there
            wide = Math.max(wide, (Double) ((List<?>) box).get(0));
            high = Math.max(high, (Double) ((List<?>) box).get(1));
        }
        land = new Ground(mob, wide, high);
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
        return Double.isNaN(y) || !land.room(at.x, y, at.z) || !area.test(there) ? null : there;
    }

    /** Whether it has no room where it is, and its home cannot be looked at yet. Elsewhere it goes home by itself. */
    boolean waits() {
        final Vec3 at = mob.position();
        return !homeKnown() && !land.room(at.x, at.y, at.z);
    }

    /** Whether the land at its home can be looked at yet. */
    boolean homeKnown() {
        return land.known(home);
    }

    /**
     * Where it is to be as its land is back: where it last stood well, for as long as that holds; else at home; else at the
     * nearest place to it. Null where there is none.
     */
    @Nullable
    Vec3 back() {
        seek(Integer.MAX_VALUE);
        return found;
    }

    /**
     * The same, no more than so many places about home at a time: where there is none, it has to look at all of some two thousand.
     * True once it is done.
     */
    boolean seek(final int most) {
        if (next < 0) {
            next = 0;
            found = stood == null ? null : on(stood, 1);
            if (found == null && (stood == null || !land.known(stood) || !homeKnown())) found = on(mob.position(), 1); // no word of it, or that land is not back: it stays, if it can
            if (found != null) return true;
        }
        if (!homeKnown()) return true;
        for (int n = 0; n < most && next < NEAREST.size(); n++) {
            found = on(home.add(NEAREST.get(next)), next == 0 ? 1 : 0.5);
            next++;
            if (found != null) return true;
        }
        return next == NEAREST.size();
    }
}
