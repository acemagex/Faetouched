package dev.acemagex.stint.step;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * The order a finish takes a target's blocks in, pure (0.11.0, docs/api-sketch-0.11.md, section 4): the order the light
 * reaches them. Each block's place is the first distance along the paths, all of them end to end, at which the line is
 * nearest to that block, so a block off the web goes with its nearest point.
 */
public final class PopOrder {

    /**
     * How near to the least distance a piece of the line counts as just as near. A line that passes a block twice, out and
     * back, is as near both times but for the last digits, and without this they would choose the pass.
     */
    private static final double NEAR = 1e-10;
    /**
     * Places and distances are compared in steps of this, so two blocks with the same place, apart only in the last digits,
     * count as level; rarely they still round apart, and either order will do.
     */
    private static final double STEP = 1.0 / 4096;

    private PopOrder() {
    }

    /** Where the line is nearest a block: the first distance along all the paths, and how far the block is from it. */
    public record Place(double along, double distance) { }

    private record Key(int member, long along, long distance) { }

    /**
     * The members' indexes in the order they go. Ties go to the nearer block, then to member order. With no paths, by
     * distance from {@code start} (the first prop); with no start either, in member order.
     */
    public static List<Integer> order(final List<List<Vec3>> paths, final List<BlockPos> members, final Vec3 start) {
        final List<Key> keys = new ArrayList<>(members.size());
        for (int i = 0; i < members.size(); i++) {
            final BlockPos m = members.get(i);
            final Place p = place(paths, m);
            if (p != null) keys.add(new Key(i, Math.round(p.along() / STEP), Math.round(p.distance() / STEP)));
            else keys.add(new Key(i, 0, start == null ? 0 : Math.round(Vec3.atCenterOf(m).distanceTo(start) / STEP)));
        }
        // whole numbers, rounded once: "nearly the same" compared in pairs would be no order at all
        keys.sort(Comparator.comparingLong(Key::along).thenComparingLong(Key::distance).thenComparingInt(Key::member));
        return keys.stream().map(Key::member).toList();
    }

    /** A block's place on the paths, or null when they hold no line. */
    public static Place place(final List<List<Vec3>> paths, final BlockPos block) {
        // from the block's own corner, so a vein far from the world's middle is measured as finely: there the last digits
        // of a place are coarser than NEAR, and a line's way back would be taken for nearer than its way out
        final Vec3 corner = Vec3.atLowerCornerOf(block);
        double best = Double.MAX_VALUE;
        for (final List<Vec3> p : paths) {
            for (int i = 1; i < p.size(); i++) {
                final Vec3 a = p.get(i - 1).subtract(corner);
                final Vec3 b = p.get(i).subtract(corner);
                best = Math.min(best, distance(a, b, lowest(a, b)));
            }
        }
        if (best == Double.MAX_VALUE) return null;
        double before = 0;
        for (final List<Vec3> p : paths) {
            for (int i = 1; i < p.size(); i++) {
                final Vec3 a = p.get(i - 1).subtract(corner);
                final Vec3 b = p.get(i).subtract(corner);
                final double t = lowest(a, b);
                if (distance(a, b, t) <= best + NEAR) return new Place(before + t * a.distanceTo(b), best);
                before += a.distanceTo(b);
            }
        }
        throw new IllegalStateException("no nearest place");
    }

    /**
     * Where along a straight piece (0 to 1) it is first nearest the cube. The distance to a cube has one valley along a line,
     * level at the bottom where the line runs along a face; of two places as near, the search keeps the part before the later.
     */
    private static double lowest(final Vec3 a, final Vec3 b) {
        double lo = 0;
        double hi = 1;
        for (int k = 0; k < 80; k++) {
            final double l = lo + (hi - lo) / 3;
            final double h = hi - (hi - lo) / 3;
            if (distance(a, b, l) <= distance(a, b, h)) hi = h;
            else lo = l;
        }
        // the ends exactly: a corner of the line belongs to both its pieces
        double t = (lo + hi) / 2;
        if (distance(a, b, 0) <= distance(a, b, t)) t = 0;
        if (distance(a, b, 1) < distance(a, b, t)) t = 1;
        return t;
    }

    /** How far the place {@code t} along a piece is from the cube at the origin; 0 inside it. */
    private static double distance(final Vec3 a, final Vec3 b, final double t) {
        final Vec3 p = a.lerp(b, t);
        final double x = Math.max(0, Math.max(-p.x, p.x - 1));
        final double y = Math.max(0, Math.max(-p.y, p.y - 1));
        final double z = Math.max(0, Math.max(-p.z, p.z - 1));
        return Math.sqrt(x * x + y * y + z * z);
    }
}
