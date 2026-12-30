package dev.acemagex.heddle.timed;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.activity.ActivitiesImpl;
import dev.acemagex.heddle.activity.ActivityObserver;
import dev.acemagex.heddle.api.Activity;
import dev.acemagex.heddle.api.ActivityRules;
import dev.acemagex.heddle.api.Beat;
import dev.acemagex.heddle.api.BeatResult;
import dev.acemagex.heddle.api.Claims;
import dev.acemagex.heddle.api.EndReason;
import dev.acemagex.heddle.api.TimedEnd;
import dev.acemagex.heddle.api.TimedHit;
import dev.acemagex.heddle.api.TimedInput;
import dev.acemagex.heddle.api.TimedInputHandler;
import dev.acemagex.heddle.api.TimedInputSpec;
import dev.acemagex.heddle.api.TimedInputs;
import dev.acemagex.heddle.api.TimedResults;
import dev.acemagex.heddle.api.TimedState;
import dev.acemagex.heddle.api.TimedTarget;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Heddle's {@link TimedInputs} (suite/heddle/docs/timed-input.md): the registered handlers, each player's timed inputs and
 * their runs (one {@link BeatLedger} each), kept with their owning activity, restarted after a respawn, a change of
 * dimension or a resume, ended and scored by the server. The game's events reach it through the {@code on*} methods,
 * which Heddle's entry wires; the arbiter tells it of its activities through {@link ActivityObserver}. Server thread.
 * Internal.
 */
public final class TimedInputsImpl implements TimedInputs, ActivityObserver {

    private static final Logger LOG = LogUtils.getLogger();
    private static final int BATCH = 20;
    private static volatile TimedInputsImpl instance;

    private final ActivitiesImpl activities;
    private final IntSupplier burst;
    private final Supplier<Double> slack;
    private final IntSupplier grace;
    private final BooleanSupplier allowFakePlayers;
    private final Map<ResourceLocation, TimedInputHandler> handlers = new LinkedHashMap<>();
    private volatile boolean fixed;
    private final Map<UUID, List<Input>> inputs = new HashMap<>();
    private int nextWire = 1;

    public TimedInputsImpl(final ActivitiesImpl activities, final IntSupplier burst, final Supplier<Double> slack, final IntSupplier grace,
            final BooleanSupplier allowFakePlayers) {
        this.activities = Objects.requireNonNull(activities, "activities");
        this.burst = burst;
        this.slack = slack;
        this.grace = grace;
        this.allowFakePlayers = allowFakePlayers;
        activities.setObserver(this);
        instance = this;
    }

    /** The running service, for the test world's rows (a headless server has no client to send hits). */
    @Nullable
    public static TimedInputsImpl instance() {
        return instance;
    }

    public synchronized void registerHandler(final ResourceLocation id, final TimedInputHandler handler) {
        if (fixed) throw new IllegalStateException("Heddle: timed input handlers are fixed after RegisterHeddleEvent (" + id + ")");
        if (handlers.putIfAbsent(id, Objects.requireNonNull(handler, "handler")) != null) throw new IllegalStateException("Heddle: a second timed input handler " + id);
    }

    public synchronized void fix() {
        fixed = true;
    }

    // ---------- the service ----------

    @Override
    public Optional<TimedInput> start(final ServerPlayer player, final ResourceLocation kind, final Activity owner, final TimedInputSpec spec) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(spec, "spec");
        serverThread(player);
        final TimedInputHandler handler = handlers.get(kind);
        if (handler == null || !owner.running()) return Optional.empty();
        // the owner must be this player's own activity (not another player's handle)
        if (activities.get(player, owner.kind(), owner.key()).orElse(null) != owner) return Optional.empty();
        final Optional<ActivityRules> rules = activities.rulesOf(owner.kind());
        if (rules.isEmpty() || !rules.get().claims().contains(Claims.BEAT)) return Optional.empty();
        if (spec.suppressesMining() && !rules.get().claims().contains(Claims.ATTACK)) return Optional.empty();
        // what timed_start can carry: the owner key as a string of at most 256, the data within the client's NBT quota
        if (owner.key().length() > TimedPayloads.Start.MAX_KEY || spec.data().sizeInBytes() > TimedPayloads.Start.MAX_DATA_BYTES) {
            LOG.warn("Heddle: a timed input of kind {} was refused: its owner key ({} characters, at most {}) or its data ({} bytes, at most {}) is too long to send",
                    kind, owner.key().length(), TimedPayloads.Start.MAX_KEY, spec.data().sizeInBytes(), TimedPayloads.Start.MAX_DATA_BYTES);
            return Optional.empty();
        }
        for (final Input in : list(player)) if (in.owner == owner) return Optional.empty();
        final Input in = new Input(player, kind, handler, owner, spec);
        list(player).add(in);
        activities.setTimed(player, owner, Optional.of(specTag(kind, spec, spec.beats())));
        if (owner.paused()) {
            in.paused = true;
            in.nextFirst = 0;
            in.beatsLeft = spec.beats();
        } else {
            in.begin(player, 0, spec.beats(), false);
        }
        return Optional.of(in);
    }

    @Override
    public Optional<TimedInput> running(final ServerPlayer player) {
        final List<Input> list = inputs.get(player.getUUID());
        if (list != null) for (final Input in : list) if (in.running && !in.paused) return Optional.of(in);
        return Optional.empty();
    }

    @Override
    public List<TimedInput> all(final ServerPlayer player) {
        final List<Input> list = inputs.get(player.getUUID());
        return list == null ? List.of() : List.copyOf(list);
    }

    private List<Input> list(final ServerPlayer player) {
        return inputs.computeIfAbsent(player.getUUID(), u -> new ArrayList<>());
    }

    // ---------- the arbiter's changes ----------

    @Override
    public void paused(final ServerPlayer player, final Activity activity) {
        final Input in = byOwner(player, activity);
        if (in != null && !in.paused) in.pause(player);
    }

    @Override
    public void resumed(final ServerPlayer player, final Activity activity) {
        final Input in = byOwner(player, activity);
        if (in == null || !in.paused) return;
        // a counted input whose beats all fell before its pause has nothing left to play: it is done
        if (in.beatsLeft.isPresent() && in.beatsLeft.getAsInt() <= 0) {
            in.player = player;
            in.end(player, TimedEnd.Why.COUNTED_OUT, true, true);
            return;
        }
        in.begin(player, in.nextFirst, in.beatsLeft, true);
    }

    @Override
    public void ended(final ServerPlayer player, final Activity activity, final EndReason reason) {
        final Input in = byOwner(player, activity);
        if (in != null) in.end(player, reason == EndReason.LOGOUT ? TimedEnd.Why.LOGOUT : TimedEnd.Why.OWNER_ENDED, true, false);
    }

    @Override
    public void restored(final ServerPlayer player, final Activity activity, final Optional<CompoundTag> timed) {
        if (timed.isEmpty()) return;
        final CompoundTag t = timed.get();
        final ResourceLocation kind = ResourceLocation.tryParse(t.getString("kind"));
        final TimedInputHandler handler = kind == null ? null : handlers.get(kind);
        if (handler == null) {
            LOG.warn("Heddle: {}'s activity {} held a timed input of kind {}, which is no longer registered; it is dropped", player.getGameProfile().getName(), activity.kind(), t.getString("kind"));
            activities.setTimed(player, activity, Optional.empty());
            return;
        }
        final Beat beat;
        try {
            beat = new Beat(t.getDouble("period"), t.getDouble("window"));
        } catch (final IllegalArgumentException bad) {
            LOG.warn("Heddle: a saved timed input could not be read ({}); it is dropped", bad.getMessage());
            activities.setTimed(player, activity, Optional.empty());
            return;
        }
        TimedInputSpec spec = TimedInputSpec.of(beat).data(t.getCompound("data"));
        if (t.getBoolean("suppress")) spec = spec.suppressMining();
        final OptionalInt left = t.contains("beats_left") ? OptionalInt.of(Math.max(1, t.getInt("beats_left"))) : OptionalInt.empty();
        if (left.isPresent()) spec = spec.beats(left.getAsInt());
        final Input in = new Input(player, kind, handler, activity, spec);
        list(player).add(in);
        if (activity.paused()) {
            in.paused = true;
            in.nextFirst = 0;
            in.beatsLeft = left;
        } else {
            in.begin(player, 0, left, false);
        }
    }

    @Nullable
    private Input byOwner(final ServerPlayer player, final Activity owner) {
        final List<Input> list = inputs.get(player.getUUID());
        if (list == null) return null;
        for (final Input in : list) if (in.owner == owner && in.running) return in;
        return null;
    }

    // ---------- the game's events ----------

    /** PlayerTickEvent.Post on the server: results whose grace has passed, and counted runs that ran out. */
    public void onTick(final ServerPlayer player) {
        if (player instanceof FakePlayer && !allowFakePlayers.getAsBoolean()) return;
        final List<Input> list = inputs.get(player.getUUID());
        if (list == null || list.isEmpty()) return;
        final long now = activities.clock(player);
        for (final Input in : List.copyOf(list)) {
            if (!in.running || in.paused || in.ledger == null) continue;
            in.deliver(player, in.ledger.resolve(now));
            if (in.ledger.countedOut(now)) in.end(player, TimedEnd.Why.COUNTED_OUT, true, true);
        }
    }

    /** PlayerRespawnEvent and PlayerChangedDimensionEvent: every running run restarts on both sides. */
    public void onRestart(final ServerPlayer player) {
        final List<Input> list = inputs.get(player.getUUID());
        if (list == null) return;
        final long now = activities.clock(player);
        for (final Input in : List.copyOf(list)) {
            if (!in.running) continue;
            in.player = player;                            // paused ones too: stop() and the handlers get the live player
            if (in.paused || in.ledger == null) continue;
            // even a run begun at this very moment is started again: its timed_start may have gone to the old client player
            // (before the respawn packet), whose runs the client clears at Clone; the client replaces any run of the same
            // kind and owner key, so a resume and a restart in one moment still leave it one run
            final OptionalInt left = in.ledger.beatsLeft(now);
            if (left.isPresent() && left.getAsInt() <= 0) {
                in.end(player, TimedEnd.Why.COUNTED_OUT, true, true);   // every beat has fallen: nothing to restart
                continue;
            }
            in.deliver(player, in.ledger.drain(now));
            in.begin(player, in.ledger.nextFirstBeat(now), left, false);
        }
    }

    /**
     * PlayerLoggedOutEvent, before the arbiter's own (which saves): every run ends with LOGOUT, and the beats a counted
     * run still has are written into the spec its activity keeps, for the run that starts again at login.
     */
    public void onLogout(final ServerPlayer player) {
        final List<Input> list = inputs.remove(player.getUUID());
        if (list == null) return;
        final long now = activities.clock(player);
        for (final Input in : list) {
            if (!in.running) continue;
            OptionalInt left = in.beatsLeft;
            if (in.ledger != null) {
                in.deliver(player, in.ledger.drain(now));
                left = in.ledger.beatsLeft(now);
            }
            if (left.isPresent() && left.getAsInt() == 0) {
                activities.setTimed(player, in.owner, Optional.empty());
            } else {
                activities.setTimed(player, in.owner, Optional.of(specTag(in.kind, in.spec, left)));
            }
            in.running = false;
            in.call(h -> h.ended(new TimedEnd(player, in, TimedEnd.Why.LOGOUT)));
        }
    }

    /** ServerStoppedEvent. */
    public void onServerStopped() {
        inputs.clear();
    }

    /** PlayerInteractEvent.LeftClickBlock on the server: START cancelled where an engaged, suppressing input applies. */
    public void onLeftClick(final PlayerInteractEvent.LeftClickBlock e) {
        if (e.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || !(e.getEntity() instanceof ServerPlayer player)) return;
        if (suppressed(player, e.getPos(), e.getFace() == null ? Direction.UP : e.getFace())) e.setCanceled(true);
    }

    /** Whether ordinary mining of this block is suppressed for this player now. */
    public boolean suppressed(final ServerPlayer player, final BlockPos pos, final Direction face) {
        // a machine's stand-in may share its placer's UUID (Create's DeployerFakePlayer.getUUID): only the very player
        // object that holds the input is suppressed, and stand-ins only under the test switch
        if (player instanceof FakePlayer && !allowFakePlayers.getAsBoolean()) return false;
        final List<Input> list = inputs.get(player.getUUID());
        if (list == null) return false;
        for (final Input in : List.copyOf(list)) {
            if (!in.running || in.paused || !in.spec.suppressesMining() || in.player != player) continue;
            if (in.engaged(player) && in.applies(player, pos, face)) return true;
        }
        return false;
    }

    /** heddle:timed_hit. Answers why it was refused, or null when accepted (public for the test world's rows). */
    @Nullable
    public String receiveHit(final ServerPlayer player, final TimedPayloads.Hit p, final long nanos) {
        final String why = judgeHit(player, p, nanos);
        if (TimingEcho.enabled()) {
            // B-138's timing readout: the server's half of this hit, read before anything else changes the run
            final Input in = byWire(player, p.wire());
            final double serverOffset = in == null || in.ledger == null ? Double.NaN : in.ledger.realOffsetTicks(p.beat(), nanos);
            // the block is read only for an accepted hit, which passed the reach check: a refused hit may name any position,
            // and reading it could load or generate a chunk on the server thread
            final boolean broke = why == null && player.level().isLoaded(p.pos()) && player.level().getBlockState(p.pos()).isAir();
            TimingEcho.record(new TimingEcho.Echo(p.wire(), p.beat(), nanos, why, serverOffset, broke));
        }
        return why;
    }

    @Nullable
    private String judgeHit(final ServerPlayer player, final TimedPayloads.Hit p, final long nanos) {
        if (player instanceof FakePlayer && !allowFakePlayers.getAsBoolean()) return "a machine's stand-in player";
        final Input in = byWire(player, p.wire());
        if (in == null) return "no such run";
        if (in.player != player) return "not the player of this run";
        if (in.paused || in.ledger == null || in.owner.paused()) return "paused";
        if (!player.canInteractWithBlock(p.pos(), 1.0)) return "out of reach";
        if (!in.engaged(player)) return "not engaged";
        if (!in.applies(player, p.pos(), p.face())) return "does not apply to that block";
        final String why = in.ledger.hit(p.beat(), p.offset(), activities.clock(player), nanos);
        if (why != null) return why;
        in.call(h -> h.hit(new TimedHit(player, in, p.beat(), p.offset(), p.pos(), p.face())));
        return null;
    }

    /** heddle:timed_mistimed. */
    public void receiveMistimed(final ServerPlayer player, final TimedPayloads.Mistimed p, final long nanos) {
        if (player instanceof FakePlayer && !allowFakePlayers.getAsBoolean()) return;
        final Input in = byWire(player, p.wire());
        if (in == null || in.ledger == null) return;
        final long now = activities.clock(player);
        for (int i = 0; i < p.beats().length; i++) in.ledger.mistimed(p.beats()[i], p.offsets()[i], now, nanos);
    }

    /** The start a running input last sent its client, or null (for the test world's rows, which play the client's part). */
    @Nullable
    public TimedPayloads.Start startOf(final TimedInput input) {
        return input instanceof Input in && in.running && !in.paused ? in.lastStart : null;
    }

    /** A running input's current wire number, or -1 (for the test world's rows, which play the client's part). */
    public int wireOf(final TimedInput input) {
        return input instanceof Input in && in.running && !in.paused ? in.wire : -1;
    }

    @Nullable
    private Input byWire(final ServerPlayer player, final int wire) {
        final List<Input> list = inputs.get(player.getUUID());
        if (list == null) return null;
        for (final Input in : list) if (in.running && in.wire == wire) return in;
        return null;
    }

    static CompoundTag specTag(final ResourceLocation kind, final TimedInputSpec spec, final OptionalInt beatsLeft) {
        final CompoundTag t = new CompoundTag();
        t.putString("kind", kind.toString());
        t.putDouble("period", spec.beat().periodTicks());
        t.putDouble("window", spec.beat().windowTicks());
        if (beatsLeft.isPresent()) t.putInt("beats_left", beatsLeft.getAsInt());
        t.putBoolean("suppress", spec.suppressesMining());
        t.put("data", spec.data());
        return t;
    }

    private static void serverThread(final ServerPlayer player) {
        if (player.getServer() == null || !player.getServer().isSameThread()) throw new IllegalStateException("Heddle: TimedInputs is called on the server thread only");
    }

    private static void send(final ServerPlayer player, final net.minecraft.network.protocol.common.custom.CustomPacketPayload payload) {
        if (player instanceof FakePlayer || player.connection == null) return;
        if (!player.connection.hasChannel(payload.type())) return;
        PacketDistributor.sendToPlayer(player, payload);
    }

    /** One timed input: the same object across restarts; each run has its own ledger and wire number. */
    private final class Input implements TimedInput {
        final UUID uuid;
        final ResourceLocation kind;
        final TimedInputHandler handler;
        final Activity owner;
        final TimedInputSpec spec;
        BeatLedger ledger;
        int wire;
        /** The last start sent to the client (for the test world's rows, which play the client's part). */
        @Nullable TimedPayloads.Start lastStart;
        boolean running = true;
        boolean paused;
        long nextFirst;
        OptionalInt beatsLeft = OptionalInt.empty();
        ServerPlayer player;

        Input(final ServerPlayer player, final ResourceLocation kind, final TimedInputHandler handler, final Activity owner, final TimedInputSpec spec) {
            this.uuid = player.getUUID();
            this.player = player;
            this.kind = kind;
            this.handler = handler;
            this.owner = owner;
            this.spec = spec;
        }

        /** A new run: a new ledger and wire number, sent to the client. */
        void begin(final ServerPlayer player, final long firstBeat, final OptionalInt count, final boolean resumed) {
            this.player = player;
            final long now = activities.clock(player);
            // 0.9.0 (H9): the run's start on real time too, so a slow server does not refuse hits the client timed honestly
            ledger = new BeatLedger(spec.beat(), firstBeat, now, System.nanoTime(), count, burst.getAsInt(), slack.get(), grace.getAsInt());
            wire = nextWire++;
            paused = false;
            lastStart = new TimedPayloads.Start(wire, kind, owner.key(), firstBeat, spec.beat().periodTicks(), spec.beat().windowTicks(),
                    count.isPresent() ? count.getAsInt() : -1, spec.suppressesMining(), spec.data(), resumed);
            send(player, lastStart);
        }

        void pause(final ServerPlayer player) {
            final long now = activities.clock(player);
            if (ledger != null) {
                deliver(player, ledger.drain(now));
                nextFirst = ledger.nextFirstBeat(now);
                beatsLeft = ledger.beatsLeft(now);
            }
            ledger = null;
            paused = true;
            send(player, new TimedPayloads.Stop(wire, true));
        }

        /** Ends it: the fallen beats' results, then ended; tells the client unless the player left. */
        void end(final ServerPlayer player, final TimedEnd.Why why, final boolean tellClient, final boolean clearSpec) {
            if (!running) return;
            if (ledger != null) deliver(player, ledger.drain(activities.clock(player)));
            running = false;
            final List<Input> list = inputs.get(uuid);
            if (list != null) list.remove(this);
            if (clearSpec && owner.running()) activities.setTimed(player, owner, Optional.empty());
            if (tellClient) send(player, new TimedPayloads.Stop(wire, false));
            call(h -> h.ended(new TimedEnd(player, this, why)));
        }

        void deliver(final ServerPlayer player, final List<BeatResult> results) {
            for (int i = 0; i < results.size(); i += BATCH) {
                final List<BeatResult> part = results.subList(i, Math.min(results.size(), i + BATCH));
                call(h -> h.results(new TimedResults(player, this, part)));
            }
        }

        boolean engaged(final ServerPlayer player) {
            try {
                return handler.engaged(new TimedState(player, this));
            } catch (final RuntimeException e) {
                LOG.error("Heddle: the timed input handler {} failed in engaged", kind, e);
                return false;
            }
        }

        boolean applies(final ServerPlayer player, final BlockPos pos, final Direction face) {
            try {
                return handler.applies(new TimedTarget(player, this, pos, player.serverLevel().getBlockState(pos), face));
            } catch (final RuntimeException e) {
                LOG.error("Heddle: the timed input handler {} failed in applies", kind, e);
                return false;
            }
        }

        void call(final java.util.function.Consumer<TimedInputHandler> what) {
            try {
                what.accept(handler);
            } catch (final RuntimeException e) {
                LOG.error("Heddle: the timed input handler {} failed", kind, e);
            }
        }

        @Override
        public ResourceLocation kind() {
            return kind;
        }

        @Override
        public Activity owner() {
            return owner;
        }

        @Override
        public TimedInputSpec spec() {
            return spec;
        }

        @Override
        public long startedAt() {
            return ledger == null ? -1 : ledger.startedAt();
        }

        @Override
        public boolean running() {
            return running;
        }

        @Override
        public void stop() {
            if (!running) return;
            // the player object of the latest run (a respawn's begin replaces it); a machine's stand-in is in no player list
            if (player != null) end(player, TimedEnd.Why.STOPPED, true, true);
        }

        @Override
        public String toString() {
            return "TimedInput[" + kind + " of " + owner.kind() + "/" + owner.key() + (paused ? ", paused" : "") + "]";
        }
    }
}
