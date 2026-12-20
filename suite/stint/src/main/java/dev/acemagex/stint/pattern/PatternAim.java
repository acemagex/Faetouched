package dev.acemagex.stint.pattern;

import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.api.CellSnapshot;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.ShapeHit;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.Vec3;

/**
 * Where a ray through the log lands (docs/api-sketch-patterns.md, 4.2): on a solid cell, or else on the backstop, the
 * inside of the log's box where the ray leaves it or, with a layer set, that layer. {@code face} is the side of the cell
 * toward the player and {@code point} the place hit, in cells. Pure: every position is in cells of the log's own frame.
 */
public record PatternAim(int cell, Direction face, Vec3 point, boolean backstop) {

    /** One layer of cells across an axis. */
    public record Layer(Direction.Axis axis, int at) {
        /** The layer {@code by} cells on, kept inside the log. */
        public Layer moved(final Size size, final int by) {
            return new Layer(axis, Math.max(0, Math.min(size.along(axis.ordinal()) - 1, at + by)));
        }
    }

    /** The first cell of what an added cube or line covers: the empty cell in front of a solid one, or the backstop's own. */
    public Vec3i addAt(final Size size) {
        final Vec3i c = size.at(cell);
        return backstop ? c : c.relative(face);
    }

    /** Where the ray lands; empty when it misses the log's box, or with a layer set meets neither a cell nor the layer. */
    public static Optional<PatternAim> cast(final CellMask cells, final Vec3 from, final Vec3 to, final Optional<Layer> layer) {
        final Size size = Size.of(cells);
        final double r = 1.0 / cells.resolution();
        final Optional<ShapeHit> solid = new PickShape.Cells(new CellSnapshot(0, 0, cells)).clip(from.scale(r), to.scale(r));
        if (layer.isPresent()) {
            final Optional<PatternAim> on = layerAim(size, from, to, layer.get());
            final double reached = on.isEmpty() ? Double.MAX_VALUE : on.get().point().distanceTo(from);
            if (solid.isPresent() && solid.get().point().scale(cells.resolution()).distanceTo(from) <= reached) return solid.map(h -> solid(h, cells.resolution()));
            return on;
        }
        return solid.map(h -> solid(h, cells.resolution())).or(() -> wall(size, from, to));
    }

    private static PatternAim solid(final ShapeHit h, final int resolution) {
        return new PatternAim(h.part(), h.face(), h.point().scale(resolution), false);
    }

    /** The cell of one layer the ray crosses, whatever stands before it (a plane's second corner). */
    public static OptionalInt onLayer(final Size size, final Vec3 from, final Vec3 to, final Layer layer) {
        final Optional<PatternAim> a = layerAim(size, from, to, layer);
        return a.isPresent() ? OptionalInt.of(a.get().cell()) : OptionalInt.empty();
    }

    /** Whether the ray passes through the log's box at all, and how far along it enters (0 to 1). */
    public static Optional<Double> enters(final Size size, final Vec3 from, final Vec3 to) {
        final double[] t = box(size, from, to);
        return t == null ? Optional.empty() : Optional.of(t[0]);
    }

    private static Optional<PatternAim> layerAim(final Size size, final Vec3 from, final Vec3 to, final Layer layer) {
        final int a = layer.axis().ordinal();
        final double[] o = {from.x, from.y, from.z};
        final double[] d = {to.x - from.x, to.y - from.y, to.z - from.z};
        if (Math.abs(d[a]) < 1e-9) return Optional.empty();
        final double t = (layer.at() + 0.5 - o[a]) / d[a];
        if (t < 0 || t > 1) return Optional.empty();
        final int[] c = new int[3];
        for (int i = 0; i < 3; i++) c[i] = i == a ? layer.at() : (int) Math.floor(o[i] + d[i] * t);
        if (!size.inside(c[0], c[1], c[2])) return Optional.empty();
        return Optional.of(new PatternAim(size.index(c[0], c[1], c[2]), toward(a, d[a]), new Vec3(o[0] + d[0] * t, o[1] + d[1] * t, o[2] + d[2] * t), true));
    }

    /** The inside of the box where the ray leaves it. */
    private static Optional<PatternAim> wall(final Size size, final Vec3 from, final Vec3 to) {
        final double[] t = box(size, from, to);
        // a ray that ends inside the box reaches no wall
        if (t == null || t[2] < 0) return Optional.empty();
        final double[] o = {from.x, from.y, from.z};
        final double[] d = {to.x - from.x, to.y - from.y, to.z - from.z};
        final int a = (int) t[2];
        final int[] c = new int[3];
        for (int i = 0; i < 3; i++) {
            final int n = size.along(i);
            c[i] = i == a ? (d[i] > 0 ? n - 1 : 0) : Math.max(0, Math.min(n - 1, (int) Math.floor(o[i] + d[i] * t[1])));
        }
        return Optional.of(new PatternAim(size.index(c[0], c[1], c[2]), toward(a, d[a]), new Vec3(o[0] + d[0] * t[1], o[1] + d[1] * t[1], o[2] + d[2] * t[1]), true));
    }

    /** {enter, leave, the axis it leaves by or -1 when it ends inside}; null for a miss. */
    private static double[] box(final Size size, final Vec3 from, final Vec3 to) {
        final double[] o = {from.x, from.y, from.z};
        final double[] d = {to.x - from.x, to.y - from.y, to.z - from.z};
        double in = 0;
        double out = 1;
        int by = -1;
        for (int i = 0; i < 3; i++) {
            final double n = size.along(i);
            if (Math.abs(d[i]) < 1e-12) {
                if (o[i] < 0 || o[i] > n) return null;
                continue;
            }
            final double t0 = (d[i] > 0 ? -o[i] : n - o[i]) / d[i];
            final double t1 = (d[i] > 0 ? n - o[i] : -o[i]) / d[i];
            in = Math.max(in, t0);
            if (t1 < out) {
                out = t1;
                by = i;
            }
        }
        return in > out ? null : new double[] {in, out, by};
    }

    /** The side of a cell that a ray going {@code delta} along an axis comes from. */
    private static Direction toward(final int axis, final double delta) {
        return Direction.fromAxisAndDirection(Direction.Axis.values()[axis], delta > 0 ? Direction.AxisDirection.NEGATIVE : Direction.AxisDirection.POSITIVE);
    }
}
