package dev.acemagex.knack.run;

import dev.acemagex.heddle.api.Activities;
import dev.acemagex.heddle.api.Activity;
import dev.acemagex.heddle.api.ActivityView;
import dev.acemagex.heddle.api.PlayerData;
import dev.acemagex.knack.api.KnackEndReason;
import dev.acemagex.knack.api.KnackRun;
import dev.acemagex.knack.api.KnackRunning;
import dev.acemagex.knack.api.KnackRuns;
import dev.acemagex.knack.api.KnackView;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.LogicalSide;

/**
 * Knack's {@link KnackRunning}: runs are Heddle activities; cooldowns and each knack's data live in {@code knack:state}.
 * Also keeps, server-side and unsaved, the reason Knack recorded before ending a run itself, and when each run paused
 * or ended for a reason that holds the server's speed for the margin (api-sketch-0.1.md, section 3.4 and 8).
 */
public final class RunningImpl implements KnackRunning {

    private final Supplier<Activities> activities;
    private final Supplier<PlayerData<KnackState>> state;
    private final Map<Key, KnackEndReason> recorded = new ConcurrentHashMap<>();
    private final Map<Key, Long> holds = new ConcurrentHashMap<>();

    record Key(UUID player, String knack) { }

    public RunningImpl(final Supplier<Activities> activities, final Supplier<PlayerData<KnackState>> state) {
        this.activities = activities;
        this.state = state;
    }

    private static LogicalSide side(final Player player) {
        return player.level().isClientSide() ? LogicalSide.CLIENT : LogicalSide.SERVER;
    }

    long clock(final Player player) {
        return activities.get().clock(player);
    }

    @Override
    public Optional<KnackRun> run(final ServerPlayer player, final ResourceLocation knack) {
        return handle(player, knack).map(a -> new KnackRunImpl(this, player, a));
    }

    Optional<Activity> handle(final ServerPlayer player, final ResourceLocation knack) {
        final Optional<Activity> run = activities.get().get(player, Kinds.RUN, knack.toString());
        return run.isPresent() ? run : activities.get().get(player, Kinds.MODE, knack.toString());
    }

    @Override
    public List<KnackRun> runs(final ServerPlayer player) {
        final List<KnackRun> out = new ArrayList<>();
        for (final ActivityView v : activities.get().list(player)) {
            if (!Kinds.isKnacks(v.kind())) continue;
            activities.get().get(player, v.kind(), v.key()).ifPresent(a -> out.add(new KnackRunImpl(this, player, a)));
        }
        return out;
    }

    /** The player's mode runs (R1). */
    List<Activity> modes(final ServerPlayer player) {
        final List<Activity> out = new ArrayList<>();
        for (final ActivityView v : activities.get().list(player)) {
            if (Kinds.MODE.equals(v.kind())) activities.get().get(player, v.kind(), v.key()).ifPresent(out::add);
        }
        return out;
    }

    @Override
    public KnackView view(final Player player, final ResourceLocation knack) {
        final LogicalSide side = side(player);
        final long clock = clock(player);
        Optional<ActivityView> run = Optional.empty();
        for (final ActivityView v : activities.get().list(player)) {
            if (Kinds.isKnacks(v.kind()) && v.key().equals(knack.toString())) {
                run = Optional.of(v);
                break;
            }
        }
        final KnackState.Entry e = state.get().get(player).entry(knack);
        final CompoundTag data = side == LogicalSide.SERVER ? e.serverData(clock) : e.data();
        final long speedsUntil = speedsUntil(side, run, clock, holds.get(new Key(player.getUUID(), knack.toString())));
        return new KnackView(side, run, e.cooldownUntil(), clock, data, speedsUntil);
    }

    /**
     * Until when a run's speed applies (section 8). Server: an unpaused run's own end, or a noted hold (an end or pause
     * plus the margin) still open; client: an unpaused run's stated end. Long.MAX_VALUE for a run with no end; 0 for none.
     */
    static long speedsUntil(final LogicalSide side, final Optional<ActivityView> run, final long clock, final Long hold) {
        if (run.isPresent() && !run.get().paused()) {
            if (run.get().endsAt().isEmpty()) return Long.MAX_VALUE;
            final long own = run.get().endsAt().getAsLong();
            return side == LogicalSide.SERVER ? own : own - KnackRuns.MARGIN_TICKS;
        }
        if (side == LogicalSide.SERVER && hold != null && clock < hold) return hold;
        return 0;
    }

    @Override
    public long cooldownUntil(final Player player, final ResourceLocation knack) {
        return state.get().get(player).entry(knack).cooldownUntil();
    }

    @Override
    public void startCooldown(final ServerPlayer player, final ResourceLocation knack, final long ticks) {
        final long until = clock(player) + Math.max(0, ticks);
        state.get().update(player, s -> s.withCooldown(knack, until));
    }

    @Override
    public void clearCooldown(final ServerPlayer player, final ResourceLocation knack) {
        state.get().update(player, s -> s.withCooldown(knack, 0));
    }

    @Override
    public CompoundTag data(final Player player, final ResourceLocation knack) {
        final KnackState.Entry e = state.get().get(player).entry(knack);
        return side(player) == LogicalSide.SERVER ? e.serverData(clock(player)) : e.data(); // both copies
    }

    @Override
    public void updateData(final ServerPlayer player, final ResourceLocation knack, final UnaryOperator<CompoundTag> change) {
        final long clock = clock(player);
        final KnackState before = state.get().get(player);
        final KnackState after = before.rise(knack, clock, change);
        if (!after.equals(before)) state.get().set(player, after);
    }

    @Override
    public void fallData(final ServerPlayer player, final ResourceLocation knack, final UnaryOperator<CompoundTag> change) {
        final long clock = clock(player);
        final KnackState before = state.get().get(player);
        final KnackState after = before.fall(knack, clock, change);
        // a fall inside an open margin that leaves the client's value as it was is not resent
        if (sends(before, after, knack, clock)) state.get().set(player, after);
    }

    /** Whether the player has an unpaused run of this knack (knack:running). */
    public boolean runningUnpaused(final ServerPlayer player, final ResourceLocation knack) {
        return handle(player, knack).filter(a -> !a.paused()).isPresent();
    }

    /** R2: ends the player's mode run of this knack, if one is current (STOPPED). A knack:run run is left. */
    public void endModeOf(final ServerPlayer player, final ResourceLocation knack) {
        activities.get().get(player, Kinds.MODE, knack.toString()).ifPresent(a -> end(player, a, KnackEndReason.STOPPED));
    }

    /** Whether a fall is written (and so sent): never when nothing changed; inside an open margin only when the client's
     *  value changed (the held value and its end stay). */
    static boolean sends(final KnackState before, final KnackState after, final ResourceLocation knack, final long clock) {
        if (after.equals(before)) return false;
        final boolean open = before.entry(knack).held().filter(h -> clock < h.until()).isPresent();
        return !open || !after.entry(knack).data().equals(before.entry(knack).data());
    }

    /** Ends a run itself, having recorded why (Heddle reports OWNER). */
    void end(final ServerPlayer player, final Activity activity, final KnackEndReason reason) {
        // a stale handle's end does nothing, so a reason recorded for it would mislabel a later OWNER end
        if (!activity.running()) return;
        final Key key = new Key(player.getUUID(), activity.key());
        recorded.put(key, reason);
        activity.end();
        recorded.remove(key); // Heddle tells the listener inside end(); whatever it did not take is not kept
    }

    /** The reason Knack recorded for an OWNER end, taken once. */
    Optional<KnackEndReason> takeRecorded(final ServerPlayer player, final String knack) {
        return Optional.ofNullable(recorded.remove(new Key(player.getUUID(), knack)));
    }

    /** Notes that a run's speed holds on the server until this clock time (an end or pause plus the margin). */
    void hold(final ServerPlayer player, final String knack, final long until) {
        holds.put(new Key(player.getUUID(), knack), until);
    }

    /** Drops a hold: a resumed run speeds by its own end again, and death, leaving survival and running out hold nothing. */
    void release(final ServerPlayer player, final String knack) {
        holds.remove(new Key(player.getUUID(), knack));
    }

    /** Forgets a player's notes (logout, server stop). */
    void forget(final UUID player) {
        recorded.keySet().removeIf(k -> k.player().equals(player));
        holds.keySet().removeIf(k -> k.player().equals(player));
    }

    void forgetAll() {
        recorded.clear();
        holds.clear();
    }

    PlayerData<KnackState> stateData() {
        return state.get();
    }
}
