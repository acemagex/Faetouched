package dev.acemagex.stint.step;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Beat;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.TimedInput;
import dev.acemagex.heddle.api.TimedInputSpec;
import dev.acemagex.stint.api.OnFail;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

/**
 * {@code stint:beat} (docs/api-sketch-0.2.md, section 4.2): Heddle's timed input on the stint's session, struck on the
 * vein's members (tier 1) or along a web joining a {@code set_props} step's props, a notch for each beat (tier 2). The
 * tally is Stint's ({@link BeatTally}): a beat counts as hit when Heddle took a hit for it at the right block. It passes
 * with the share of beats hit when the run ends, and also when the session ends first (the beats left count missed),
 * so walking away keeps what was hit and the vein its full count. Its acts come from Stint's timed input handler on the
 * server ({@link BeatInputs}), never from a client.
 *
 * <p>State (format 1): a tag, {@code { n, hits: <byte per beat>, started, aim, period, window, crack, sound?, web_*?, notches? }}.
 */
public final class BeatStep implements StepType<BeatStep.Settings, CompoundTag, BeatStep.BeatAct> {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "beat");
    /** The timed input kind, client and server halves under one ID. */
    public static final ResourceLocation KIND = ID;
    /** At most this many beats. */
    public static final int MAX_BEATS = 120;
    /** How far a gap of the web may run over the vein's faces, in blocks. */
    public static final double WEB_GAP = 32;
    public static final ResourceLocation DEFAULT_CRACK = ResourceLocation.withDefaultNamespace("textures/block/destroy_stage_6.png");

    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<String> KEYS = Set.of("period", "window", "count", "along", "notches_per_gap", "aim", "crack", "sound");

    public record Settings(int period, double window, Optional<Quantity> count, Optional<String> along, int notchesPerGap, Optional<String> aim,
                           ResourceLocation crack, Optional<ResourceLocation> sound) { }

    /** What Stint's timed input handler hands the step. */
    public sealed interface BeatAct {
        /** Heddle took a hit for beat {@code beat} at {@code pos}. */
        record Hit(long beat, BlockPos pos) implements BeatAct { }

        /** Heddle's results: the beats it resolved without a hit Stint saw (missed, mistimed, not played; a hit Stint saw is already counted). */
        record Results(List<Long> missed, List<Long> hit) implements BeatAct { }

        /** The run ended by itself (counted out) or was stopped. */
        record Ended() implements BeatAct { }
    }

    private static final StepFormat<CompoundTag> STATE = StepFormat.of(CompoundTag.CODEC, CompoundTag::new);

    @Override
    public DataResult<Settings> settings(final StepSettings in) {
        try {
            final Json j = new Json("stint:beat", in.json(), in.rules());
            j.only(KEYS);
            final int period = j.integer("period", 10, 2, 100);
            final double window = j.number("window", 2, 0, 50);
            if (!(window < period / 2.0)) throw new IllegalArgumentException("stint:beat: \"window\" is below half the period (" + period / 2.0 + "), not " + window);
            final Optional<String> along = j.has("along") ? Optional.of(j.stepId("along")) : Optional.empty();
            final Optional<Quantity> count = j.quantity("count");
            if (along.isEmpty() && count.isEmpty()) throw new IllegalArgumentException("stint:beat names its \"count\" (a quantity), or \"along\" (a set_props step)");
            final Optional<String> aim = j.has("aim") ? Optional.of(j.oneOf("aim", "vein", Set.of("vein", "notch"))) : Optional.empty();
            if (along.isEmpty() && aim.isPresent() && aim.get().equals("notch")) throw new IllegalArgumentException("stint:beat: \"aim\": \"notch\" needs \"along\"");
            return DataResult.success(new Settings(period, window, count, along, j.integer("notches_per_gap", 3, 1, 8), aim,
                    j.id("crack").orElse(DEFAULT_CRACK), j.id("sound")));
        } catch (final IllegalArgumentException ex) {
            return DataResult.error(ex::getMessage);
        }
    }

    @Override
    public StepFormat<CompoundTag> state() {
        return STATE;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, BeatAct> acts() {
        // never decoded: a client's act on this step is refused before it is read (clientActs is false)
        return StreamCodec.of((b, a) -> {
            throw new UnsupportedOperationException("stint:beat takes no act from a client");
        }, b -> {
            throw new UnsupportedOperationException("stint:beat takes no act from a client");
        });
    }

    @Override
    public Class<BeatAct> actType() {
        return BeatAct.class;
    }

    @Override
    public Set<OnFail> offers() {
        return EnumSet.of(OnFail.COUNT_AS_MISSED, OnFail.END_WITH_SCORE);
    }

    @Override
    public void begin(final StepContext<Settings, CompoundTag> ctx) {
        final Settings s = ctx.settings();
        final CompoundTag t = new CompoundTag();
        t.putInt("period", s.period());
        t.putDouble("window", s.window());
        t.putString("crack", s.crack().toString());
        s.sound().ifPresent(snd -> t.putString("sound", snd.toString()));
        int n;
        String aim = s.aim().orElse(s.along().isPresent() ? "notch" : "vein");
        Optional<Web> web = Optional.empty();
        if (s.along().isPresent()) {
            final List<Anchor.Face> at = new ArrayList<>();
            for (final PropLine l : ctx.props(s.along().get())) if (l.at() instanceof Anchor.Face f) at.add(f);
            web = Web.of(VeinFaces.surface(new HashSet<>(VeinFaces.members(ctx)), VeinFaces.full(ctx.level())), at, s.notchesPerGap(), WEB_GAP);
            if (web.isPresent()) {
                // the web is kept in its sent form, and worked from as read back, so server and clients hold the same points
                final CompoundTag w = new CompoundTag();
                web.get().write(w);
                web = Web.read(w);
            }
            if (web.isEmpty()) {
                LOG.warn("Stint: step {} of {} found no web over the vein's faces joining its {} prop(s): struck on the vein instead", ctx.step(),
                        ctx.record().identity().asKey(), at.size());
                aim = "vein";
                n = Math.max(1, Math.min(MAX_BEATS, Math.max(2, at.size()) * s.notchesPerGap()));
            } else {
                n = web.get().notches().size();
                web.get().write(t);
            }
        } else {
            final double v = s.count().orElseThrow().value(ctx.rules().build());
            n = Double.isFinite(v) ? Math.max(1, Math.min(MAX_BEATS, (int) Math.round(v))) : 1;
        }
        t.putInt("n", n);
        t.putString("aim", aim);
        t.putByteArray("hits", new byte[n]);
        t.putBoolean("started", false);
        ctx.state(t);
        if (start(ctx, n)) {
            final CompoundTag s2 = ctx.state().copy();
            s2.putBoolean("started", true);
            ctx.state(s2);
        }
    }

    /** Starts the run of {@code n} beats on the acting player's session; false when it could not start. */
    private static boolean start(final StepContext<Settings, CompoundTag> ctx, final int n) {
        final Optional<ServerPlayer> p = ctx.player();
        if (p.isEmpty() || ctx.session().isEmpty()) return false;
        // a beat just before this one passed and queued its run's stop, and Heddle holds one run per owner (every step
        // shares the session): stop that leftover run now, so this step's own can start (its reports find the earlier
        // step resolved, and are refused). Only a run whose step is no longer pending: a run of a step still open is
        // never taken (and the loader keeps two beats from being open together: a beat is never optional)
        for (final TimedInput old : HeddleApi.timedInputs().all(p.get())) {
            if (old.kind().equals(KIND) && old.running() && old.owner() == ctx.session().get() && resolved(ctx, old.spec().data().getString("step"))) old.stop();
        }
        final CompoundTag data = new CompoundTag();
        data.putString("key", ctx.record().identity().asKey());
        data.putString("step", ctx.step());
        final Optional<TimedInput> in = HeddleApi.timedInputs().start(p.get(), KIND, ctx.session().get(),
                TimedInputSpec.of(new Beat(ctx.settings().period(), ctx.settings().window())).beats(n).suppressMining().data(data));
        if (in.isEmpty()) LOG.warn("Stint: step {} of {} could not start its beat for {}", ctx.step(), ctx.record().identity().asKey(), p.get().getScoreboardName());
        ctx.touch();
        return in.isPresent();
    }

    /** Whether a step of this record is no longer pending (resolved), or gone from it. */
    static boolean resolved(final StepContext<?, ?> ctx, final String step) {
        for (final dev.acemagex.stint.api.StepView s : ctx.record().steps()) {
            if (s.id().equals(step)) return s.state() != dev.acemagex.stint.api.StepState.PENDING;
        }
        return true;
    }

    /** Whether the acting player runs this step's beat now. */
    static boolean running(final StepContext<?, ?> ctx) {
        final Optional<ServerPlayer> p = ctx.player();
        if (p.isEmpty()) return false;
        final String key = ctx.record().identity().asKey();
        for (final TimedInput in : HeddleApi.timedInputs().all(p.get())) {
            if (in.kind().equals(KIND) && in.running() && key.equals(in.owner().key()) && ctx.step().equals(in.spec().data().getString("step"))) return true;
        }
        return false;
    }

    @Override
    public void act(final StepAct<Settings, CompoundTag, BeatAct> a) {
        final StepContext<Settings, CompoundTag> ctx = a.ctx();
        final CompoundTag t = ctx.state().copy();
        final byte[] hits = t.getByteArray("hits");
        switch (a.act()) {
            case BeatAct.Hit h -> {
                BeatTally.hit(hits, h.beat(), rightBlock(t, VeinFaces.members(ctx), h.beat(), h.pos()));
            }
            case BeatAct.Results r -> {
                for (final long b : r.missed()) BeatTally.record(hits, b, BeatTally.MISSED);
                // a hit Heddle took that Stint did not hear (none is expected): counted on the vein, missed on a notch
                for (final long b : r.hit()) BeatTally.record(hits, b, "notch".equals(t.getString("aim")) ? BeatTally.MISSED : BeatTally.HIT);
            }
            case BeatAct.Ended e -> {
                t.putByteArray("hits", hits);
                ctx.state(t);
                ctx.pass(BeatTally.share(hits));
                return;
            }
        }
        t.putByteArray("hits", hits);
        ctx.state(t);
        ctx.touch();
        if (BeatTally.resolved(hits) >= hits.length) {
            // every beat tallied: the step passes now, and its run is stopped on the server's next task, once this act is
            // settled: stopping it here would hand Heddle's drain (the recent hits) back to Stint inside this very act
            ctx.pass(BeatTally.share(hits));
            stopLater(ctx);
        }
    }

    /** Stops the acting player's run of this step on the server's next task (its later reports then find the step resolved). */
    static void stopLater(final StepContext<?, ?> ctx) {
        final Optional<ServerPlayer> p = ctx.player();
        if (p.isEmpty()) return;
        final ServerPlayer player = p.get();
        final String key = ctx.record().identity().asKey();
        final String step = ctx.step();
        // tell, never execute: on the server thread execute runs the task at once, which is the re-entry this avoids
        final net.minecraft.server.MinecraftServer server = ctx.level().getServer();
        server.tell(new net.minecraft.server.TickTask(server.getTickCount(), () -> {
            for (final TimedInput in : HeddleApi.timedInputs().all(player)) {
                if (in.kind().equals(KIND) && in.running() && key.equals(in.owner().key()) && step.equals(in.spec().data().getString("step"))) in.stop();
            }
        }));
    }

    /** Whether a hit at {@code pos} struck the right block for its beat: any member, or the block under its notch. */
    static boolean rightBlock(final CompoundTag state, final List<BlockPos> members, final long beat, final BlockPos pos) {
        if ("notch".equals(state.getString("aim"))) {
            final Optional<Web> w = Web.read(state);
            return w.isPresent() && beat >= 0 && beat < w.get().notches().size() && w.get().notchBlock((int) beat).equals(pos);
        }
        return members.contains(pos);
    }

    /** The session ended: the run ended with it (Heddle), and every beat not hit counts missed; the step passes with the share hit. */
    @Override
    public void left(final StepContext<Settings, CompoundTag> ctx) {
        ctx.pass(BeatTally.share(ctx.state().getByteArray("hits")));
    }

    /** Taken up again with no run going: a run that never started starts now; one a restart cut off (no session left to end it) passes with the share hit, as a leaving. */
    @Override
    public void resumed(final StepContext<Settings, CompoundTag> ctx) {
        if (running(ctx)) return;
        final CompoundTag t = ctx.state();
        if (!t.getBoolean("started") && BeatTally.resolved(t.getByteArray("hits")) == 0) {
            // its run never started (it opened with no session: the step before it passed as its player left): start it now
            if (start(ctx, t.getInt("n"))) {
                final CompoundTag s2 = t.copy();
                s2.putBoolean("started", true);
                ctx.state(s2);
            }
            return;
        }
        ctx.pass(BeatTally.share(t.getByteArray("hits")));
    }

    @Override
    public Optional<CompoundTag> shown(final StepContext<Settings, CompoundTag> ctx) {
        return Optional.of(ctx.state().copy());
    }
}
