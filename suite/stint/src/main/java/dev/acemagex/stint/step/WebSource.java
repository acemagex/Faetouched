package dev.acemagex.stint.step;

import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.TracePathSource;
import dev.acemagex.stint.api.TracePoint;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * The path source {@code stint:web} (0.8.0, docs/api-sketch-0.8.md, section 3): the web a trace follows over a vein, laid
 * over its outer shell through the wrap points and the props an earlier {@code stint:set_props} step set
 * ({@link Web#wrapped}), a path for each leg between two props. A joint with no path falls back to the web through the
 * props alone, logged; with neither, the trace passes unscored ({@link #passesWithoutPaths}), so a vein is never stuck.
 */
public final class WebSource implements TracePathSource {

    private static final Logger LOG = LogUtils.getLogger();
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "web");
    public static final WebSource INSTANCE = new WebSource();
    private static final Set<String> KEYS = Set.of("along", "wrap", "max_gap");

    /** The props' step, the wrap points and how far a joint may run over the faces. */
    public record Settings(String along, int wrap, double maxGap) { }

    private WebSource() {
    }

    @Override
    public DataResult<Object> settings(final JsonObject json) {
        try {
            final Json j = new Json("stint:web", json, null);
            j.only(KEYS);
            return DataResult.success(new Settings(j.stepId("along"), j.integer("wrap", Web.MAX_WRAP, 0, Web.MAX_WRAP), j.number("max_gap", 32, 1, 64)));
        } catch (final IllegalArgumentException ex) {
            return DataResult.error(ex::getMessage);
        }
    }

    @Override
    public boolean passesWithoutPaths(final Object settings) {
        return true;
    }

    @Override
    public List<List<TracePoint>> paths(final StepContext<?, ?> ctx, final Object settings) {
        final Settings s = (Settings) settings;
        final List<BlockPos> members = VeinFaces.members(ctx);
        final List<Anchor.Face> props = new ArrayList<>();
        for (final PropLine l : ctx.props(s.along())) if (l.at() instanceof Anchor.Face f) props.add(f);
        if (members.isEmpty()) return List.of();
        final Optional<List<List<Anchor.Face>>> web = web(Shell.of(members), members, props, s);
        if (web.isEmpty()) LOG.warn("Stint: step {} of {}: no web joins the vein: the trace is passed unscored", ctx.step(), ctx.record().identity().asKey());
        return web.map(WebSource::paths).orElse(List.of());
    }

    /** The wrapped web, or the web through the props alone when it cannot be laid. */
    static Optional<List<List<Anchor.Face>>> web(final Shell shell, final List<BlockPos> members, final List<Anchor.Face> props, final Settings s) {
        final Optional<List<List<Anchor.Face>>> web = Web.wrapped(shell, members, props, s.wrap(), s.maxGap());
        if (web.isPresent() || s.wrap() == 0) return web;
        LOG.warn("Stint: a web of {} wrap points cannot be laid over {} members: the web through the {} props alone", s.wrap(), members.size(), props.size());
        return Web.wrapped(shell, members, props, 0, s.maxGap());
    }

    /** The legs as a trace's paths: one of more than {@link PointsSource#MAX_POINTS} points is cut, the pieces sharing their end point. */
    static List<List<TracePoint>> paths(final List<List<Anchor.Face>> legs) {
        final List<List<TracePoint>> out = new ArrayList<>();
        for (final List<Anchor.Face> leg : legs) {
            final List<TracePoint> pts = new ArrayList<>();
            for (final Anchor.Face f : leg) pts.add(new TracePoint(f.world(), Vec3.atLowerCornerOf(f.face().getNormal())));
            for (int from = 0; from < pts.size() - 1; from += PointsSource.MAX_POINTS - 1) {
                out.add(List.copyOf(pts.subList(from, Math.min(pts.size(), from + PointsSource.MAX_POINTS))));
            }
        }
        return out;
    }
}
