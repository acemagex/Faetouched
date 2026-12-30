package dev.acemagex.stint.step;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.TracePathSource;
import dev.acemagex.stint.api.TracePoint;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * {@code stint:points} (0.7.0, docs/data-formats-carving-and-patterns.md): paths written out in data, each point {@code [x, y, z]} in
 * blocks from the target's origin (the lowest corner of its members; an entity's position). A path is a list of
 * points, or {@code { "points": [...], "face": <direction> }} naming the outward normal of every point (a carved body's
 * cells, which the world's blocks cannot tell); otherwise each point's normal is read from the world when the step
 * begins (a point on a block face between a solid block and an open one faces the open one; up when it cannot tell).
 */
public final class PointsSource implements TracePathSource {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "points");
    public static final PointsSource INSTANCE = new PointsSource();
    public static final int MAX_PATHS = 16;
    public static final int MAX_POINTS = 64;
    public static final int MAX_TOTAL = 256;
    /** Every point within this many blocks of the origin (a shown point is a short in 1/512 of a block). */
    public static final double MAX_REACH = 63;

    /** One path as read: its points from the origin, and its face when named. */
    public record Path(List<Vec3> points, Optional<Direction> face) { }

    private PointsSource() {
    }

    @Override
    public DataResult<Object> settings(final JsonObject json) {
        try {
            for (final String k : json.keySet()) if (!Set.of("paths").contains(k)) throw new IllegalArgumentException("stint:points has no key \"" + k + "\"");
            if (!json.has("paths") || !json.get("paths").isJsonArray()) throw new IllegalArgumentException("stint:points: \"paths\" is a list of 1 to " + MAX_PATHS + " paths");
            final JsonArray arr = json.getAsJsonArray("paths");
            if (arr.isEmpty() || arr.size() > MAX_PATHS) throw new IllegalArgumentException("stint:points holds 1 to " + MAX_PATHS + " paths, not " + arr.size());
            final List<Path> out = new ArrayList<>();
            int total = 0;
            for (final JsonElement e : arr) {
                JsonElement pts = e;
                Optional<Direction> face = Optional.empty();
                if (e.isJsonObject()) {
                    final JsonObject o = e.getAsJsonObject();
                    for (final String k : o.keySet()) if (!Set.of("points", "face").contains(k)) throw new IllegalArgumentException("stint:points: a path has no key \"" + k + "\"");
                    pts = o.get("points");
                    if (o.has("face")) {
                        final Direction d = o.get("face").isJsonPrimitive() ? Direction.byName(o.get("face").getAsString()) : null;
                        if (d == null) throw new IllegalArgumentException("stint:points: a path's \"face\" is a direction (up, down, north, south, west, east), not " + o.get("face"));
                        face = Optional.of(d);
                    }
                }
                if (pts == null || !pts.isJsonArray()) throw new IllegalArgumentException("stint:points: a path is a list of [x, y, z] points");
                final JsonArray pa = pts.getAsJsonArray();
                if (pa.size() < 2 || pa.size() > MAX_POINTS) throw new IllegalArgumentException("stint:points: a path holds 2 to " + MAX_POINTS + " points, not " + pa.size());
                final List<Vec3> points = new ArrayList<>();
                for (final JsonElement p : pa) {
                    if (!p.isJsonArray() || p.getAsJsonArray().size() != 3) throw new IllegalArgumentException("stint:points: a point is [x, y, z], not " + p);
                    final double[] v = new double[3];
                    for (int i = 0; i < 3; i++) {
                        final JsonElement n = p.getAsJsonArray().get(i);
                        if (!n.isJsonPrimitive() || !n.getAsJsonPrimitive().isNumber() || !Double.isFinite(n.getAsDouble()) || Math.abs(n.getAsDouble()) > MAX_REACH) {
                            throw new IllegalArgumentException("stint:points: a point's coordinates are numbers within " + MAX_REACH + " blocks of the target, not " + p);
                        }
                        v[i] = n.getAsDouble();
                    }
                    points.add(new Vec3(v[0], v[1], v[2]));
                }
                total += points.size();
                out.add(new Path(List.copyOf(points), face));
            }
            if (total > MAX_TOTAL) throw new IllegalArgumentException("stint:points holds at most " + MAX_TOTAL + " points in all, not " + total);
            return DataResult.success(List.copyOf(out));
        } catch (final IllegalArgumentException ex) {
            return DataResult.error(ex::getMessage);
        }
    }

    /** The target's origin: its members' lowest corner, or an entity's position; null when unknown. */
    public static Vec3 origin(final StepContext<?, ?> ctx) {
        final List<BlockPos> members = ctx.record().target().members();
        if (!members.isEmpty()) return Vec3.atLowerCornerOf(CarveStep.origin(members));
        if (ctx.record().identity().id() instanceof TargetId.OfEntity e) {
            final net.minecraft.world.entity.Entity ent = ctx.level().getEntity(e.uuid());
            return ent == null ? null : ent.position();
        }
        return null;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<List<TracePoint>> paths(final StepContext<?, ?> ctx, final Object settings) {
        final Vec3 o = origin(ctx);
        if (o == null) return List.of();
        final List<List<TracePoint>> out = new ArrayList<>();
        for (final Path p : (List<Path>) settings) {
            final List<TracePoint> pts = new ArrayList<>();
            for (final Vec3 v : p.points()) {
                final Vec3 at = o.add(v);
                pts.add(new TracePoint(at, p.face().map(d -> new Vec3(d.getStepX(), d.getStepY(), d.getStepZ())).orElseGet(() -> normal(ctx.level(), at))));
            }
            out.add(List.copyOf(pts));
        }
        return out;
    }

    /** A point on a block face between a solid block and an open one: the open side's direction; up when it cannot tell. */
    static Vec3 normal(final ServerLevel level, final Vec3 at) {
        final double[] c = {at.x, at.y, at.z};
        for (int axis = 0; axis < 3; axis++) {
            final double r = Math.rint(c[axis]);
            if (Math.abs(c[axis] - r) > 0.01) continue;
            final double[] lo = c.clone();
            final double[] hi = c.clone();
            lo[axis] = r - 0.5;
            hi[axis] = r + 0.5;
            final BlockPos below = BlockPos.containing(lo[0], lo[1], lo[2]);
            final BlockPos above = BlockPos.containing(hi[0], hi[1], hi[2]);
            final boolean solidLo = !level.getBlockState(below).getCollisionShape(level, below).isEmpty();
            final boolean solidHi = !level.getBlockState(above).getCollisionShape(level, above).isEmpty();
            if (solidLo != solidHi) {
                final double[] n = new double[3];
                n[axis] = solidLo ? 1 : -1;
                return new Vec3(n[0], n[1], n[2]);
            }
        }
        return new Vec3(0, 1, 0);
    }
}
