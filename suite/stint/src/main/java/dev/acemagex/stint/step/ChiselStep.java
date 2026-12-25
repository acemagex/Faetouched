package dev.acemagex.stint.step;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.EffectCall;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import dev.acemagex.stint.api.TracePathSource;
import dev.acemagex.stint.api.TracePoint;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * {@code stint:chisel} (0.11.0, docs/api-sketch-0.11.md, section 1; the author's seventh sitting): a line cut by clicks.
 * A path source named in data gives the line when the step begins, as {@code stint:trace}'s does; each click of the use
 * button on it cuts the stretch round it ({@link Chiselling}); the step passes once {@code complete} of it is cut and
 * scores the share cut. Clicks come from {@link ChiselPicks} on the server, never from a client's act. Ended from
 * outside it passes with what is cut; a {@code length}'s deadline fails it with the same.
 */
public final class ChiselStep implements StepType<ChiselStep.Settings, ChiselStep.State, ChiselStep.Cut> {

    private static final Logger LOG = LogUtils.getLogger();
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "chisel");
    private static final Set<String> KEYS = Set.of("path", "reach", "tolerance", "complete", "tool", "sound", "effect", "look", "spread");
    private static final Set<String> LOOK_KEYS = Set.of("guide_colour", "cut_colour", "cut_grain", "width");
    private static final Set<String> SPREAD_KEYS = Set.of("chunk", "ticks", "sound", "particles");
    /** Played from the click that finishes the line to the end of its spread: the step passes then (0.13.0). */
    static final ResourceLocation CHOREOGRAPHY = ResourceLocation.fromNamespaceAndPath("stint", "chisel_spread");

    /**
     * The looks: the line not yet cut, the cut stretches (twice as wide), the line's width. The cut is what
     * its surface is multiplied by, its alpha how strongly ({@link dev.acemagex.heddle.api.Blend#DARKEN}): by default the rock's own pixels at
     * 60% of their light (0.12.1). {@code grain}: how far apart the brightest and the darkest of the cut rock are, that in the
     * middle (0.13.0, {@link dev.acemagex.heddle.api.Drawing.Mark}).
     */
    public record Look(int guide, int cut, float width, float grain) {
        public static final Look DEFAULT = new Look(0x90E6D7B0, 0x66000000, 0.06F, 0);
    }

    /** {@code mines}: the block the held tool must be the right one for; empty: any hand. {@code spread}: empty, a cut is dark at once. */
    public record Settings(ResourceLocation source, Object sourceSettings, double reach, double tolerance, double complete, Optional<ResourceLocation> mines,
                           Optional<ResourceLocation> sound, Optional<ResourceLocation> effect, Look look, Optional<Spread.Pace> spread) { }

    /** The line as it was when the step began, how far apart its stations lie, the cut ones, the clicks that cut, and the last of these still spreading. */
    public record State(List<Double> points, List<Integer> counts, List<Byte> faces, double spacing, long[] cut, int clicks, List<Spread> spreads) implements HasPaths {
        public static final State NONE = new State(List.of(), List.of(), List.of(), 0, new long[0], 0, List.of());
        static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.DOUBLE.listOf().optionalFieldOf("points", List.of()).forGetter(State::points),
                Codec.INT.listOf().optionalFieldOf("counts", List.of()).forGetter(State::counts),
                Codec.BYTE.listOf().optionalFieldOf("faces", List.of()).forGetter(State::faces),
                Codec.DOUBLE.optionalFieldOf("spacing", 0.0).forGetter(State::spacing),
                Codec.LONG_STREAM.xmap(s -> s.toArray(), java.util.Arrays::stream).optionalFieldOf("cut", new long[0]).forGetter(State::cut),
                Codec.INT.optionalFieldOf("clicks", 0).forGetter(State::clicks),
                Spread.CODEC.listOf().optionalFieldOf("spreads", List.of()).forGetter(State::spreads)).apply(i, State::new));

        @Override
        public List<List<Vec3>> paths() {
            return Line.paths(points, counts);
        }

        public Tracing.Layout layout() {
            return Tracing.layout(paths(), spacing);
        }

        /** 0.14.0: the same line, cut as far, its workpiece put down elsewhere. */
        State moved(final net.minecraft.core.Vec3i by) {
            return new State(Line.moved(points, by), counts, faces, spacing, cut, clicks,
                    spreads.stream().map(s -> new Spread(s.number(), s.start(), s.at().add(by.getX(), by.getY(), by.getZ()), s.runs())).toList());
        }

        /** The share of the line cut; 0 with no line. */
        public double share() {
            return counts.isEmpty() ? 0 : Tracing.coverage(layout(), BitSet.valueOf(cut));
        }

        /** The spreads not over yet at a game time, which this pace gives. */
        List<Spread> running(final Optional<Spread.Pace> pace, final long now) {
            if (spreads.isEmpty() || pace.isEmpty()) return List.of();
            final Tracing.Layout layout = layout();
            return spreads.stream().filter(s -> s.end(layout, pace.get()) > now).toList();
        }
    }

    /** One click's point, and the face it landed on: server-only, from {@link ChiselPicks}. */
    public record Cut(Vec3 point, Direction face) { }

    private static final StepFormat<State> STATE = StepFormat.of(State.CODEC, () -> State.NONE);
    private static final StreamCodec<RegistryFriendlyByteBuf, Cut> NO_WIRE = StreamCodec.of(
            (buf, c) -> { throw new UnsupportedOperationException("stint:chisel's clicks are the server's own, never sent"); },
            buf -> { throw new UnsupportedOperationException("stint:chisel takes no act from a client"); });

    private final Function<ResourceLocation, Optional<TracePathSource>> sources;

    /** {@code sources}: the registered path sources (Stint's registry), shared with {@code stint:trace}. */
    public ChiselStep(final Function<ResourceLocation, Optional<TracePathSource>> sources) {
        this.sources = sources;
    }

    @Override
    public DataResult<Settings> settings(final StepSettings in) {
        try {
            final Json j = new Json("stint:chisel", in.json(), in.rules());
            j.only(KEYS);
            final JsonElement p = in.json().get("path");
            if (p == null || !p.isJsonObject()) throw new IllegalArgumentException("stint:chisel: \"path\" is required: { \"type\": <a path source>, ... }");
            final JsonObject path = p.getAsJsonObject().deepCopy();
            final ResourceLocation type = path.has("type") && path.get("type").isJsonPrimitive() ? ResourceLocation.tryParse(path.get("type").getAsString()) : null;
            if (type == null) throw new IllegalArgumentException("stint:chisel: \"path\" names its source's \"type\"");
            final Optional<TracePathSource> src = sources.apply(type);
            if (src.isEmpty()) throw new IllegalArgumentException("stint:chisel: no path source " + type);
            path.remove("type");
            final DataResult<Object> ss = src.get().settings(path);
            if (ss.error().isPresent()) throw new IllegalArgumentException("stint:chisel: " + ss.error().get().message());
            Look look = Look.DEFAULT;
            if (in.json().has("look")) {
                if (!in.json().get("look").isJsonObject()) throw new IllegalArgumentException("stint:chisel: \"look\" is an object");
                final Json l = new Json("stint:chisel look", in.json().getAsJsonObject("look"), in.rules());
                l.only(LOOK_KEYS);
                look = new Look(l.argb("guide_colour", Look.DEFAULT.guide()), l.argb("cut_colour", Look.DEFAULT.cut()), (float) l.number("width", Look.DEFAULT.width(), 0.01, 0.5),
                        (float) l.number("cut_grain", 0, 0, 1));
            }
            final double reach = j.number("reach", 1, 0.1, 8);
            return DataResult.success(new Settings(type, ss.result().orElseThrow(), reach, j.number("tolerance", 0.25, 0.01, 1), j.number("complete", 1, 0.1, 1),
                    HammerStep.tool("stint:chisel", in), j.id("sound"), j.id("effect"), look, pace(in, reach)));
        } catch (final IllegalArgumentException ex) {
            return DataResult.error(ex::getMessage);
        }
    }

    private static Optional<Spread.Pace> pace(final StepSettings in, final double reach) {
        if (!in.json().has("spread")) return Optional.empty();
        if (!in.json().get("spread").isJsonObject()) throw new IllegalArgumentException("stint:chisel: \"spread\" is an object");
        final Json p = new Json("stint:chisel spread", in.json().getAsJsonObject("spread"), in.rules());
        p.only(SPREAD_KEYS);
        final Spread.Pace pace = new Spread.Pace(p.number("chunk", 0.125, 0.03125, 8), p.integer("ticks", 2, 1, 20), p.id("sound"), p.integer("particles", 0, 0, 8));
        if (pace.longest(reach) > Spread.MAX_TICKS) {
            throw new IllegalArgumentException("stint:chisel spread: a click of this reach would spread for " + pace.longest(reach) + " ticks, past " + Spread.MAX_TICKS);
        }
        return Optional.of(pace);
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
    public StreamCodec<RegistryFriendlyByteBuf, Cut> acts() {
        return NO_WIRE;
    }

    @Override
    public Class<Cut> actType() {
        return Cut.class;
    }

    private Optional<List<List<TracePoint>>> paths(final StepContext<Settings, State> ctx, final StringBuilder why) {
        return Line.read(sources, ctx.settings().source(), ctx.settings().sourceSettings(), ctx, why);
    }

    private boolean passesWithoutPaths(final StepContext<Settings, State> ctx) {
        return Line.passesWithoutPaths(sources, ctx.settings().source(), ctx.settings().sourceSettings());
    }

    @Override
    public Optional<Component> ready(final StepContext<Settings, State> ctx) {
        // the line is fixed in world coordinates when the step begins, so it would not follow an entity
        if (ctx.record().identity().id() instanceof TargetId.OfEntity) {
            return Optional.of(Component.translatable("stint.chisel.no_paths", "an entity target is not chiselled in this version"));
        }
        if (Line.onTallPiece(ctx)) return Optional.of(Component.translatable("stint.chisel.no_paths", "a workpiece two blocks tall is not chiselled in this version"));
        if (passesWithoutPaths(ctx)) return Optional.empty();
        final StringBuilder why = new StringBuilder();
        return paths(ctx, why).isPresent() ? Optional.empty() : Optional.of(Component.translatable("stint.chisel.no_paths", why.toString()));
    }

    @Override
    public void begin(final StepContext<Settings, State> ctx) {
        final StringBuilder why = new StringBuilder();
        final Optional<List<List<TracePoint>>> paths = paths(ctx, why);
        if (paths.isEmpty()) {
            if (!passesWithoutPaths(ctx)) return;
            LOG.warn("Stint: step {} of {} has nothing to chisel ({}): passed without a score", ctx.step(), ctx.record().identity().asKey(), why);
            ctx.passUnscored();
            return;
        }
        final Line.Flat f = Line.Flat.of(Line.asShown(paths.get(), PointsSource.origin(ctx)));
        ctx.state(new State(f.points(), f.counts(), f.faces(), Chiselling.spacing(ctx.settings().reach()), new long[0], 0, List.of()));
        ctx.touch();
    }

    @Override
    public void act(final StepAct<Settings, State, Cut> act) {
        final StepContext<Settings, State> ctx = act.ctx();
        final State st = ctx.state();
        if (st.counts().isEmpty()) return;
        final Settings s = ctx.settings();
        final ItemStack held = ctx.player().map(p -> p.getMainHandItem()).orElse(ItemStack.EMPTY);
        if (!HammerStep.mayStrike(s.mines(), held)) {
            ctx.refuse(Component.translatable("stint.chisel.tool", BuiltInRegistries.BLOCK.get(s.mines().orElseThrow()).getName()));
            return;
        }
        ctx.touch();
        final Tracing.Layout layout = st.layout();
        final BitSet cut = BitSet.valueOf(st.cut());
        final Vec3 at = Chiselling.cut(layout, cut, act.act().point(), s.reach(), s.tolerance());
        if (at == null) return;
        final BitSet fresh = (BitSet) cut.clone();
        fresh.andNot(BitSet.valueOf(st.cut()));
        final List<Spread> spreads = new ArrayList<>(st.running(s.spread(), ctx.now()));
        if (s.spread().isPresent()) spreads.add(Spread.of(st.clicks() + 1, ctx.now(), at, fresh));
        ctx.state(new State(st.points(), st.counts(), st.faces(), st.spacing(), cut.toLongArray(), st.clicks() + 1,
                List.copyOf(spreads.subList(Math.max(0, spreads.size() - Spread.MOST), spreads.size()))));
        s.sound().flatMap(BuiltInRegistries.SOUND_EVENT::getOptional).ifPresent(snd -> ctx.level().playSound(null, at.x, at.y, at.z, snd, SoundSource.BLOCKS, 1F, 1F));
        if (s.effect().isPresent()) {
            final Direction d = act.act().face();
            final Anchor where = new Anchor.Point(ctx.level().dimension(), at, Optional.of(new Vec3(d.getStepX(), d.getStepY(), d.getStepZ())));
            HeddleApi.effects().play(ctx.level(), new EffectCall(s.effect().get(), ctx.record().identity(), where, 0, 1F));
        }
        done(ctx);
    }

    /** The data may ask for less since the last click: what is cut may be enough now. */
    @Override
    public void resumed(final StepContext<Settings, State> ctx) {
        if (!ctx.state().counts().isEmpty()) done(ctx);
    }

    /** The last spread is over, or another click's has begun since. */
    @Override
    public void choreographyEnded(final StepContext<Settings, State> ctx, final ResourceLocation choreography) {
        if (CHOREOGRAPHY.equals(choreography)) done(ctx);
    }

    private static boolean enough(final StepContext<Settings, State> ctx) {
        return ctx.state().share() >= ctx.settings().complete() - 1e-9;
    }

    /**
     * Enough is cut: the step passes, once what is spreading has spread, so the next step does not begin under it. The wait
     * is a choreography, which the record keeps, so nobody need stay for it and a save does not lose it.
     */
    private static void done(final StepContext<Settings, State> ctx) {
        if (!enough(ctx)) return;
        final State st = ctx.state();
        final long left = left(st, ctx.settings().spread(), ctx.now());
        if (left <= 0) ctx.pass(st.share());
        else ctx.choreograph(CHOREOGRAPHY, (int) left, new CompoundTag());
    }

    /** How long the line goes on spreading; 0 for not at all. */
    static long left(final State st, final Optional<Spread.Pace> pace, final long now) {
        final List<Spread> running = st.running(pace, now);
        if (running.isEmpty()) return 0;
        final Tracing.Layout layout = st.layout();
        return running.stream().mapToLong(s -> s.end(layout, pace.orElseThrow()) - now).max().orElse(0);
    }

    /** Ended from outside (the first blow of the hammer, or the sequence's clock): it passes with the share cut. */
    @Override
    public void endNow(final StepContext<Settings, State> ctx) {
        ctx.pass(ctx.state().share());
    }

    /** The line cut and its last spread still running: a blow of the hammer goes through at once. */
    @Override
    public boolean finished(final StepContext<Settings, State> ctx) {
        return !ctx.state().counts().isEmpty() && enough(ctx);
    }

    /** Finished in time, though its last spread was still running: passed. */
    @Override
    public void deadline(final StepContext<Settings, State> ctx) {
        if (enough(ctx)) ctx.pass(ctx.state().share());
        else ctx.fail(ctx.state().share());
    }

    /**
     * What clients draw, and keep drawing once the step has passed: the line ({@link Line#show}), its stations, the cut ones, the
     * looks, and the spreads still running with their pace, as far as there is room.
     */
    @Override
    public Optional<CompoundTag> shown(final StepContext<Settings, State> ctx) {
        final State st = ctx.state();
        final Vec3 o = PointsSource.origin(ctx);
        final CompoundTag t = new CompoundTag();
        if (o != null && !st.counts().isEmpty()) {
            Line.show(t, o, st.paths(), st.faces());
            t.putDouble("spacing", st.spacing());
            t.put("cut", new LongArrayTag(st.cut()));
        }
        final Look look = ctx.settings().look();
        t.putInt("guide", look.guide());
        t.putInt("cut_colour", look.cut());
        t.putFloat("width", look.width());
        if (look.grain() > 0) t.putFloat("grain", look.grain());
        if (o != null && !st.counts().isEmpty()) showSpreads(t, st.running(ctx.settings().spread(), ctx.now()), ctx.settings().spread());
        return Optional.of(t);
    }

    /** Bytes of shown data left for what the engine adds (what ends the step, a finish's light). */
    private static final int ROOM = 256;

    /** Adds the running spreads, the latest first while the whole stays under what a step may show: a line too long for them is still drawn, dark at once. */
    static void showSpreads(final CompoundTag t, final List<Spread> running, final Optional<Spread.Pace> pace) {
        if (running.isEmpty() || pace.isEmpty()) return;
        final ListTag list = new ListTag();
        t.put("pace", Spread.shown(pace.get()));
        t.put("spreads", list);
        for (int i = running.size() - 1; i >= 0; i--) {
            list.add(0, running.get(i).shown());
            if (bytes(t) > dev.acemagex.stint.net.Summary.MAX_SHOWN - ROOM) {
                list.remove(0);
                break;
            }
        }
        if (!list.isEmpty()) return;
        t.remove("pace");
        t.remove("spreads");
    }

    private static int bytes(final CompoundTag t) {
        final java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try {
            net.minecraft.nbt.NbtIo.write(t, new java.io.DataOutputStream(out));
        } catch (final java.io.IOException ex) {
            throw new java.io.UncheckedIOException(ex);
        }
        return out.size();
    }
}
