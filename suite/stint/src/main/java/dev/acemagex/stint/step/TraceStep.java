package dev.acemagex.stint.step;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import dev.acemagex.stint.api.StrokeEnd;
import dev.acemagex.stint.api.StrokeView;
import dev.acemagex.stint.api.TracePathSource;
import dev.acemagex.stint.api.TracePoint;
import dev.acemagex.stint.api.TraceSurface;
import dev.acemagex.stint.api.Traced;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * {@code stint:trace} (0.7.0, docs/carving-and-tracing.md): follows paths with the use button held. A path source
 * named in data gives the paths when the step begins (in world coordinates, kept in the state); the holder's client half
 * draws them and the growing stroke and carries the samples in Heddle's held picks; {@link TracePicks} hands each
 * sample's point here as a server-only act; the server judges it on or off within the tolerance and covers the paths'
 * stations ({@link Tracing}). The step passes when coverage reaches {@code complete}, scoring coverage times accuracy.
 * Never fails by itself; a {@code length} makes it time-gated, and its deadline fails it with the coverage so far.
 *
 * <p>0.11.0 (the author's seventh sitting): what was traced always stays, however many strokes it took and however short
 * they were; 0.8.0's {@code legs}, which could ask for a whole path in one stroke, is gone.
 *
 * <p>0.16.0: with a {@code "stroke"} the first stroke is the only one. A fresh press begins it, and the server's ticks since then
 * bound it. However it ends ({@link StrokeEnd}), the step passes with what it covered.
 *
 * <p>0.30.0: it may begin part-way, with what its source says is traced already, and its view tells what is ({@link Traced}).
 */
public final class TraceStep implements StepType<TraceStep.Settings, TraceStep.State, TraceStep.Act> {

    private static final Logger LOG = LogUtils.getLogger();
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "trace");
    static final String WIDE = "wide";
    static final String HIGH = "high";
    /** The share of the paths that was traced before this step began, told only when some was. */
    public static final String GIVEN = "given";
    /** What Heddle, too, lets a pick lie past the reach. */
    private static final double SLACK = 1;
    private static final Set<String> KEYS = Set.of("path", "tolerance", "complete", "look", "stroke");
    private static final Set<String> STROKE_KEYS = Set.of("within");
    /** A stroke's ticks at most: a minute. */
    private static final int MAX_WITHIN = 1_200;
    private static final Set<String> LOOK_KEYS = Set.of("guide_colour", "stroke_colour", "width", "area");

    /** The looks: the guide's colour, the traced stretches' and the stroke's colour, the ribbons' width; whether the faces to trace are outlined (0.8.0). */
    public record Look(int guide, int stroke, float width, boolean area) {
        public static final Look DEFAULT = new Look(0x90E6D7B0, 0xE0FFC832, 0.04F);

        public Look(final int guide, final int stroke, final float width) {
            this(guide, stroke, width, true);
        }
    }

    /** {@code within}: the server's ticks its one stroke may take; empty when it takes any number of strokes (0.16.0). */
    public record Settings(ResourceLocation source, Object sourceSettings, double tolerance, double complete, Look look, OptionalInt within) { }

    /**
     * The state: the paths as fixed when the step began (world points, flattened x, y, z; normals as a face byte each, 6
     * for none), each path's point count, the covered stations, samples and on-samples, and the last on-sample (stroke,
     * path, distance along it, point) for joining; its one stroke, once begun, when it has only one (0.16.0); the surface
     * the source gave with the paths, if any (0.23.0); and the share that was traced before it began (0.30.0).
     */
    public record State(List<Double> points, List<Integer> counts, List<Byte> faces, long[] covered, int samples, int on,
                        int lastStroke, int lastPath, double lastAlong, List<Double> lastAt, int countedStroke, List<Double> countedAt,
                        Optional<Stroke> stroke, Optional<TraceSurface> surface, double given) implements HasPaths {
        public State(final List<Double> points, final List<Integer> counts, final List<Byte> faces, final long[] covered, final int samples, final int on,
                     final int lastStroke, final int lastPath, final double lastAlong, final List<Double> lastAt, final int countedStroke, final List<Double> countedAt,
                     final Optional<Stroke> stroke, final Optional<TraceSurface> surface) {
            this(points, counts, faces, covered, samples, on, lastStroke, lastPath, lastAlong, lastAt, countedStroke, countedAt, stroke, surface, 0);
        }

        public State(final List<Double> points, final List<Integer> counts, final List<Byte> faces, final long[] covered, final int samples, final int on,
                     final int lastStroke, final int lastPath, final double lastAlong, final List<Double> lastAt, final int countedStroke, final List<Double> countedAt) {
            this(points, counts, faces, covered, samples, on, lastStroke, lastPath, lastAlong, lastAt, countedStroke, countedAt, Optional.empty(), Optional.empty());
        }

        public static final State NONE = new State(List.of(), List.of(), List.of(), new long[0], 0, 0, -1, -1, 0, List.of(), -1, List.of());
        static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.DOUBLE.listOf().optionalFieldOf("points", List.of()).forGetter(State::points),
                Codec.INT.listOf().optionalFieldOf("counts", List.of()).forGetter(State::counts),
                Codec.BYTE.listOf().optionalFieldOf("faces", List.of()).forGetter(State::faces),
                Codec.LONG_STREAM.xmap(s -> s.toArray(), java.util.Arrays::stream).optionalFieldOf("covered", new long[0]).forGetter(State::covered),
                Codec.INT.optionalFieldOf("samples", 0).forGetter(State::samples),
                Codec.INT.optionalFieldOf("on", 0).forGetter(State::on),
                Codec.INT.optionalFieldOf("last_stroke", -1).forGetter(State::lastStroke),
                Codec.INT.optionalFieldOf("last_path", -1).forGetter(State::lastPath),
                Codec.DOUBLE.optionalFieldOf("last_along", 0.0).forGetter(State::lastAlong),
                Codec.DOUBLE.listOf().optionalFieldOf("last_at", List.of()).forGetter(State::lastAt),
                Codec.INT.optionalFieldOf("counted_stroke", -1).forGetter(State::countedStroke),
                Codec.DOUBLE.listOf().optionalFieldOf("counted_at", List.of()).forGetter(State::countedAt),
                Stroke.CODEC.optionalFieldOf("stroke").forGetter(State::stroke),
                TraceSurface.CODEC.optionalFieldOf("surface").forGetter(State::surface),
                Codec.DOUBLE.optionalFieldOf("given", 0.0).forGetter(State::given)).apply(i, State::new));

        /** 0.30.0: paths just laid, with what of them was traced before. */
        static State laid(final Line.Flat f, final Optional<TraceSurface> surface, final Traced before, final double tolerance) {
            final Tracing.Layout layout = Tracing.layout(Line.paths(f.points(), f.counts()), tolerance);
            final BitSet covered = Tracing.covered(layout, before.stretches());
            return new State(f.points(), f.counts(), f.faces(), covered.toLongArray(), before.samples(), before.on(), -1, -1, 0, List.of(), -1, List.of(),
                    Optional.empty(), surface, Tracing.coverage(layout, covered));
        }

        /** 0.30.0: what of the paths is traced, wherever they lie. */
        public Traced traced(final double tolerance) {
            return counts.isEmpty() ? Traced.NONE : new Traced(Tracing.told(Tracing.layout(paths(), tolerance), BitSet.valueOf(covered)), samples, on);
        }

        @Override
        public List<List<Vec3>> paths() {
            return Line.paths(points, counts);
        }

        /** 0.14.0: the same tracing, its workpiece put down elsewhere. */
        State moved(final net.minecraft.core.Vec3i by) {
            return new State(Line.moved(points, by), counts, faces, covered, samples, on, lastStroke, lastPath, lastAlong, Line.moved(lastAt, by),
                    countedStroke, Line.moved(countedAt, by), stroke, surface.map(s -> s.moved(by)), given);
        }

        State with(final Stroke s) {
            return new State(points, counts, faces, covered, samples, on, lastStroke, lastPath, lastAlong, lastAt, countedStroke, countedAt, Optional.of(s), surface, given);
        }

        /** What the api shows of its one stroke. */
        public StrokeView view() {
            return new StrokeView(stroke.map(s -> OptionalLong.of(s.at())).orElse(OptionalLong.empty()), stroke.flatMap(Stroke::end));
        }

        /** Where a sample is: the point it names, or on a surface the middle of the cell it hit; empty where there is no such cell. */
        Optional<Vec3> at(final Sample s) {
            return s.cell().isEmpty() ? Optional.of(s.point()) : surface.flatMap(f -> SurfaceGrid.at(f, s.cell().getAsInt()));
        }
    }

    /** What {@link TracePicks} hands the step of a held button: server-only, never read from a client. */
    public sealed interface Act {
        int stroke();
    }

    /** One sample's point on the paths' surface; {@code again} when a later one of the same report is on it too. */
    public record Sample(int stroke, Vec3 point, OptionalInt cell, boolean again) implements Act {
        public Sample(final int stroke, final Vec3 point) {
            this(stroke, point, OptionalInt.empty(), false);
        }

        /** 0.23.0: on the surface a source gave, by the cell that was hit. */
        static Sample on(final int stroke, final int cell) {
            return new Sample(stroke, Vec3.ZERO, OptionalInt.of(cell), false);
        }

        Sample again(final boolean later) {
            return new Sample(stroke, point, cell, later);
        }
    }

    /** 0.16.0: the button went down on what is traced; for a trace of one stroke, as the two below. */
    public record Pressed(int stroke) implements Act { }

    /** 0.16.0: a sample that missed all that is traced. */
    public record Missed(int stroke) implements Act { }

    /** 0.16.0: the stroke is over, and how. */
    public record Over(int stroke, StrokeEnd how) implements Act { }

    private static final StepFormat<State> STATE = StepFormat.of(State.CODEC, () -> State.NONE);
    private static final StreamCodec<RegistryFriendlyByteBuf, Act> NO_WIRE = StreamCodec.of(
            (buf, c) -> { throw new UnsupportedOperationException("stint:trace's samples are the server's own, never sent"); },
            buf -> { throw new UnsupportedOperationException("stint:trace takes no act from a client"); });

    private final Function<ResourceLocation, Optional<TracePathSource>> sources;

    /** {@code sources}: the registered path sources (Stint's registry). */
    public TraceStep(final Function<ResourceLocation, Optional<TracePathSource>> sources) {
        this.sources = sources;
    }

    @Override
    public DataResult<Settings> settings(final StepSettings in) {
        try {
            final Json j = new Json("stint:trace", in.json(), in.rules());
            j.only(KEYS);
            final JsonElement p = in.json().get("path");
            if (p == null || !p.isJsonObject()) throw new IllegalArgumentException("stint:trace: \"path\" is required: { \"type\": <a path source>, ... }");
            final JsonObject path = p.getAsJsonObject().deepCopy();
            final ResourceLocation type = path.has("type") && path.get("type").isJsonPrimitive() ? ResourceLocation.tryParse(path.get("type").getAsString()) : null;
            if (type == null) throw new IllegalArgumentException("stint:trace: \"path\" names its source's \"type\"");
            final Optional<TracePathSource> src = sources.apply(type);
            if (src.isEmpty()) throw new IllegalArgumentException("stint:trace: no path source " + type);
            path.remove("type");
            final DataResult<Object> ss = src.get().settings(path);
            if (ss.error().isPresent()) throw new IllegalArgumentException("stint:trace: " + ss.error().get().message());
            Look look = Look.DEFAULT;
            if (in.json().has("look")) {
                if (!in.json().get("look").isJsonObject()) throw new IllegalArgumentException("stint:trace: \"look\" is an object");
                final Json l = new Json("stint:trace look", in.json().getAsJsonObject("look"), in.rules());
                l.only(LOOK_KEYS);
                look = new Look(l.argb("guide_colour", Look.DEFAULT.guide()), l.argb("stroke_colour", Look.DEFAULT.stroke()), (float) l.number("width", Look.DEFAULT.width(), 0.01, 0.5), l.bool("area", true));
            }
            OptionalInt within = OptionalInt.empty();
            if (in.json().has("stroke")) {
                if (!in.json().get("stroke").isJsonObject()) throw new IllegalArgumentException("stint:trace: \"stroke\" is an object: { \"within\": <ticks> }");
                final Json k = new Json("stint:trace stroke", in.json().getAsJsonObject("stroke"), in.rules());
                k.only(STROKE_KEYS);
                if (!k.has("within")) throw new IllegalArgumentException("stint:trace: \"stroke\" names the ticks it is done \"within\"");
                within = OptionalInt.of(k.integer("within", MAX_WITHIN, 1, MAX_WITHIN));
            }
            return DataResult.success(new Settings(type, ss.result().orElseThrow(), j.number("tolerance", 0.06, 0.01, 1), j.number("complete", 0.95, 0.1, 1), look, within));
        } catch (final IllegalArgumentException ex) {
            return DataResult.error(ex::getMessage);
        }
    }

    @Override
    public StepFormat<State> state() {
        return STATE;
    }

    @Override
    public Optional<State> moved(final Settings settings, final State state, final net.minecraft.core.Vec3i by) {
        return Optional.of(state.moved(by));
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Act> acts() {
        return NO_WIRE;
    }

    @Override
    public Class<Act> actType() {
        return Act.class;
    }

    /** The paths the source gives now, checked against the bounds; empty with a reason when they break one. */
    private Optional<List<List<TracePoint>>> paths(final StepContext<Settings, State> ctx, final StringBuilder why) {
        return Line.read(sources, ctx.settings().source(), ctx.settings().sourceSettings(), ctx, why);
    }

    @Override
    public Optional<Component> ready(final StepContext<Settings, State> ctx) {
        // paths are fixed in world coordinates when the step begins, so they would not follow an entity: none in 0.7.0
        if (ctx.record().identity().id() instanceof dev.acemagex.heddle.api.TargetId.OfEntity) {
            return Optional.of(Component.translatable("stint.trace.no_paths", "an entity target is not traced in this version"));
        }
        if (Line.onTallPiece(ctx)) return Optional.of(Component.translatable("stint.trace.no_paths", "a workpiece two blocks tall is not traced in this version"));
        // 0.8.0: a source whose paths come from the world (a vein's web) never holds a stint up: begin passes it unscored
        if (passesWithoutPaths(ctx)) return Optional.empty();
        final StringBuilder why = new StringBuilder();
        return paths(ctx, why).isPresent() ? Optional.empty() : Optional.of(Component.translatable("stint.trace.no_paths", why.toString()));
    }

    @Override
    public void begin(final StepContext<Settings, State> ctx) {
        final StringBuilder why = new StringBuilder();
        final Optional<List<List<TracePoint>>> paths = paths(ctx, why);
        if (paths.isEmpty()) {
            if (!passesWithoutPaths(ctx)) return;
            LOG.warn("Stint: step {} of {} has nothing to trace ({}): passed without a score", ctx.step(), ctx.record().identity().asKey(), why);
            ctx.passUnscored();
            return;
        }
        lay(ctx, paths.get());
    }

    private void lay(final StepContext<Settings, State> ctx, final List<List<TracePoint>> paths) {
        final double tolerance = ctx.settings().tolerance();
        final State laid = State.laid(Line.Flat.of(paths), surface(ctx), before(ctx), tolerance);
        ctx.state(laid);
        ctx.touch();
        if (laid.given() >= ctx.settings().complete() - 1e-9) passSoFar(ctx);
    }

    /** 0.30.0: what its source says is traced already; nothing when it fails. */
    private Traced before(final StepContext<Settings, State> ctx) {
        try {
            return sources.apply(ctx.settings().source()).map(s -> s.traced(ctx, ctx.settings().sourceSettings())).orElse(Traced.NONE);
        } catch (final RuntimeException ex) {
            LOG.error("Stint: the trace path source {} threw telling what is traced: {}", ctx.settings().source(), ex.toString());
            return Traced.NONE;
        }
    }

    /**
     * 0.16.0: a stroke that a restart cut off, no session left to end it, ends as one whose player left. A touch while they draw
     * comes here too, and leaves the stroke and the paths it is drawn on alone. 0.23.0: with none begun, a source that goes by
     * where the player stands draws its paths again for whoever takes the stint up, until some of them is traced. Where it has
     * none to give from there, those that lie stay.
     */
    @Override
    public void resumed(final StepContext<Settings, State> ctx) {
        if (ctx.state().stroke().isPresent() && !drawing(ctx)) over(ctx, StrokeEnd.LEFT);
        final boolean again = sources.apply(ctx.settings().source()).map(s -> s.againUntilTraced(ctx.settings().sourceSettings())).orElse(false);
        if (again && fresh(ctx.state())) paths(ctx, new StringBuilder()).ifPresent(paths -> lay(ctx, paths));
    }

    /** Whether nothing of it is traced, and no stroke that would be its only one is begun. */
    static boolean fresh(final State state) {
        return state.stroke().isEmpty() && BitSet.valueOf(state.covered()).isEmpty();
    }

    /** 0.23.0: the source's own surface; none, and so the block faces, when it gives none or fails. */
    private Optional<TraceSurface> surface(final StepContext<Settings, State> ctx) {
        try {
            return sources.apply(ctx.settings().source()).flatMap(s -> s.surface(ctx, ctx.settings().sourceSettings()));
        } catch (final RuntimeException ex) {
            LOG.error("Stint: the trace path source {} threw giving its surface: {}", ctx.settings().source(), ex.toString());
            return Optional.empty();
        }
    }

    /**
     * 0.23.0: {@code face}, the side every path lies on (the game's 3D data value), when it is one side; {@code wide} and {@code high}, the size in blocks of a surface its source gave;
     * {@code accuracy}, the share of the samples that kept to the paths, once there is one: those past what one pass along them brings do not count, or going over a line again would hide what went astray;
     * {@code given} (0.30.0), the share that was traced before the step began, where some was.
     */
    @Override
    public Map<String, Double> numbers(final Settings settings, final State state) {
        final Set<Byte> sides = Set.copyOf(state.faces());
        final byte side = sides.size() == 1 ? sides.iterator().next() : 6;
        final Map<String, Double> out = new HashMap<>();
        if (side < 6) out.put("face", (double) side);
        state.surface().ifPresent(s -> {
            out.put(WIDE, s.width());
            out.put(HIGH, s.height());
        });
        if (state.samples() > 0) out.put("accuracy", Tracing.accuracy(state.on(), state.samples(), state.counts().isEmpty() ? state.on() : Tracing.once(state.paths(), settings.tolerance())));
        if (state.given() > 0) out.put(GIVEN, state.given());
        return Map.copyOf(out);
    }

    private boolean passesWithoutPaths(final StepContext<Settings, State> ctx) {
        return Line.passesWithoutPaths(sources, ctx.settings().source(), ctx.settings().sourceSettings());
    }

    /** Ended from outside (the first blow of the hammer, or the sequence's clock): it passes with what it traced so far (0.8.0). */
    @Override
    public void endNow(final StepContext<Settings, State> ctx) {
        if (ctx.state().stroke().isPresent()) {
            over(ctx, drawing(ctx) ? StrokeEnd.INTERRUPTED : StrokeEnd.LEFT);
            return;
        }
        passSoFar(ctx);
    }

    private static void passSoFar(final StepContext<Settings, State> ctx) {
        final double score = soFar(ctx);
        if (dev.acemagex.stint.Stint.TEST) TEST_SCORES.put(ctx.record().identity().asKey(), score);
        ctx.pass(score);
    }

    /** 0.16.0: the one stroke is over: the player is told why, if it was cut short, and the step passes with what it covered. */
    private static void over(final StepContext<Settings, State> ctx, final StrokeEnd how) {
        final Stroke stroke = ctx.state().stroke().orElseThrow();
        ctx.state(ctx.state().with(stroke.ended(how)));
        // the one who drew it, if they are still there to read it: whoever takes a stint up after a restart did not
        if (ctx.player().filter(p -> p.getUUID().equals(stroke.by()) && p.isAlive() && !p.hasDisconnected()).isPresent()) how.word().ifPresent(ctx::refuse);
        passSoFar(ctx);
    }

    /** Coverage times accuracy as it stands; 0 with no paths. */
    private static double soFar(final StepContext<Settings, State> ctx) {
        final State st = ctx.state();
        if (st.counts().isEmpty()) return 0;
        final Tracing.Layout layout = Tracing.layout(st.paths(), ctx.settings().tolerance());
        return Tracing.score(Tracing.coverage(layout, BitSet.valueOf(st.covered())), st.on(), st.samples());
    }

    /** Test only: each passed trace's score, by record key (the rows read them once the record is gone). */
    public static final java.util.Map<String, Double> TEST_SCORES = new java.util.concurrent.ConcurrentHashMap<>();

    @Override
    public void act(final StepAct<Settings, State, Act> act) {
        final StepContext<Settings, State> ctx = act.ctx();
        if (ctx.state().counts().isEmpty()) return;
        final Act told = act.act() instanceof final Sample s && placed(ctx, s).isEmpty() ? nowhere(s).orElse(null) : act.act();
        if (told == null) return;
        if (ctx.settings().within().isPresent() && !hear(ctx, told, ctx.settings().within().getAsInt())) return;
        if (told instanceof final Sample sample) sample(ctx, sample);
    }

    /**
     * A sample on no cell of the surface there is, or on one out of reach, tells no more than a ray that hit nothing: a miss, and
     * like any other none at all when the line is seen again in the same report.
     */
    static Optional<Act> nowhere(final Sample told) {
        return told.again() ? Optional.empty() : Optional.of(new Missed(told.stroke()));
    }

    /** Where a sample is. Heddle has measured a surface's sample to the surface's middle only: the cell it names must be in reach itself. */
    private static Optional<Vec3> placed(final StepContext<Settings, State> ctx, final Sample told) {
        return ctx.state().at(told).filter(at -> told.cell().isEmpty() || ctx.player().filter(p -> p.getEyePosition().distanceTo(at) <= p.blockInteractionRange() + SLACK).isPresent());
    }

    /** 0.16.0: what an act does to the one stroke ({@link Stroke#hear}); whether it goes on with a sample that counts. */
    private static boolean hear(final StepContext<Settings, State> ctx, final Act act, final int within) {
        final Optional<Stroke> was = ctx.state().stroke();
        final Optional<Stroke.Heard> heard = ctx.player().flatMap(p -> Stroke.hear(was, p.getUUID(), act, ctx.now(), within));
        if (heard.isEmpty()) return false;
        final Stroke now = heard.get().stroke();
        if (now.end().isPresent()) {
            over(ctx, now.end().get());
            return false;
        }
        if (!was.equals(Optional.of(now))) ctx.state(ctx.state().with(now));
        if (was.isEmpty()) {
            ctx.deadlineIn(within);
            ctx.touch();
        }
        return heard.get().counts();
    }

    private static void sample(final StepContext<Settings, State> ctx, final Sample told) {
        final State st = ctx.state();
        final Settings s = ctx.settings();
        final Tracing.Layout layout = Tracing.layout(st.paths(), s.tolerance());
        final BitSet covered = BitSet.valueOf(st.covered());
        final Optional<Vec3> placed = placed(ctx, told);
        if (placed.isEmpty()) return;
        final Sample sample = new Sample(told.stroke(), placed.get());
        // a sample that has not moved half a tolerance from the last one counted in its stroke is not counted at all, so
        // holding still on the path does not raise the accuracy (the analyst's check, 9)
        if (st.countedStroke() == sample.stroke() && st.countedAt().size() == 3
                && sample.point().distanceTo(new Vec3(st.countedAt().get(0), st.countedAt().get(1), st.countedAt().get(2))) < s.tolerance() / 2) {
            ctx.touch();
            return;
        }
        final Tracing.Last last = st.lastStroke() == sample.stroke() && st.lastPath() >= 0 && st.lastAt().size() == 3
                ? new Tracing.Last(st.lastPath(), st.lastAlong(), new Vec3(st.lastAt().get(0), st.lastAt().get(1), st.lastAt().get(2))) : null;
        final Tracing.Judged j = Tracing.judge(layout, s.tolerance(), last, sample.point(), covered);
        final int samples = st.samples() + 1;
        final int on = st.on() + (j.on() ? 1 : 0);
        final Tracing.Last nl = j.last();
        ctx.state(new State(st.points(), st.counts(), st.faces(), covered.toLongArray(), samples, on,
                nl == null ? -1 : sample.stroke(), nl == null ? -1 : nl.path(), nl == null ? 0 : nl.along(),
                nl == null ? List.of() : List.of(nl.at().x, nl.at().y, nl.at().z),
                sample.stroke(), List.of(sample.point().x, sample.point().y, sample.point().z), st.stroke(), st.surface(), st.given()));
        ctx.touch();
        final double coverage = Tracing.coverage(layout, covered);
        if (coverage >= s.complete() - 1e-9) {
            if (st.stroke().isPresent()) {
                over(ctx, StrokeEnd.COVERED);
                return;
            }
            final double score = Tracing.score(coverage, on, samples);
            if (dev.acemagex.stint.Stint.TEST) TEST_SCORES.put(ctx.record().identity().asKey(), score);
            ctx.pass(score);
        }
    }

    /** The deadline of a time-gated trace: it fails with what it scored so far. The one stroke's own passes with it (0.16.0). */
    @Override
    public void deadline(final StepContext<Settings, State> ctx) {
        if (ctx.state().stroke().isPresent()) {
            over(ctx, drawing(ctx) ? StrokeEnd.OUT_OF_TIME : StrokeEnd.LEFT);
            return;
        }
        ctx.fail(soFar(ctx));
    }

    /** Whether the player of this call is drawing the one stroke. */
    private static boolean drawing(final StepContext<Settings, State> ctx) {
        return ctx.player().isPresent() && ctx.state().stroke().filter(s -> s.drawnBy(ctx.player().get().getUUID())).isPresent();
    }

    /** 0.16.0: the player is gone, and the one stroke they had begun with them; one not begun waits, as any trace does. */
    @Override
    public void left(final StepContext<Settings, State> ctx) {
        if (ctx.state().stroke().isPresent()) over(ctx, StrokeEnd.LEFT);
    }

    /**
     * What clients draw: the paths quantised (each a byte array of big-endian shorts, x, y, z, in 1/512 of a block from
     * the record's origin), their faces, the covered stations, the tolerance, the counts,
     * the looks and whether it is one stroke.
     */
    @Override
    public Optional<CompoundTag> shown(final StepContext<Settings, State> ctx) {
        final State st = ctx.state();
        final Vec3 o = PointsSource.origin(ctx);
        final CompoundTag t = new CompoundTag();
        t.putDouble("tolerance", ctx.settings().tolerance());
        t.putDouble("complete", ctx.settings().complete());
        t.putInt("samples", st.samples());
        t.putInt("on", st.on());
        if (ctx.settings().within().isPresent()) t.putBoolean("one", true);
        if (o != null && !st.counts().isEmpty()) {
            Line.show(t, o, st.paths(), st.faces());
            t.put("covered", new LongArrayTag(st.covered()));
            st.surface().flatMap(s -> TraceSurface.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, s).result()).ifPresent(s -> t.put("surface", s));
        }
        final CompoundTag look = new CompoundTag();
        look.putInt("guide", ctx.settings().look().guide());
        look.putInt("stroke", ctx.settings().look().stroke());
        look.putFloat("width", ctx.settings().look().width());
        look.putBoolean("area", ctx.settings().look().area());
        t.put("look", look);
        return Optional.of(t);
    }

    /** Reads a shown path's quantised bytes back (the client's half). */
    public static List<Vec3> unpack(final byte[] b, final Vec3 origin) {
        final short[] q = new short[b.length / 2];
        for (int i = 0; i < q.length; i++) q[i] = (short) (((b[2 * i] & 0xFF) << 8) | (b[2 * i + 1] & 0xFF));
        return Tracing.unquantise(q, origin);
    }
}
