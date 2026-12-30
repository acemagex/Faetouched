package dev.acemagex.stint.run;

import dev.acemagex.heddle.api.Activity;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetQuery;
import dev.acemagex.heddle.api.TargetSpec;
import dev.acemagex.stint.api.DrawResult;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.data.Defs.StepDef;
import dev.acemagex.stint.record.Rec;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.stint.record.PropStore;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The {@link StepContext} the engine hands a step type for one call. Resolving is recorded here and applied by the
 * engine after the call returns ({@link Engine#settle}). Valid only during the call.
 */
class Ctx<S, T> implements StepContext<S, T> {

    enum Kind { NONE, PASS, FAIL, SKIP, FAIL_STINT }

    final Engine engine;
    final Rec rec;
    final int index;
    final StepDef def;
    final ServerLevel level;
    final Optional<ServerPlayer> player;
    Kind kind = Kind.NONE;
    double score;
    Component failReason;
    /** 0.9.0: why this call may not resolve its step (a live mechanic told of an unloading or an end); null when it may. */
    String noResolve;
    /** 0.9.0: a live session's call: what it leaves unresolved changes no summary (its state is never sent), and a pass with no player takes a holder. */
    boolean quiet;
    private boolean live = true;
    /**
     * 0.2.0: a context for StepType.ready and mayAct, on a step not yet begun: nothing it does changes the record, and its state
     * is the first value, never cached. 0.13.0: also for StepType.finished, on a begun step, whose own state it reads.
     */
    boolean readOnly;

    Ctx(final Engine engine, final Rec rec, final int index, final StepDef def, final ServerLevel level, final Optional<ServerPlayer> player) {
        this.engine = engine;
        this.rec = rec;
        this.index = index;
        this.def = def;
        this.level = level;
        this.player = player;
    }

    void close() {
        live = false;
    }

    /** Whether the call is still running, or logged as ignored. */
    boolean open(final String what) {
        if (live) return true;
        Engine.LOG.warn("Stint: step {} of {} called {} after its call ended: ignored", def.id(), rec.identity().asKey(), what);
        return false;
    }

    private boolean resolving(final String what) {
        if (!open(what)) return false;
        if (noResolve != null) {
            Engine.LOG.warn("Stint: step {} of {} called {} while {}: ignored", def.id(), rec.identity().asKey(), what, noResolve);
            return false;
        }
        if (readOnly) {
            Engine.LOG.warn("Stint: step {} of {} called {} while only asked about itself: ignored", def.id(), rec.identity().asKey(), what);
            return false;
        }
        if (kind != Kind.NONE) {
            Engine.LOG.warn("Stint: step {} of {} already resolved ({}); {} ignored", def.id(), rec.identity().asKey(), kind, what);
            return false;
        }
        return true;
    }

    @Override public ServerLevel level() { return level; }
    @Override public RecordView record() { return engine.view(rec); }
    @Override public String step() { return def.id(); }

    @SuppressWarnings("unchecked")
    @Override public S settings() { return (S) def.settings(); }

    /** Asked of a step not yet begun, its first state; of a begun one, its own (0.13.0: {@code StepType.finished}). */
    @SuppressWarnings("unchecked")
    @Override public T state() { return readOnly && !Engine.begun(rec.steps.get(index)) ? (T) def.type().state().initial() : (T) engine.state(rec, index, def); }

    @Override public void state(final T next) {
        if (!live || readOnly) return;
        engine.setState(rec, index, def, next);
    }

    @Override public long now() { return engine.now(); }
    @Override public Optional<ServerPlayer> player() { return player; }

    @Override public Optional<Activity> session() {
        return player.flatMap(p -> Sessions.activity(p, rec.identity().asKey()));
    }

    @Override public Set<ServerPlayer> holders() { return engine.sessions().online(rec); }
    @Override public Optional<TargetSpec> spec() { return engine.spec(rec); }

    @Override public List<Anchor> anchors() {
        return spec().map(s -> s.anchors(new TargetQuery(level.getServer(), rec.target))).orElse(List.of());
    }

    @Override public RuleContext.Builder rules() {
        final RuleContext.Builder b = engine.context(rec, level, player);
        return live && !readOnly ? b.random(random()) : b;
    }

    @Override public net.minecraft.util.RandomSource random() {
        return live && !readOnly ? dev.acemagex.stint.record.Luck.of(rec, rec.steps.get(index)) : level.getRandom();
    }

    @Override public void pass(final double s) {
        if (!resolving("pass")) return;
        kind = Kind.PASS;
        score = clamp(s);
    }

    @Override public void passUnscored() {
        if (!resolving("passUnscored")) return;
        kind = Kind.PASS;
        score = Double.NaN;
    }

    @Override public void stopClock() {
        if (live && !readOnly) engine.stopClockInTime(rec);
    }

    @Override public void fail(final double s) {
        if (!resolving("fail")) return;
        kind = Kind.FAIL;
        score = clamp(s);
    }

    @Override public void skip() {
        if (!def.optional()) {
            Engine.LOG.warn("Stint: step {} of {} is required and cannot skip itself: ignored", def.id(), rec.identity().asKey());
            return;
        }
        if (!resolving("skip")) return;
        kind = Kind.SKIP;
    }

    @Override public void failStint(final Component reason) {
        if (!engine.mayFailStint(rec, def)) return;
        if (!resolving("failStint")) return;
        kind = Kind.FAIL_STINT;
        failReason = reason;
    }

    @Override public void refuse(final Component reason) {
        player.ifPresent(p -> {
            p.displayClientMessage(reason, true);
            dev.acemagex.stint.Stint.refusedForTest(p.getScoreboardName(), reason.getString());
        });
    }

    @Override public void touch() {
        player.ifPresent(p -> engine.sessions().touch(p, rec));
    }

    @Override public int inputsWanted() { return engine.inputsWanted(rec, def, level, player); }
    @Override public int inputsHeld() { return player.isEmpty() || def.input().isEmpty() ? 0 : Engine.count(player.get(), def.input().get()); }

    @Override public DrawResult draw(final int count) {
        if (!live || readOnly) return new DrawResult.Lacking(0, count);
        return engine.draw(rec, def, player, count);
    }

    @Override public void choreograph(final ResourceLocation id, final int ticks, final CompoundTag params) {
        if (live && !readOnly) engine.choreograph(rec, id, ticks, params);
    }

    @Override public void setExpected(final BlockPos pos, final BlockState state) {
        if (live && !readOnly) engine.zones().setExpected(rec, pos, state);
    }

    @Override public void place(final BlockPos pos, final BlockState state) {
        if (live && !readOnly) engine.zones().place(rec, level, pos, state);
    }

    @Override public void handOff(final Target target, final ResourceLocation targetFile) {
        if (live && !readOnly) engine.handOff(level, target, targetFile);
    }

    // ---- 0.2.0: props ----------------------------------------------------------------------------------

    @Override public List<PropLine> props(final String step) {
        return PropStore.of(rec, step, engine.ops());
    }

    @Override public void setProp(final PropLine line) {
        if (!live || readOnly) return;
        PropStore.set(rec, def.id(), line, engine.ops());
        engine.propsChanged(rec);
    }

    @Override public void changeProp(final String step, final String key, final UnaryOperator<PropLine> change) {
        if (!live || readOnly) return;
        if (PropStore.change(rec, step, key, change, engine.ops())) engine.propsChanged(rec);
    }

    @Override public void removeProp(final String step, final String key) {
        if (!live || readOnly) return;
        if (PropStore.remove(rec, step, key)) engine.propsChanged(rec);
    }

    /** 0.7.0: members a step took away, out of the record's target. */
    @Override public void dropMembers(final java.util.Collection<net.minecraft.core.BlockPos> gone) {
        if (!live || readOnly) return;
        engine.dropMembers(rec, gone);
    }

    /** 0.16.0: a step's own deadline. */
    @Override public void deadlineIn(final long ticks) {
        if (!live || readOnly) return;
        engine.deadlineIn(rec, index, Math.max(1, ticks));
    }

    static double clamp(final double s) {
        return Double.isNaN(s) ? 0 : Math.max(0, Math.min(1, s));
    }
}
