package dev.acemagex.stint.table;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.TracePathSource;
import dev.acemagex.stint.api.TracePoint;
import dev.acemagex.stint.api.TraceSurface;
import dev.acemagex.stint.api.Traced;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * {@code stint:side} (0.31.0, docs/tracing-table.md): lines on the side of a piece that is worked on a tracing table. Each point is
 * {@code [right, up]} in blocks from the middle of that side's part, as it is seen from in front with the piece held upright.
 */
public final class SideSource implements TracePathSource {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "side");
    private static final Logger LOG = LogUtils.getLogger();
    private static final int MAX_LINES = 16;
    private static final int MAX_POINTS = 64;
    private static final int MAX_TOTAL = 256;
    private static final double MAX_OFF = 1;

    /** The lines, each x, y, x, y, ... */
    public record Lines(List<List<Double>> lines) { }

    @Override
    public DataResult<Object> settings(final JsonObject json) {
        try {
            for (final String k : json.keySet()) if (!k.equals("lines")) throw new IllegalArgumentException("stint:side has no key \"" + k + "\"");
            if (!(json.get("lines") instanceof JsonArray all) || all.isEmpty() || all.size() > MAX_LINES) {
                throw new IllegalArgumentException("stint:side: \"lines\" is a list of 1 to " + MAX_LINES + " lines");
            }
            final List<List<Double>> out = new ArrayList<>();
            int total = 0;
            for (final JsonElement e : all) {
                if (!(e instanceof JsonArray line) || line.size() < 2 || line.size() > MAX_POINTS) throw new IllegalArgumentException("stint:side: a line is a list of 2 to " + MAX_POINTS + " points");
                total += line.size();
                final List<Double> flat = new ArrayList<>();
                for (final JsonElement p : line) {
                    if (!(p instanceof JsonArray at) || at.size() != 2) throw new IllegalArgumentException("stint:side: a point is [right, up], not " + p);
                    for (final JsonElement n : at) {
                        if (!n.isJsonPrimitive() || !n.getAsJsonPrimitive().isNumber() || !(Math.abs(n.getAsDouble()) <= MAX_OFF)) {
                            throw new IllegalArgumentException("stint:side: a point lies within " + MAX_OFF + " block of the middle, not at " + p);
                        }
                        flat.add(n.getAsDouble());
                    }
                }
                out.add(List.copyOf(flat));
            }
            if (total > MAX_TOTAL) throw new IllegalArgumentException("stint:side holds at most " + MAX_TOTAL + " points in all, not " + total);
            return DataResult.success(new Lines(List.copyOf(out)));
        } catch (final IllegalArgumentException ex) {
            return DataResult.error(ex::getMessage);
        }
    }

    private static Optional<TracingTableEntity> table(final StepContext<?, ?> ctx) {
        return ctx.record().identity().id() instanceof TargetId.AtBlock at ? TracingTables.at(ctx.level(), at.pos()) : Optional.empty();
    }

    @Override
    public List<List<TracePoint>> paths(final StepContext<?, ?> ctx, final Object settings) {
        final Front front = table(ctx).flatMap(TracingTableEntity::front).orElse(null);
        if (front == null) return List.of();
        final Direction to = front.toward();
        final Vec3 normal = new Vec3(to.getStepX(), to.getStepY(), to.getStepZ());
        final List<List<TracePoint>> out = new ArrayList<>();
        for (final List<Double> line : ((Lines) settings).lines()) {
            final List<TracePoint> points = new ArrayList<>();
            for (int i = 0; i < line.size(); i += 2) {
                if (!front.side().holds(line.get(i), line.get(i + 1))) {
                    LOG.error("Stint: a line of {} leaves the part of a side its piece is traced on, {} by {} blocks, at [{}, {}]: it cannot be traced",
                            ctx.record().targetFile(), front.side().width(), front.side().height(), line.get(i), line.get(i + 1));
                    return List.of();
                }
                points.add(new TracePoint(front.at(line.get(i), line.get(i + 1)), normal));
            }
            out.add(points);
        }
        return out;
    }

    @Override
    public Optional<TraceSurface> surface(final StepContext<?, ?> ctx, final Object settings) {
        return table(ctx).flatMap(TracingTableEntity::front).map(Front::surface);
    }

    @Override
    public Traced traced(final StepContext<?, ?> ctx, final Object settings) {
        return table(ctx).flatMap(t -> TracingTables.halfTraced(t.held()).of(t.side(), ctx.record().targetFile(), ctx.step())).orElse(Traced.NONE);
    }
}
