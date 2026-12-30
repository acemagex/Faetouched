package dev.acemagex.heddle.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Beat;
import dev.acemagex.heddle.api.BeatResult;
import dev.acemagex.heddle.api.client.ClientBeat;
import dev.acemagex.heddle.api.client.ClientJudged;
import dev.acemagex.heddle.api.client.ClientTimedInput;
import dev.acemagex.heddle.api.client.ClientTimedState;
import dev.acemagex.heddle.api.client.ClientTimedTarget;
import dev.acemagex.heddle.api.client.TimedInputClientHandler;
import dev.acemagex.heddle.timed.BeatClock;
import dev.acemagex.heddle.timed.TimedPayloads;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

/**
 * Timed input's client half (suite/heddle/docs/timed-input.md): the runs the server sent, each with its own clock; the
 * press time from the attack key's input event; judging the first attack after a fresh press, at a block the handler
 * says it applies to while engaged; hits sent at once and mistimed presses in batches; ordinary mining suppressed
 * where it applies. Client thread. Internal.
 */
public final class TimedClient {

    private static final Logger LOG = LogUtils.getLogger();
    private static final int FLUSH_TICKS = 5;

    private final Map<ResourceLocation, TimedInputClientHandler> handlers = new LinkedHashMap<>();
    private final Map<Integer, Run> runs = new LinkedHashMap<>();
    private final Set<String> failed = new HashSet<>();
    private boolean fresh;
    private long freshNanos;
    private int ticks;
    private final TimingReadout readout = new TimingReadout();

    void register(final ResourceLocation id, final TimedInputClientHandler handler) {
        if (handlers.putIfAbsent(id, handler) != null) throw new IllegalStateException("Heddle: a second client timed input handler " + id);
    }

    /** The running (unpaused) timed input, if any. */
    public Optional<ClientTimedInput> running() {
        for (final Run r : runs.values()) if (!r.paused) return Optional.of(r);
        return Optional.empty();
    }

    // ---------- the server's messages ----------

    void receive(final CustomPacketPayload payload) {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (payload instanceof TimedPayloads.Start s) {
            // a new run replaces every run of the same input (one owner holds one timed input): a paused one it resumes,
            // or a running one the server restarted, whose stop it never sends
            Run before = null;
            final List<Run> replaced = new ArrayList<>();
            for (final Run r : List.copyOf(runs.values())) {
                if (!r.kind.equals(s.kind()) || !r.ownerKey.equals(s.ownerKey())) continue;
                runs.remove(r.wire);
                readout.forget(r.wire);
                if (r.paused && s.resumed()) before = r;
                else replaced.add(r);
            }
            // a running run the server started again (no stop of its own comes): its handler hears stopped first, as promised
            if (player != null) for (final Run r : replaced) if (!r.paused) call(r, "stopped", h -> h.stopped(new ClientTimedState(player, r)));
            final Beat beat;
            try {
                beat = new Beat(s.period(), s.window());
            } catch (final IllegalArgumentException bad) {
                LOG.warn("Heddle: a timed input's beat could not be read ({}); it is ignored", bad.getMessage());
                return;
            }
            final Run run = new Run(s, beat, System.nanoTime());
            runs.put(s.wire(), run);
            if (player == null || run.handler == null) return;
            final ClientTimedState state = new ClientTimedState(player, run);
            if (before != null) call(run, "resumed", h -> h.resumed(state));
            else call(run, "started", h -> h.started(state));
        } else if (payload instanceof TimedPayloads.Stop s) {
            final Run run = runs.get(s.wire());
            if (run == null) return;
            run.pending.clear();
            if (s.paused()) {
                run.paused = true;
                if (player != null) call(run, "paused", h -> h.paused(new ClientTimedState(player, run)));
            } else {
                runs.remove(s.wire());
                readout.forget(s.wire());
                if (player != null) call(run, "stopped", h -> h.stopped(new ClientTimedState(player, run)));
            }
        }
    }

    /** A respawn, a change of dimension or leaving the world: every run ends here; the server sends the kept ones again. */
    void clear() {
        final LocalPlayer player = Minecraft.getInstance().player;
        final List<Run> old = new ArrayList<>(runs.values());
        runs.clear();
        for (final Run r : old) readout.forget(r.wire);
        fresh = false;
        if (player == null) return;
        for (final Run r : old) call(r, "stopped", h -> h.stopped(new ClientTimedState(player, r)));
    }

    /**
     * Whether a running timed input is engaged and applies to this block hit, so the attack is the beat's: a pick volume
     * in front of that block yields to it (suite/heddle/docs/scenes-picking-and-effects.md). Since 0.10.0.
     */
    boolean claims(final BlockHitResult hit) {
        final LocalPlayer player = Minecraft.getInstance().player;
        final Run run = (Run) running().orElse(null);
        return run != null && run.handler != null && player != null && engaged(run, player) && applies(run, player, hit);
    }

    // ---------- the attack key ----------

    void onMouse(final InputEvent.MouseButton.Pre e) {
        final Minecraft mc = Minecraft.getInstance();
        if (e.getAction() == InputConstants.PRESS && mc.screen == null && mc.options.keyAttack.matchesMouse(e.getButton())) press();
    }

    void onKey(final InputEvent.Key e) {
        final Minecraft mc = Minecraft.getInstance();
        if (e.getAction() == InputConstants.PRESS && mc.screen == null && mc.options.keyAttack.matches(e.getKey(), e.getScanCode())) press();
    }

    private void press() {
        fresh = true;
        freshNanos = System.nanoTime();
    }

    /**
     * InputEvent.InteractionKeyMappingTriggered for the attack key, from Minecraft.startAttack and continueAttack (G3):
     * the first after a fresh press is judged; while engaged and applying, a suppressing run cancels every one.
     */
    void onAttack(final InputEvent.InteractionKeyMappingTriggered e) {
        if (!e.isAttack()) return;
        final boolean wasFresh = fresh;
        fresh = false;
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer player = mc.player;
        final Run run = (Run) running().orElse(null);
        if (run == null || run.handler == null || player == null || mc.level == null) return;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        if (!engaged(run, player) || !applies(run, player, hit)) return;
        if (run.suppress) {
            if (mc.gameMode != null && mc.gameMode.isDestroying()) mc.gameMode.stopDestroyBlock();
            e.setCanceled(true);
            e.setSwingHand(false);
        }
        if (!wasFresh) return;
        // B-138: the judged window may be centred after the beat (judge_centre_ms), so a press that much late counts as on time
        final BeatClock.Judgement j = run.clock.judge(freshNanos - ClientConfig.judgeCentreNanos());
        if (j == null) return;
        long sent = Long.MIN_VALUE;
        if (j.hit()) {
            send(new TimedPayloads.Hit(run.wire, j.beat(), j.offsetTicks(), hit.getBlockPos(), hit.getDirection()));
            sent = System.nanoTime();
        } else {
            run.pending.add(new double[] {j.beat(), j.offsetTicks()});
            if (run.pending.size() >= TimedPayloads.Mistimed.MAX) flush(run);
        }
        if (readout.on()) readout.press(run.wire, j.beat(), j.hit(), freshNanos, run.clock.beatNanos(j.beat(), freshNanos), sent, hit.getBlockPos());
        final BeatResult result = new BeatResult(j.beat(), j.hit() ? BeatResult.Kind.HIT : BeatResult.Kind.MISTIMED, OptionalDouble.of(j.offsetTicks()));
        call(run, "judged", h -> h.judged(new ClientJudged(player, run, result, hit)));
    }

    // ---------- each tick ----------

    /** ClientTickEvent.Post: each run's clock, its beats, its tick, and the batch of mistimed presses. */
    void onTick() {
        final Minecraft mc = Minecraft.getInstance();
        fresh = false;                                    // a press no attack took this tick (a screen, a miss time) is spent
        ticks++;
        final LocalPlayer player = mc.player;
        final long now = System.nanoTime();
        for (final Run run : List.copyOf(runs.values())) {
            run.clock.advance(now, mc.isPaused());
            if (run.paused || player == null || run.handler == null) continue;
            final ClientTimedState state = new ClientTimedState(player, run);
            if (!ClientConfig.soundOnFrame()) beats(run, player, now);
            call(run, "tick", h -> h.tick(state));
            if (ticks % FLUSH_TICKS == 0) flush(run);
        }
    }

    /**
     * B-138, each frame (RenderFrameEvent.Pre): the beats' sounds while {@code sound_on_frame} is set, its default (the
     * first frame after a beat, from the same real-time clock as the cue and the judging; before 0.9.1 the first tick
     * after it, up to 50 ms later, still chosen by setting it false), and the timing readout's frames: which beat's window
     * colour this frame's cue is drawn in, and the blocks its hits broke.
     */
    void onFrame() {
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer player = mc.player;
        final long now = System.nanoTime();
        final boolean reading = readout.on();
        for (final Run run : List.copyOf(runs.values())) {
            if (run.paused || player == null || run.handler == null) continue;
            if (ClientConfig.soundOnFrame()) beats(run, player, now);
            if (reading) {
                final double p = run.clock.phaseAt(now + ClientConfig.cueLeadNanos());
                if (run.beat.inWindow(p)) readout.frameInWindow(run.wire, run.beat.nearest(p), now);
            }
        }
        if (reading) readout.frame(now);
    }

    /** The beats that have fallen (sound_lead_ms early), each told to the handler (its sound) and the readout. */
    private void beats(final Run run, final LocalPlayer player, final long now) {
        for (final long b : run.clock.passed(now + ClientConfig.soundLeadNanos())) {
            call(run, "beat", h -> h.beat(new ClientBeat(player, run, b)));
            if (readout.on()) readout.sound(run.wire, b, now);
        }
    }

    TimingReadout readout() {
        return readout;
    }

    private void flush(final Run run) {
        if (run.pending.isEmpty()) return;
        final int n = run.pending.size();
        final long[] beats = new long[n];
        final double[] offsets = new double[n];
        for (int i = 0; i < n; i++) {
            beats[i] = (long) run.pending.get(i)[0];
            offsets[i] = run.pending.get(i)[1];
        }
        run.pending.clear();
        send(new TimedPayloads.Mistimed(run.wire, beats, offsets));
    }

    private boolean engaged(final Run run, final LocalPlayer player) {
        try {
            return run.handler.engaged(new ClientTimedState(player, run));
        } catch (final RuntimeException ex) {
            logOnce(run, "engaged", ex);
            return false;
        }
    }

    private boolean applies(final Run run, final LocalPlayer player, final BlockHitResult hit) {
        try {
            return run.handler.applies(new ClientTimedTarget(player, run, hit.getBlockPos(), player.level().getBlockState(hit.getBlockPos())));
        } catch (final RuntimeException ex) {
            logOnce(run, "applies", ex);
            return false;
        }
    }

    private void call(final Run run, final String what, final Consumer<TimedInputClientHandler> c) {
        if (run.handler == null) return;
        try {
            c.accept(run.handler);
        } catch (final RuntimeException ex) {
            logOnce(run, what, ex);
        }
    }

    private void logOnce(final Run run, final String what, final RuntimeException ex) {
        if (failed.add(run.kind + " " + what)) LOG.error("Heddle: the client timed input handler {} failed in {}", run.kind, what, ex);
    }

    private static void send(final CustomPacketPayload payload) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null || !mc.getConnection().hasChannel(payload.type())) return;
        PacketDistributor.sendToServer(payload);
    }

    /** One run the server sent: its own clock and wire number. */
    private final class Run implements ClientTimedInput {
        final int wire;
        final ResourceLocation kind;
        final String ownerKey;
        final Beat beat;
        final CompoundTag data;
        final boolean suppress;
        final TimedInputClientHandler handler;
        final BeatClock clock;
        final List<double[]> pending = new ArrayList<>();
        boolean paused;

        Run(final TimedPayloads.Start s, final Beat beat, final long nanos) {
            this.wire = s.wire();
            this.kind = s.kind();
            this.ownerKey = s.ownerKey();
            this.beat = beat;
            this.data = s.data();
            this.suppress = s.suppress();
            this.handler = handlers.get(s.kind());
            this.clock = new BeatClock(beat, s.firstBeat(), s.beatsLeft(), nanos);
            if (handler == null) LOG.warn("Heddle: the server started timed input {}, which has no client handler here; its beat runs without one", kind);
        }

        @Override
        public ResourceLocation kind() {
            return kind;
        }

        @Override
        public String ownerKey() {
            return ownerKey;
        }

        @Override
        public Beat beat() {
            return beat;
        }

        @Override
        public CompoundTag data() {
            return data.copy();
        }

        @Override
        public boolean paused() {
            return paused;
        }

        /** The phase as the cue draws it: cue_lead_ms early (B-138), so only the drawing moves. */
        @Override
        public double phase(final float partialTick) {
            return clock.phaseAt(System.nanoTime() + ClientConfig.cueLeadNanos());
        }

        @Override
        public String toString() {
            return "ClientTimedInput[" + kind + " of " + ownerKey + (paused ? ", paused" : "") + "]";
        }
    }
}
