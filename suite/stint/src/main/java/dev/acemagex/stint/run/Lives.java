package dev.acemagex.stint.run;

import dev.acemagex.stint.api.ActSource;
import dev.acemagex.stint.api.LiveAct;
import dev.acemagex.stint.api.LiveBegin;
import dev.acemagex.stint.api.LiveEnd;
import dev.acemagex.stint.api.LiveMechanic;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StintEndReason;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.data.Defs.StepDef;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.step.LiveSession;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;

/**
 * The live sessions in memory (Stint 0.9.0, docs/api-sketch-live-sessions.md): each record whose live step has begun and
 * whose zone is loaded and watched has one {@link Run}, holding the mechanic's state by reference, from the moment
 * {@link Zones} watches the zone to the first unload told of one of its chunks. {@link Zones#watched} is the one test of
 * whether its mechanic may tick, act or meet its deadline.
 *
 * <p>Every call of a mechanic is bracketed by {@link #enter} and {@link #exit}: a disturbance of the zone found inside it
 * is held until it returns, so a stint never ends inside its mechanic's own call. Server thread only.
 */
public final class Lives implements LiveSession.Host {

    /** One live session in memory. */
    static final class Run {
        final Rec rec;
        final int index;
        StepDef def;
        Object value;
        /** The checkpoint could not be read: the mechanic is never called, and the deadline fails the stint. */
        boolean broken;
        /** The state may have changed since it was last encoded. */
        boolean stale;
        boolean ending;
        boolean beginning;
        boolean lengthSet;
        /** A chunk of the zone is unloading: no block may be set. */
        boolean noWorld;
        Object args;
        OptionalLong lastTick = OptionalLong.empty();
        long logged = Long.MIN_VALUE;
        /** The views sent, as bytes. */
        final Latest<byte[]> views = new Latest<>();

        Run(final Rec rec, final int index, final StepDef def) {
            this.rec = rec;
            this.index = index;
            this.def = def;
        }

        LiveSession.Settings settings() {
            return (LiveSession.Settings) def.settings();
        }
    }

    private static final int LOG_EVERY = 1200;

    private final Engine engine;
    private final Map<String, Run> runs = new LinkedHashMap<>();
    /** identity key -> how deep the calls on it are, and what waits for them to return. */
    private final Map<String, Integer> calling = new HashMap<>();
    private final Map<String, List<Runnable>> held = new HashMap<>();

    Lives(final Engine engine) {
        this.engine = engine;
    }

    // ---- which step is live ----------------------------------------------------------------------------------------

    /** The sequence's live step, or -1 (a sequence has one at most, its last: refused at load otherwise). */
    static int liveIndex(final SequenceFile seq) {
        for (int i = 0; i < seq.steps().size(); i++) if (seq.steps().get(i).type() instanceof LiveSession) return i;
        return -1;
    }

    /** True for a record in play whose sequence has a live step: everything that could resolve or end it waits for its whole zone. */
    boolean live(final Rec r) {
        if (r.released) return false;
        final SequenceFile seq = engine.sequenceOf(r);
        return seq != null && liveIndex(seq) >= 0;
    }

    /** True while the record's live step is begun and unresolved: its holders are a party, with live sessions. */
    boolean playing(final Rec r) {
        if (r.live == null || !live(r)) return false;
        final int i = liveIndex(engine.sequenceOf(r));
        return i < r.steps.size() && r.steps.get(i).state == StepState.PENDING;
    }

    /** How many may hold the record now: a live session's party, else one. */
    int cap(final Rec r) {
        if (!playing(r)) return 1;
        final SequenceFile seq = engine.sequenceOf(r);
        return seq.steps().get(liveIndex(seq)).settings() instanceof LiveSession.Settings s ? party(s).max() : 1;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static dev.acemagex.stint.api.Party party(final LiveSession.Settings s) {
        return ((LiveMechanic) s.mechanic()).party(s.mechanicSettings());
    }

    /** Whether a player who does not hold the session may take it up or join, by the mechanic's word. */
    boolean mayJoin(final Rec r, final ServerPlayer p) {
        final Optional<Run> run = run(r);
        if (run.isEmpty() || run.get().broken) return true;
        final Ctx<?, ?> c = new Ctx<>(engine, r, run.get().index, run.get().def, p.serverLevel(), Optional.of(p));
        c.readOnly = true;
        enter(r);
        try {
            return mechanic(run.get()).mayJoin(ctx(run.get(), c));
        } catch (final RuntimeException ex) {
            log(run.get(), "asked whether a player may join", ex);
            return false;
        } finally {
            c.close();
            exit(r);
        }
    }

    /** A holder joined or left: the mechanic is told, when its zone is loaded. */
    void holder(final Rec r, final ServerPlayer p, final dev.acemagex.stint.api.HolderChange change, final Optional<dev.acemagex.heddle.api.EndReason> why) {
        final Optional<Run> found = run(r);
        if (found.isEmpty() || found.get().broken || found.get().ending || !playing(r) || !engine.zones().watched(r)) return;
        final Run run = found.get();
        engine.call(r, engine.sequenceOf(r), run.index, Optional.of(p), c -> {
            c.quiet = true;
            try {
                mechanic(run).holders(new dev.acemagex.stint.api.LiveHolder<>(ctx(run, c), p, change, why));
            } catch (final RuntimeException ex) {
                log(run, "on a holder's " + change, ex);
            }
            changed(run, c);
        });
    }

    Optional<Run> run(final Rec r) {
        final Run run = runs.get(r.identity().asKey());
        return run != null && run.rec == r ? Optional.of(run) : Optional.empty();
    }

    // ---- calls -----------------------------------------------------------------------------------------------------

    void enter(final Rec r) {
        calling.merge(r.identity().asKey(), 1, Integer::sum);
    }

    /** The call returned: what it held (a disturbance found inside it) is applied, in order. */
    void exit(final Rec r) {
        final String key = r.identity().asKey();
        if (calling.merge(key, -1, Integer::sum) > 0) return;
        calling.remove(key);
        final List<Runnable> waited = held.remove(key);
        if (waited != null) for (final Runnable w : waited) w.run();
    }

    boolean calling(final Rec r) {
        return calling.containsKey(r.identity().asKey());
    }

    /** Runs {@code what} when the calls on {@code r} have returned: now, when there are none. */
    void afterCalls(final Rec r, final Runnable what) {
        if (calling(r)) held.computeIfAbsent(r.identity().asKey(), k -> new ArrayList<>()).add(what);
        else what.run();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static LiveMechanic<Object, Object, Object, Object> mechanic(final Run run) {
        return (LiveMechanic) run.settings().mechanic();
    }

    private LiveCtx ctx(final Run run, final StepContext<?, ?> c) {
        return new LiveCtx(this, run, (Ctx<?, ?>) c);
    }

    /** A call may have changed the state: the record file is marked, or a world save would write nothing. */
    private void changed(final Run run, final Ctx<?, ?> c) {
        boolean changed = true;
        try {
            changed = mechanic(run).changed(ctx(run, c));
        } catch (final RuntimeException ex) {
            log(run, "asking whether it changed", ex);
        }
        if (!changed) return;
        run.stale = true;
        engine.file().setDirty();
    }

    /** A mechanic's throw, at most once a minute a record. */
    private void log(final Run run, final String when, final RuntimeException ex) {
        final long now = engine.now();
        if (run.logged != Long.MIN_VALUE && now - run.logged < LOG_EVERY) return;
        run.logged = now;
        Engine.LOG.error("Stint: the live mechanic {} of {} threw {}: {}", run.settings().mechanicId(), run.rec.identity().asKey(), when, ex.toString(), ex);
    }

    // ---- the step type's calls -------------------------------------------------------------------------------------

    /** The begin arguments of the begin now running ({@code Stints.begin(..., args)}), taken by the live step that begins in it. */
    Object pendingArgs;

    @Override
    public void begin(final StepContext<LiveSession.Settings, Unit> ctx) {
        final Ctx<?, ?> c = (Ctx<?, ?>) ctx;
        c.quiet = true;
        final Run run = new Run(c.rec, c.index, c.def);
        final Object args = pendingArgs;
        pendingArgs = null;
        runs.put(c.rec.identity().asKey(), run);
        run.beginning = true;
        run.args = args;
        try {
            run.value = mechanic(run).checkpoint().initial();
            if (!encode(run)) throw new IllegalStateException("its first checkpoint does not encode");
            // its holder's session becomes a live one before the mechanic hears anything
            engine.sessions().toLive(c.rec);
            mechanic(run).begun(new LiveBegin<>(ctx(run, c), Optional.ofNullable(args)));
        } catch (final RuntimeException ex) {
            log(run, "beginning", ex);
            c.kind = Ctx.Kind.FAIL_STINT;
            c.failReason = Component.translatable("stint.live.broke");
        } finally {
            run.beginning = false;
            run.args = null;
        }
        changed(run, c);
    }

    @Override
    public void act(final StepAct<LiveSession.Settings, Unit, Object> act) {
        final Ctx<?, ?> c = (Ctx<?, ?>) act.ctx();
        c.quiet = true;
        final Optional<Run> run = run(c.rec);
        if (run.isEmpty() || run.get().broken) {
            c.refuse(Component.translatable("stint.act.not_loaded"));
            return;
        }
        try {
            mechanic(run.get()).act(new LiveAct<>(ctx(run.get(), c), act.act(), act.source()));
        } catch (final RuntimeException ex) {
            log(run.get(), "on an act", ex);
        }
        changed(run.get(), c);
    }

    @Override
    public void deadline(final StepContext<LiveSession.Settings, Unit> ctx) {
        final Ctx<?, ?> c = (Ctx<?, ?>) ctx;
        final Optional<Run> run = run(c.rec);
        // never begun, or its checkpoint unreadable: no mechanic to ask, so its default
        if (run.isEmpty() || run.get().broken) {
            c.failStint(Component.translatable("stint.live.timed_out"));
            return;
        }
        mechanic(run.get()).deadline(ctx(run.get(), c));
        changed(run.get(), c);
    }

    /** The last holder left: the state goes into the record. */
    @Override
    public void left(final StepContext<LiveSession.Settings, Unit> ctx) {
        final Ctx<?, ?> c = (Ctx<?, ?>) ctx;
        c.quiet = true;
        run(c.rec).ifPresent(run -> {
            encode(run);
            engine.file().setDirty();
        });
    }

    // ---- the tick --------------------------------------------------------------------------------------------------

    /** Each server tick, after deadlines and zones: every session with a holder in the zone's level ticks once (C5: never unheld). */
    void tick() {
        tickAll();
        // views, held or not: the last one a session sent before everyone left goes out too
        for (final Run run : runs.values()) {
            if (run.ending || !engine.alive(run.rec)) continue;
            run.views.due(engine.now(), Latest.gap(run.settings().changesPerSecond())).ifPresent(v -> engine.listenerLive(run.rec, payload(run, v)));
        }
    }

    private dev.acemagex.stint.net.Payloads.Live payload(final Run run, final byte[] view) {
        return new dev.acemagex.stint.net.Payloads.Live(run.rec.identity(), run.def.id(), run.settings().mechanicId(), view);
    }

    /** {@code LiveContext.send}: read now, sent within the step's rate. */
    void send(final Run run, final Object view) {
        if (run.ending) return;
        final Optional<byte[]> bytes = bytes(run, view);
        bytes.ifPresent(run.views::put);
    }

    private Optional<byte[]> bytes(final Run run, final Object view) {
        try {
            final byte[] b = dev.acemagex.stint.net.LiveWire.view(run.settings().mechanic(), view, engine.server().registryAccess());
            if (b.length <= dev.acemagex.stint.net.Payloads.MAX_VIEW) return Optional.of(b);
            throw new IllegalStateException("a view of " + b.length + " bytes, past " + dev.acemagex.stint.net.Payloads.MAX_VIEW + ": not sent");
        } catch (final RuntimeException ex) {
            log(run, "sending a view", ex);
            return Optional.empty();
        }
    }

    /** What a player who starts watching {@code r} is shown: the latest view sent, else the mechanic's own. */
    public Optional<dev.acemagex.stint.net.Payloads.Live> viewFor(final Rec r) {
        final Optional<Run> found = run(r);
        if (found.isEmpty() || found.get().broken || found.get().ending || r.steps.get(found.get().index).state != StepState.PENDING) return Optional.empty();
        final Run run = found.get();
        if (run.views.latest().isPresent()) return run.views.latest().map(v -> payload(run, v));
        final Optional<ServerLevel> level = engine.level(r);
        if (level.isEmpty() || !engine.zones().watched(r)) return Optional.empty();
        final Ctx<?, ?> c = new Ctx<>(engine, r, run.index, run.def, level.get(), Optional.empty());
        c.readOnly = true;
        enter(r);
        try {
            return mechanic(run).view(ctx(run, c)).flatMap(v -> bytes(run, v)).map(v -> payload(run, v));
        } catch (final RuntimeException ex) {
            log(run, "showing itself to a new watcher", ex);
            return Optional.empty();
        } finally {
            c.close();
            exit(r);
        }
    }

    private void tickAll() {
        for (final Run run : List.copyOf(runs.values())) {
            final Rec r = run.rec;
            if (run.broken || run.ending || !engine.alive(r) || runs.get(r.identity().asKey()) != run) continue;
            if (r.steps.size() <= run.index || r.steps.get(run.index).state != StepState.PENDING) continue;
            if (!held(r) || !engine.zones().watched(r)) continue;
            final SequenceFile seq = playable(run);
            if (seq == null) continue;
            engine.call(r, seq, run.index, Optional.empty(), c -> {
                c.quiet = true;
                try {
                    mechanic(run).tick(ctx(run, c));
                } catch (final RuntimeException ex) {
                    log(run, "on its tick", ex);
                }
                run.lastTick = OptionalLong.of(engine.now());
                changed(run, c);
            });
        }
    }

    /** At least one holder online in the zone's level. */
    boolean held(final Rec r) {
        final Optional<ServerLevel> level = engine.level(r);
        return level.isPresent() && engine.sessions().online(r).stream().anyMatch(h -> h.level() == level.get());
    }

    /** The sequence to run the session with, its settings as the data has them now (a /reload); null when it can no longer be played. */
    private SequenceFile playable(final Run run) {
        final SequenceFile seq = engine.sequenceOf(run.rec);
        if (seq == null) return null;
        final StepDef d = seq.steps().get(run.index);
        // a reload may have named another mechanic: the state in memory is the old one's, which goes on under its old settings
        if (d != run.def && d.settings() instanceof LiveSession.Settings s && s.mechanicId().equals(run.settings().mechanicId())) run.def = d;
        return seq;
    }

    // ---- loading, unloading, ending --------------------------------------------------------------------------------

    /** The zone is wholly loaded, compared and watched again: the state is read back, and the mechanic told. */
    void loaded(final Rec r) {
        final Optional<Run> read = readIn(r);
        if (read.isEmpty()) return;
        final Run run = read.get();
        if (run.broken || r.steps.get(run.index).state != StepState.PENDING) return;
        engine.call(r, engine.sequenceOf(r), run.index, Optional.empty(), c -> {
            c.quiet = true;
            try {
                mechanic(run).loaded(ctx(run, c));
            } catch (final RuntimeException ex) {
                log(run, "as its zone loaded", ex);
            }
            changed(run, c);
        });
        // a player is sent a plot's first chunk before the whole of it is loaded and watched: they are shown it now
        if (run.views.latest().isEmpty()) viewFor(r).ifPresent(v -> engine.listenerLive(r, v));
    }

    /**
     * After a /reload: a session whose sequence did not load when its zone did is read in now that it does; any session's
     * deadline that passed while its sequence did not load is met (none waits in the queue for it any more); and watchers
     * are told again what is played, since a summary sent meanwhile named no mechanic.
     */
    public void afterReload() {
        for (final Rec r : List.copyOf(engine.file().all())) {
            if (!live(r)) continue;
            engine.propsChanged(r);
            if (!engine.zones().watched(r)) continue;
            // one in memory all the while shows itself again: its client halves were told it was gone
            if (run(r).isPresent()) viewFor(r).ifPresent(v -> engine.listenerLive(r, v));
            else loaded(r);
            engine.resolveDue(r);
        }
    }

    /** The state read back into memory, the mechanic told nothing; empty when there is none to read, or it is there already. */
    Optional<Run> readIn(final Rec r) {
        if (r.released || r.live == null || run(r).isPresent()) return Optional.empty();
        final SequenceFile seq = engine.sequenceOf(r);
        final int i = seq == null ? -1 : liveIndex(seq);
        if (i < 0) return Optional.empty();
        final Run run = new Run(r, i, seq.steps().get(i));
        try {
            run.value = Engine.decode(mechanic(run).checkpoint(), r.live);
        } catch (final RuntimeException ex) {
            run.broken = true;
            Engine.LOG.error("Stint: the checkpoint of {} cannot be read by {} ({}): the session is not played, and fails at its deadline; /stint reset releases it",
                    r.identity().asKey(), run.settings().mechanicId(), ex.toString());
        }
        runs.put(r.identity().asKey(), run);
        return Optional.of(run);
    }

    /** The first chunk of the zone is unloading: the mechanic is told, its state written, and the session leaves memory. */
    void unloading(final Rec r) {
        final Optional<Run> found = run(r);
        if (found.isEmpty()) return;
        final Run run = found.get();
        final Optional<ServerLevel> level = engine.level(r);
        if (!run.broken && !run.ending && level.isPresent() && r.steps.get(run.index).state == StepState.PENDING) {
            run.noWorld = true;
            final Ctx<?, ?> c = new Ctx<>(engine, r, run.index, run.def, level.get(), Optional.empty());
            c.noResolve = "its zone is unloading";
            enter(r);
            try {
                mechanic(run).unloading(ctx(run, c));
            } catch (final RuntimeException ex) {
                log(run, "as its zone unloaded", ex);
            } finally {
                c.close();
                exit(r);
            }
        }
        encode(run);
        engine.file().setDirty();
        runs.remove(r.identity().asKey());
    }

    /**
     * The stint is ending: its mechanic is told first, the record and its watch still standing. False when it is already
     * ending (something inside {@code ended} asked to end it again): the caller does nothing.
     */
    boolean ending(final Rec r, final StintEndReason reason, final Optional<Component> detail, final Optional<ServerPlayer> player) {
        final Optional<Run> found = run(r);
        if (found.isEmpty()) {
            if (!r.released && r.live != null) Engine.LOG.warn("Stint: {} ended ({}) with its zone not loaded: its live mechanic was not told", r.identity().asKey(), reason);
            return true;
        }
        final Run run = found.get();
        if (run.ending) return false;
        run.ending = true;
        final Optional<ServerLevel> level = engine.level(r);
        if (run.broken || level.isEmpty()) return true;
        final Optional<ServerPlayer> who = player.filter(p -> p.level() == level.get())
                .or(() -> engine.sessions().online(r).stream().filter(h -> h.level() == level.get()).findFirst());
        final Ctx<?, ?> c = new Ctx<>(engine, r, run.index, run.def, level.get(), who);
        c.noResolve = "the stint is ending";
        enter(r);
        try {
            mechanic(run).ended(new LiveEnd<>(ctx(run, c), reason, detail));
        } catch (final RuntimeException ex) {
            log(run, "as the stint ended", ex);
        } finally {
            c.close();
            // whatever its own last changes disturbed no longer matters
            if (calling.getOrDefault(r.identity().asKey(), 0) <= 1) held.remove(r.identity().asKey());
            exit(r);
        }
        return true;
    }

    /** The record is gone or released. */
    void forget(final Rec r) {
        if (run(r).isPresent()) runs.remove(r.identity().asKey());
        held.remove(r.identity().asKey());
    }

    // ---- the checkpoint --------------------------------------------------------------------------------------------

    /** Writes the state into the record; false (logged, the last good checkpoint kept) when its codec refuses it. */
    boolean encode(final Run run) {
        if (run.broken) return false;
        try {
            final StepFormat<Object> f = mechanic(run).checkpoint();
            final CompoundTag t = new CompoundTag();
            t.putInt("format", f.format());
            t.put("value", f.codec().encodeStart(NbtOps.INSTANCE, run.value).getOrThrow(IllegalStateException::new));
            run.rec.live = t;
            run.stale = false;
            return true;
        } catch (final RuntimeException ex) {
            log(run, "writing its checkpoint", ex);
            return false;
        }
    }

    /** Before the record file is written: every state that may have changed goes into its record. */
    void flush() {
        for (final Run run : runs.values()) if (run.stale) encode(run);
    }

    /** The server is stopping: the last moment Stint can write (the server saves after it, with the engine gone). */
    public void stopAll() {
        flush();
        if (!runs.isEmpty()) engine.file().setDirty();
        runs.clear();
        calling.clear();
        held.clear();
    }

    /** {@code StintRecords.live}: the state in memory, when it is of this type. */
    <C> Optional<C> read(final Rec r, final Class<C> type) {
        return run(r).filter(x -> !x.broken && !x.ending && r.steps.get(x.index).state == StepState.PENDING).map(x -> x.value).filter(type::isInstance).map(type::cast);
    }

    /** {@code LiveContext.setLength}. */
    void setLength(final Run run, final long ticks) {
        if (!run.beginning || run.lengthSet) {
            Engine.LOG.warn("Stint: the live mechanic {} of {} set its length {}: ignored", run.settings().mechanicId(), run.rec.identity().asKey(),
                    run.lengthSet ? "twice" : "outside begun");
            return;
        }
        run.lengthSet = true;
        engine.deadlineIn(run.rec, run.index, Math.max(1, ticks));
    }

    Engine engine() {
        return engine;
    }

    /** Whether an act with this source may reach the session now, or why not. */
    Optional<Component> refusesAct(final Rec r, final ActSource source) {
        if (calling(r)) return Optional.of(Component.translatable("stint.act.busy"));
        if (run(r).isEmpty() || !engine.zones().watched(r)) return Optional.of(Component.translatable("stint.act.not_loaded"));
        if (source == ActSource.WORLD && !held(r)) return Optional.of(Component.translatable("stint.act.unheld"));
        return Optional.empty();
    }
}
