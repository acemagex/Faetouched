package dev.acemagex.stint.step;

import dev.acemagex.heddle.api.Anchor;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Spike accuracy (docs/api-sketch-0.3.md, section 5): the ideal places for a step's props, spread as far apart over
 * the target's exposed faces as they allow, and a prop's accuracy against them. Pure and deterministic, so the
 * server's ideal places are the ones every client is shown.
 */
public final class Ideals {

    private Ideals() {
    }

    /**
     * {@code count} ideal places among the cell centres of the exposed faces: the first nearest the members' centre,
     * each next the cell farthest from those already picked (ties to the earlier cell in member, face, cell order).
     * Fewer when there are fewer cells.
     */
    public static List<Anchor.Face> pick(final List<BlockPos> members, final Predicate<BlockPos> full, final int grid, final int count) {
        final List<Anchor.Face> cells = new ArrayList<>();
        for (final VeinFaces.FaceRef f : VeinFaces.exposed(members, full)) {
            for (int cv = 0; cv < grid; cv++) for (int cu = 0; cu < grid; cu++) cells.add(VeinFaces.cell(f.pos(), f.face(), grid, cu, cv));
        }
        final List<Anchor.Face> out = new ArrayList<>();
        if (cells.isEmpty() || count <= 0 || members.isEmpty()) return out;
        final Vec3 centre = centre(members);
        int first = 0;
        for (int i = 1; i < cells.size(); i++) if (cells.get(i).world().distanceToSqr(centre) < cells.get(first).world().distanceToSqr(centre) - 1e-9) first = i;
        out.add(cells.get(first));
        while (out.size() < Math.min(count, cells.size())) {
            int best = -1;
            double bestD = -1;
            for (int i = 0; i < cells.size(); i++) {
                double d = Double.MAX_VALUE;
                for (final Anchor.Face o : out) d = Math.min(d, cells.get(i).world().distanceTo(o.world()));
                if (d > bestD + 1e-9) {
                    bestD = d;
                    best = i;
                }
            }
            out.add(cells.get(best));
        }
        return out;
    }

    /**
     * 0.8.0 ({@code "layout": "sphere"}, docs/api-sketch-0.8.md, section 2): {@code count} ideal places laid evenly round
     * the whole vein, buried faces included: the lattice's directions stretched to the vein's half-extents round its
     * members' mean centre, each brought to the nearest free cell of the outer shell (ties to the earlier cell in member,
     * face, cell order).
     */
    public static List<Anchor.Face> sphere(final List<BlockPos> members, final List<VeinFaces.FaceRef> shell, final int grid, final int count) {
        return sphere(members, shell, grid, count, 0);
    }

    /** The same, its directions turned about the vertical by {@code turn} radians (0.15.0). */
    public static List<Anchor.Face> sphere(final List<BlockPos> members, final List<VeinFaces.FaceRef> shell, final int grid, final int count, final double turn) {
        final List<Anchor.Face> cells = new ArrayList<>();
        for (final VeinFaces.FaceRef f : shell) {
            for (int cv = 0; cv < grid; cv++) for (int cu = 0; cu < grid; cu++) cells.add(VeinFaces.cell(f.pos(), f.face(), grid, cu, cv));
        }
        if (members.isEmpty()) return new ArrayList<>();
        return onto(cells, centre(members), half(members), count, turn);
    }

    /** The {@code count} lattice directions stretched by {@code half} round {@code centre}, each onto the nearest of {@code cells} not yet taken. */
    static List<Anchor.Face> onto(final List<Anchor.Face> cells, final Vec3 centre, final Vec3 half, final int count) {
        return onto(cells, centre, half, count, 0);
    }

    static List<Anchor.Face> onto(final List<Anchor.Face> cells, final Vec3 centre, final Vec3 half, final int count, final double turn) {
        final double cos = StrictMath.cos(turn);
        final double sin = StrictMath.sin(turn);
        final List<Vec3> at = new ArrayList<>(cells.size());
        for (final Anchor.Face c : cells) at.add(c.world());
        final boolean[] taken = new boolean[cells.size()];
        final List<Anchor.Face> out = new ArrayList<>();
        for (int k = 0; k < count && out.size() < cells.size(); k++) {
            final Vec3 e = direction(k, count);
            final Vec3 d = new Vec3(e.x * cos - e.z * sin, e.y, e.x * sin + e.z * cos);
            final Vec3 want = centre.add(d.x * half.x, d.y * half.y, d.z * half.z);
            int best = -1;
            double bestD = Double.MAX_VALUE;
            for (int i = 0; i < at.size(); i++) {
                if (taken[i]) continue;
                final double q = at.get(i).distanceTo(want);
                if (q < bestD - 1e-9) {
                    bestD = q;
                    best = i;
                }
            }
            taken[best] = true;
            out.add(cells.get(best));
        }
        return out;
    }

    /** Direction {@code k} of {@code n} spread evenly over a sphere (a Fibonacci lattice), fixed in the world's axes. */
    static Vec3 direction(final int k, final int n) {
        final double y = 1 - (2.0 * k + 1) / n;
        final double r = StrictMath.sqrt(Math.max(0, 1 - y * y));
        final double a = k * Math.PI * (3 - StrictMath.sqrt(5));
        return new Vec3(r * StrictMath.cos(a), y, r * StrictMath.sin(a));
    }

    /** The members' mean centre. */
    static Vec3 centre(final List<BlockPos> members) {
        double x = 0, y = 0, z = 0;
        for (final BlockPos m : members) {
            x += m.getX() + 0.5;
            y += m.getY() + 0.5;
            z += m.getZ() + 0.5;
        }
        return new Vec3(x / members.size(), y / members.size(), z / members.size());
    }

    /** The members' box: its lowest corner and its highest, in block edges. */
    static Vec3[] box(final List<BlockPos> members) {
        double x0 = Double.MAX_VALUE, y0 = Double.MAX_VALUE, z0 = Double.MAX_VALUE;
        double x1 = -Double.MAX_VALUE, y1 = -Double.MAX_VALUE, z1 = -Double.MAX_VALUE;
        for (final BlockPos m : members) {
            x0 = Math.min(x0, m.getX());
            y0 = Math.min(y0, m.getY());
            z0 = Math.min(z0, m.getZ());
            x1 = Math.max(x1, m.getX() + 1);
            y1 = Math.max(y1, m.getY() + 1);
            z1 = Math.max(z1, m.getZ() + 1);
        }
        return new Vec3[] {new Vec3(x0, y0, z0), new Vec3(x1, y1, z1)};
    }

    /** Half the members' box on each axis. */
    static Vec3 half(final List<BlockPos> members) {
        final Vec3[] b = box(members);
        return b[1].subtract(b[0]).scale(0.5);
    }

    /** The index of the ideal place nearest {@code at} among those not yet taken, or -1 when every one is taken. */
    public static int nearest(final List<Anchor.Face> ideals, final List<Integer> taken, final Anchor.Face at) {
        int best = -1;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < ideals.size(); i++) {
            if (taken.contains(i)) continue;
            final double d = ideals.get(i).world().distanceTo(at.world());
            if (d < bestD - 1e-9) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    /**
     * The ideal place a prop set at {@code at} takes: the nearest not yet taken, when the prop's accuracy against it is
     * above 0; -1 when none (a prop scoring 0 takes no place, so a later prop on its own marker still finds it).
     */
    public static int match(final List<Anchor.Face> ideals, final List<Integer> taken, final Anchor.Face at, final double radius) {
        final int i = nearest(ideals, taken, at);
        return i >= 0 && accuracy(ideals.get(i).world().distanceTo(at.world()), radius) > 0 ? i : -1;
    }

    /** A prop's accuracy: 1 on its ideal place, falling to 0 at {@code radius} blocks from it. */
    public static double accuracy(final double distance, final double radius) {
        if (radius <= 0) return distance <= 1e-9 ? 1 : 0;
        return Math.max(0, 1 - distance / radius);
    }

    /** The step's score: the mean of its props' accuracy over the count wanted (a prop never set counts 0). */
    public static double score(final List<Double> accuracies, final int count) {
        if (count <= 0) return 1;
        double sum = 0;
        for (final double a : accuracies) sum += a;
        return Math.max(0, Math.min(1, sum / count));
    }
}
