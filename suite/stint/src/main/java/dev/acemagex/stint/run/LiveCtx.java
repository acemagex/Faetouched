package dev.acemagex.stint.run;

import dev.acemagex.heddle.api.Activity;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetSpec;
import dev.acemagex.stint.api.DrawResult;
import dev.acemagex.stint.api.LiveContext;
import dev.acemagex.stint.api.Party;
import dev.acemagex.stint.api.RecordView;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/** A live mechanic's context: the step's context, over the mechanic's settings and the state held in memory. */
final class LiveCtx implements LiveContext<Object, Object, Object> {

    private final Lives lives;
    private final Lives.Run run;
    private final Ctx<?, ?> c;

    LiveCtx(final Lives lives, final Lives.Run run, final Ctx<?, ?> c) {
        this.lives = lives;
        this.run = run;
        this.c = c;
    }

    // ---- the session's own -----------------------------------------------------------------------------------------

    @Override public Object settings() { return run.settings().mechanicSettings(); }
    @Override public Object state() { return run.value; }

    @Override
    public void state(final Object next) {
        if (!changes("state")) return;
        run.value = java.util.Objects.requireNonNull(next, "a live session's state");
        run.stale = true;
    }

    @Override
    public void send(final Object change) {
        if (changes("send")) lives.send(run, java.util.Objects.requireNonNull(change, "a live change"));
    }

    /** Whether this call may change anything: it is still running, and it is not only being asked for a view. */
    private boolean changes(final String what) {
        if (!c.open(what)) return false;
        if (!c.readOnly) return true;
        Engine.LOG.warn("Stint: the live mechanic {} called {} while asked for a view: ignored", run.settings().mechanicId(), what);
        return false;
    }

    @Override
    public void checkpoint() {
        if (changes("checkpoint") && lives.encode(run)) lives.engine().file().setDirty();
    }

    @Override
    public void setLength(final long ticks) {
        if (changes("setLength")) lives.setLength(run, ticks);
    }

    @Override
    public <T> Optional<T> args(final Class<T> type) {
        return Optional.ofNullable(run.args).filter(type::isInstance).map(type::cast);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Override
    public Party party() {
        return ((dev.acemagex.stint.api.LiveMechanic) run.settings().mechanic()).party(settings());
    }

    @Override public boolean loaded() { return !run.noWorld && lives.engine().zones().watched(run.rec); }
    @Override public OptionalLong lastTick() { return run.lastTick; }

    // ---- the zone --------------------------------------------------------------------------------------------------

    private boolean mayPlace(final String what, final BlockPos pos) {
        if (!changes(what)) return false;
        if (!loaded() || !lives.engine().alive(run.rec) || !lives.engine().zones().inside(run.rec, pos)) {
            Engine.LOG.warn("Stint: the live mechanic {} of {} called {} at {} {}: refused", run.settings().mechanicId(), run.rec.identity().asKey(), what, pos.toShortString(),
                    !loaded() ? "with part of its zone not loaded" : lives.engine().alive(run.rec) ? "outside its watched box" : "after its stint ended");
            return false;
        }
        return true;
    }

    @Override
    public void setExpected(final BlockPos pos, final BlockState state) {
        if (mayPlace("setExpected", pos)) lives.engine().zones().setExpected(run.rec, pos, state);
    }

    @Override
    public void place(final BlockPos pos, final BlockState state) {
        if (mayPlace("place", pos)) lives.engine().zones().placeQuietly(run.rec, c.level(), pos, state);
    }

    // ---- the step's ------------------------------------------------------------------------------------------------

    @Override public ServerLevel level() { return c.level(); }
    @Override public RecordView record() { return c.record(); }
    @Override public String step() { return c.step(); }
    @Override public long now() { return c.now(); }
    @Override public Optional<ServerPlayer> player() { return c.player(); }
    @Override public Optional<Activity> session() { return c.session(); }
    @Override public Set<ServerPlayer> holders() { return c.holders(); }
    @Override public Optional<TargetSpec> spec() { return c.spec(); }
    @Override public List<Anchor> anchors() { return c.anchors(); }
    @Override public RuleContext.Builder rules() { return c.rules(); }
    @Override public void pass(final double score) { c.pass(score); }
    @Override public void passUnscored() { c.passUnscored(); }
    @Override public void stopClock() { c.stopClock(); }
    @Override public void fail(final double scoreSoFar) { c.fail(scoreSoFar); }
    @Override public void skip() { c.skip(); }
    @Override public void failStint(final Component reason) { c.failStint(reason); }
    @Override public void refuse(final Component reason) { c.refuse(reason); }
    @Override public void touch() { c.touch(); }
    @Override public int inputsWanted() { return c.inputsWanted(); }
    @Override public int inputsHeld() { return c.inputsHeld(); }
    @Override public DrawResult draw(final int count) { return c.draw(count); }
    @Override public void choreograph(final ResourceLocation id, final int ticks, final CompoundTag params) { c.choreograph(id, ticks, params); }
    @Override public void handOff(final Target target, final ResourceLocation targetFile) { c.handOff(target, targetFile); }
    @Override public List<PropLine> props(final String step) { return c.props(step); }
    @Override public void setProp(final PropLine line) { c.setProp(line); }
    @Override public void changeProp(final String step, final String key, final UnaryOperator<PropLine> change) { c.changeProp(step, key, change); }
    @Override public void removeProp(final String step, final String key) { c.removeProp(step, key); }
    @Override public void deadlineIn(final long ticks) { setLength(ticks); }

    /** A zone has no members to drop. */
    @Override
    public void dropMembers(final Collection<BlockPos> gone) {
        Engine.LOG.warn("Stint: the live mechanic {} asked to drop members of a zone: refused", run.settings().mechanicId());
    }
}
