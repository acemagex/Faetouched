package dev.acemagex.stint.step;

import com.mojang.logging.LogUtils;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.TracePathSource;
import dev.acemagex.stint.api.TracePoint;
import dev.acemagex.stint.work.Workpiece;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * What {@code stint:trace} and {@code stint:chisel} share (0.11.0, docs/api-sketch-0.11.md, section 1; the trace's own
 * until then): the paths a source gives when the step begins, checked against the bounds, kept flat in the step's state
 * and shown to clients. Internal.
 */
final class Line {

    private static final Logger LOG = LogUtils.getLogger();

    private Line() {
    }

    /** Paths as a state keeps them: world points flattened x, y, z; each path's point count; each point's normal as a face byte. */
    record Flat(List<Double> points, List<Integer> counts, List<Byte> faces) {
        static Flat of(final List<List<TracePoint>> paths) {
            final List<Double> pts = new ArrayList<>();
            final List<Integer> counts = new ArrayList<>();
            final List<Byte> faces = new ArrayList<>();
            for (final List<TracePoint> p : paths) {
                counts.add(p.size());
                for (final TracePoint t : p) {
                    pts.add(t.at().x);
                    pts.add(t.at().y);
                    pts.add(t.at().z);
                    faces.add(faceByte(t.normal()));
                }
            }
            return new Flat(pts, counts, faces);
        }
    }

    /**
     * The paths moved onto the points clients are shown (1/512 of a block from the origin): stations worked out on either
     * side are then the same ones, and a line cut whole has no pale end left (0.11.0).
     */
    static List<List<TracePoint>> asShown(final List<List<TracePoint>> paths, final Vec3 origin) {
        final List<List<TracePoint>> out = new ArrayList<>();
        for (final List<TracePoint> p : paths) {
            final List<Vec3> at = Tracing.unquantise(Tracing.quantise(p.stream().map(TracePoint::at).toList(), origin), origin);
            final List<TracePoint> moved = new ArrayList<>();
            for (int i = 0; i < p.size(); i++) moved.add(new TracePoint(at.get(i), p.get(i).normal()));
            out.add(moved);
        }
        return out;
    }

    /** 0.14.0: a state's flat points, each moved by whole blocks. */
    static List<Double> moved(final List<Double> points, final net.minecraft.core.Vec3i by) {
        final List<Double> out = new ArrayList<>(points.size());
        for (int i = 0; i < points.size(); i++) out.add(points.get(i) + (i % 3 == 0 ? by.getX() : i % 3 == 1 ? by.getY() : by.getZ()));
        return out;
    }

    /** The points of each path, from a state's flat form. */
    static List<List<Vec3>> paths(final List<Double> points, final List<Integer> counts) {
        final List<List<Vec3>> out = new ArrayList<>();
        int k = 0;
        for (final int n : counts) {
            final List<Vec3> p = new ArrayList<>(n);
            for (int j = 0; j < n; j++, k += 3) p.add(new Vec3(points.get(k), points.get(k + 1), points.get(k + 2)));
            out.add(p);
        }
        return out;
    }

    /** The paths a source gives now, checked against the bounds; empty with a reason when they break one. */
    static Optional<List<List<TracePoint>>> read(final Function<ResourceLocation, Optional<TracePathSource>> sources, final ResourceLocation source,
                                                 final Object settings, final StepContext<?, ?> ctx, final StringBuilder why) {
        final Optional<TracePathSource> src = sources.apply(source);
        if (src.isEmpty()) {
            why.append("no path source ").append(source);
            return Optional.empty();
        }
        final List<List<TracePoint>> paths;
        try {
            paths = src.get().paths(ctx, settings);
        } catch (final RuntimeException ex) {
            LOG.error("Stint: the trace path source {} threw: {}", source, ex.toString());
            why.append("its path source failed");
            return Optional.empty();
        }
        final Vec3 o = PointsSource.origin(ctx);
        int total = 0;
        if (paths == null || paths.isEmpty() || paths.size() > PointsSource.MAX_PATHS || o == null) {
            why.append("no paths");
            return Optional.empty();
        }
        for (final List<TracePoint> p : paths) {
            if (p.size() < 2 || p.size() > PointsSource.MAX_POINTS) {
                why.append("a path of ").append(p.size()).append(" points");
                return Optional.empty();
            }
            for (final TracePoint t : p) {
                final Vec3 d = t.at().subtract(o);
                if (Math.abs(d.x) > PointsSource.MAX_REACH || Math.abs(d.y) > PointsSource.MAX_REACH || Math.abs(d.z) > PointsSource.MAX_REACH) {
                    why.append("a point too far from the target");
                    return Optional.empty();
                }
            }
            total += p.size();
        }
        if (total > PointsSource.MAX_TOTAL) {
            why.append(total).append(" points");
            return Optional.empty();
        }
        return Optional.of(paths);
    }

    /**
     * Whether the target holds a workpiece two blocks tall: it is carved, and takes no line, since its cells are no volume
     * the two halves of a trace or a chisel know (0.10.0; asked before whether a step passes without paths).
     */
    static boolean onTallPiece(final StepContext<?, ?> ctx) {
        for (final BlockPos p : ctx.record().target().members()) {
            if (Workpiece.part(ctx.level().getBlockState(p)).filter(x -> x != Workpiece.Part.SINGLE).isPresent()) return true;
        }
        return false;
    }

    /** Whether a source with no usable path passes its step, unscored, instead of refusing to begin. */
    static boolean passesWithoutPaths(final Function<ResourceLocation, Optional<TracePathSource>> sources, final ResourceLocation source, final Object settings) {
        return sources.apply(source).map(s -> s.passesWithoutPaths(settings)).orElse(false);
    }

    /** A normal as a face byte (0 to 5, the game's 3D data order), or 6 when it is no axis. */
    static byte faceByte(final Vec3 n) {
        if (n.lengthSqr() < 1e-6) return 6;
        final Direction d = Direction.getNearest(n.x, n.y, n.z);
        final Vec3 u = new Vec3(d.getStepX(), d.getStepY(), d.getStepZ());
        return u.dot(n.normalize()) > 0.999 ? (byte) d.get3DDataValue() : 6;
    }

    /**
     * Writes the paths into a step's shown data: the record's origin ({@code ox}, {@code oy}, {@code oz}) and {@code paths},
     * each its points quantised (a byte array of big-endian shorts, x, y, z, in 1/512 of a block from the origin) and their
     * faces. Read back by {@link TraceStep#unpack}.
     */
    static void show(final CompoundTag t, final Vec3 o, final List<List<Vec3>> ps, final List<Byte> faces) {
        t.putDouble("ox", o.x);
        t.putDouble("oy", o.y);
        t.putDouble("oz", o.z);
        final ListTag paths = new ListTag();
        int k = 0;
        for (final List<Vec3> p : ps) {
            final short[] q = Tracing.quantise(p, o);
            final byte[] b = new byte[q.length * 2];
            for (int i = 0; i < q.length; i++) {
                b[2 * i] = (byte) (q[i] >> 8);
                b[2 * i + 1] = (byte) q[i];
            }
            final CompoundTag pt = new CompoundTag();
            pt.put("q", new ByteArrayTag(b));
            final byte[] f = new byte[p.size()];
            for (int i = 0; i < p.size(); i++) f[i] = faces.size() > k + i ? faces.get(k + i) : 6;
            pt.put("f", new ByteArrayTag(f));
            k += p.size();
            paths.add(pt);
        }
        t.put("paths", paths);
    }
}
