package dev.acemagex.heddle.activity;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Activities;
import dev.acemagex.heddle.api.Activity;
import dev.acemagex.heddle.api.ActivityAnchor;
import dev.acemagex.heddle.api.ActivityChange;
import dev.acemagex.heddle.api.ActivityListener;
import dev.acemagex.heddle.api.ActivityRules;
import dev.acemagex.heddle.api.ActivityView;
import dev.acemagex.heddle.api.BeginRequest;
import dev.acemagex.heddle.api.Begun;
import dev.acemagex.heddle.api.EndReason;
import dev.acemagex.heddle.api.Keep;
import dev.acemagex.heddle.api.PlayerData;
import dev.acemagex.heddle.api.Worker;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Heddle's {@link Activities} (suite/heddle/docs/activities.md): the registered kinds, each online player's
 * {@link ActivitySet}, the saved and synced running set ({@code heddle:activities}, a {@link PlayerData}) and the
 * player's clock ({@code heddle:player_clock}). The game's events reach it through the {@code on*} methods, which
 * Heddle's entry wires. Server thread. Internal.
 */
public final class ActivitiesImpl implements Activities {

    private static final Logger LOG = LogUtils.getLogger();

    private final Map<ResourceLocation, ActivitySet.Kind> kinds = new LinkedHashMap<>();
    private volatile boolean fixed;
    private final Map<UUID, ActivitySet> sets = new HashMap<>();
    /** The player object each kept set was made for: a login keeps a set made for itself and drops one from before. */
    private final Map<UUID, ServerPlayer> owners = new HashMap<>();
    /** Players whose game mode changed (to anything: a later listener may still change it), checked at their next tick. */
    private final java.util.Set<UUID> modeChecks = new java.util.HashSet<>();
    private final PlayerData<ActivityEntry.Entries> state;
    private final Supplier<AttachmentType<PlayerClock.State>> clock;
    private final BooleanSupplier allowFakePlayers;

    public ActivitiesImpl(final DeferredRegister<AttachmentType<?>> attachments, final BooleanSupplier allowFakePlayers) {
        this.state = PlayerData.builder(ActivityEntry.Entries.CODEC, ByteBufCodecs.fromCodec(ActivityEntry.Entries.CODEC), () -> ActivityEntry.Entries.EMPTY)
                .format(1).keepOnDeath().register(attachments, "activities");
        this.clock = attachments.register("player_clock", PlayerClock::type);
        this.allowFakePlayers = Objects.requireNonNull(allowFakePlayers, "allowFakePlayers");
    }

    /** RegisterHeddleEvent.activityKind. A second kind under one ID throws. */
    public synchronized void registerKind(final ResourceLocation id, final ActivityRules rules, final ActivityListener listener) {
        if (fixed) throw new IllegalStateException("Heddle: activity kinds are fixed after RegisterHeddleEvent (" + id + ")");
        if (kinds.putIfAbsent(id, new ActivitySet.Kind(id, rules, listener)) != null) throw new IllegalStateException("Heddle: a second activity kind " + id);
    }

    /** Heddle's own observer (the timed input service), told before every owner's listener. */
    private volatile ActivityObserver observer;

    public void setObserver(final ActivityObserver observer) {
        this.observer = observer;
    }

    /** A registered kind's rules. */
    public Optional<ActivityRules> rulesOf(final ResourceLocation kind) {
        final ActivitySet.Kind k = kinds.get(kind);
        return k == null ? Optional.empty() : Optional.of(k.rules());
    }

    /** The timed input saved with a running activity, if any (server thread). */
    public Optional<net.minecraft.nbt.CompoundTag> timedOf(final Activity activity) {
        return activity instanceof Handle h && h.live.running() ? h.live.timed() : Optional.empty();
    }

    /** Saves a timed input's spec with a running activity, or clears it (server thread). */
    public void setTimed(final ServerPlayer player, final Activity activity, final Optional<net.minecraft.nbt.CompoundTag> spec) {
        if (!(activity instanceof Handle h) || !h.live.running()) return;
        h.live.setTimed(spec);
        final ActivitySet set = sets.get(player.getUUID());
        if (set != null) save(player, set);
    }

    public synchronized void fix() {
        fixed = true;
    }

    public int kindCount() {
        return kinds.size();
    }

    @Nullable
    private ActivitySet.Kind kind(final ResourceLocation id) {
        return kinds.get(id);
    }

    // ---------- the service ----------

    @Override
    public Begun begin(final ServerPlayer player, final BeginRequest request) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(request, "request");
        serverThread(player);
        // a machine's stand-in first, whatever the kind (so the refusal is the same with or without the test kinds)
        if (ignored(player)) return refused("heddle.activity.fake_player");
        final ActivitySet.Kind kind = kind(request.kind());
        if (kind == null) return refused("heddle.activity.unknown_kind", request.kind().toString());
        if (kind.rules().survivalOnly() && player.gameMode.getGameModeForPlayer() != GameType.SURVIVAL) return refused("heddle.activity.not_survival");
        final ActivitySet set = set(player);
        final ActivitySet.Begin b = set.begin(kind, request.key(), request.anchor(), request.endsAt(), request.idleTicks(), request.maxDistance(), clock(player));
        switch (b.status()) {
            case ALREADY_RUNNING -> {
                return new Begun.AlreadyRunning(handle(player, b.activity()));
            }
            case REFUSED_ONE_AT_A_TIME -> {
                return new Begun.Refused(Component.translatable("heddle.activity.one_at_a_time", b.blocking().key), Optional.of(view(b.blocking())));
            }
            case REFUSED_CLAIMED -> {
                return new Begun.Refused(Component.translatable("heddle.activity.claimed", b.blocking().kind.id().toString()), Optional.of(view(b.blocking())));
            }
            default -> {
                final Activity started = handle(player, b.activity());
                final List<Activity> paused = new ArrayList<>();
                final List<Activity> ended = new ArrayList<>();
                for (final ActivitySet.Event e : b.events()) {
                    if (e.by() == b.activity() && e.type() == ActivitySet.Type.PAUSED) paused.add(handle(player, e.activity()));
                    if (e.by() == b.activity() && e.type() == ActivitySet.Type.ENDED) ended.add(handle(player, e.activity()));
                }
                save(player, set);
                tell(player, b.events());
                return new Begun.Started(started, paused, ended);
            }
        }
    }

    @Override
    public Optional<Activity> get(final ServerPlayer player, final ResourceLocation kind, final String key) {
        serverThread(player);
        // a set already kept for this player answers, even in the moment of a respawn when the player list does not yet
        // hold the new player object; tracked() decides only whether a new set is made
        // A machine's stand-in player is refused first: it may carry a real player's UUID (Create's DeployerFakePlayer
        // answers its placer's), and must never see or rebind that player's activities.
        if (ignored(player)) return Optional.empty();
        if (!sets.containsKey(player.getUUID()) && !tracked(player)) return Optional.empty();
        return set(player).find(kind, key).map(a -> handle(player, a));
    }

    @Override
    public List<ActivityView> list(final Player player) {
        final List<ActivityView> out = new ArrayList<>();
        for (final ActivityEntry e : state.get(player).entries()) out.add(new ActivityView(e.kind(), e.key(), e.paused(), e.begun(), e.ends(), e.anchor()));
        return out;
    }

    @Override
    public long clock(final Player player) {
        return player.getData(clock.get()).now();
    }

    // ---------- the game's events ----------

    /**
     * PlayerLoggedInEvent: a set left over from an earlier login (made for another player object) is dropped and the set
     * is made again from the save; one already made in this login (by a listener of EntityJoinLevelEvent or of this
     * event, which can run before Heddle's) is kept as it is.
     */
    public void onLogin(final ServerPlayer player) {
        if (owners.get(player.getUUID()) != player) {
            final ActivitySet stale = sets.remove(player.getUUID());
            if (stale != null) stale.drop();
        }
        set(player);
    }

    /**
     * PlayerLoggedOutEvent, at the lowest priority, before the player is saved: kinds that end on logout end; the rest
     * stay saved, and their handles answer running() false from now on (they come back at login with new handles, through
     * restored).
     */
    public void onLogout(final ServerPlayer player) {
        endWhere(player, a -> a.kind.rules().onLogout() == Keep.END, EndReason.LOGOUT);
        final ActivitySet set = sets.remove(player.getUUID());
        owners.remove(player.getUUID());
        modeChecks.remove(player.getUUID());
        if (set != null) set.drop();
    }

    /** LivingDeathEvent, at the lowest priority and not cancelled: kinds that end on death end; the rest are copied. */
    public void onDeath(final ServerPlayer player) {
        if (ignored(player)) return;
        endWhere(player, a -> a.kind.rules().onDeath() == Keep.END, EndReason.DEATH);
    }

    /** PlayerChangedDimensionEvent. */
    public void onChangeDimension(final ServerPlayer player) {
        if (ignored(player)) return;
        endWhere(player, a -> a.kind.rules().onChangeDimension() == Keep.END, EndReason.CHANGE_DIMENSION);
    }

    /**
     * PlayerChangeGameModeEvent: posted before the change, and a later listener may still cancel it, so the player's
     * actual mode is checked at their next tick, when survival-only kinds end if it is not survival.
     */
    public void onGameMode(final ServerPlayer player, final GameType next) {
        if (ignored(player)) return;
        modeChecks.add(player.getUUID());          // whatever the new mode: a later listener may still change it
    }

    /** OnDatapackSyncEvent with no player: a /reload. */
    public void onReload(final MinecraftServer server) {
        for (final ServerPlayer p : server.getPlayerList().getPlayers()) endWhere(p, a -> a.kind.rules().onReload() == Keep.END, EndReason.RELOAD);
    }

    /** PlayerTickEvent.Post on the server: end times each tick; idle and distance once a second. */
    public void onTick(final ServerPlayer player) {
        if (ignored(player)) return;
        final ActivitySet set = sets.get(player.getUUID());
        final boolean modeCheck = modeChecks.remove(player.getUUID());
        if (set == null || set.live().isEmpty()) return;
        final long now = clock(player);
        final List<ActivitySet.Event> events = set.tick(now, modeCheck || player.tickCount % 20 == 0, inSurvival(player), anchor -> distance(player, anchor));
        if (!events.isEmpty()) {
            save(player, set);
            tell(player, events);
        }
    }

    /** ServerStoppedEvent. */
    public void onServerStopped() {
        sets.clear();
        owners.clear();
        modeChecks.clear();
    }

    private static double distance(final ServerPlayer player, final ActivityAnchor anchor) {
        return distance(player.position(), player.level().dimension(), anchor, uuid -> {
            final net.minecraft.world.entity.Entity e = player.serverLevel().getEntity(uuid);
            return e == null ? null : e.position();
        });
    }

    /**
     * The arbiter's distance from a point to an anchor (0.9.0): NaN in another dimension, or for an entity anchor whose
     * entity is not in the player's level (entityAt answers null); to the entity's position; to an area's box (its
     * blocks, both corners included: 0 inside); else to the block's centre. Package-private for tests.
     */
    static double distance(final Vec3 at, final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension, final ActivityAnchor anchor,
            final java.util.function.Function<java.util.UUID, Vec3> entityAt) {
        if (anchor.entity().isPresent()) {
            final Vec3 e = entityAt.apply(anchor.entity().get());
            return e == null ? Double.NaN : at.distanceTo(e);
        }
        if (!dimension.equals(anchor.dimension())) return Double.NaN;
        if (anchor.area().isPresent()) {
            final net.minecraft.world.level.levelgen.structure.BoundingBox b = anchor.area().get();
            final double dx = Math.max(Math.max(b.minX() - at.x, 0), at.x - (b.maxX() + 1));
            final double dy = Math.max(Math.max(b.minY() - at.y, 0), at.y - (b.maxY() + 1));
            final double dz = Math.max(Math.max(b.minZ() - at.z, 0), at.z - (b.maxZ() + 1));
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
        return at.distanceTo(Vec3.atCenterOf(anchor.pos()));
    }

    // ---------- inside ----------

    /**
     * Whether the arbiter keeps a set for this player: a player in the server's list (not one gone, or still arriving),
     * a {@link Worker}, and never any other stand-in player unless the test switch says so.
     */
    private boolean tracked(final ServerPlayer player) {
        if (player instanceof FakePlayer) return !ignored(player);     // never in the player list
        final MinecraftServer server = player.getServer();
        return server != null && server.getPlayerList().getPlayer(player.getUUID()) == player;
    }

    /**
     * A stand-in player that is no {@link Worker}, with the test switch off: it never acts on a set. It may carry a real player's UUID
     * (Create's deployer carries its placer's), and its tick, death or travel must never touch that player's set.
     */
    private boolean ignored(final ServerPlayer player) {
        return player instanceof FakePlayer && !(player instanceof Worker) && !allowFakePlayers.getAsBoolean();
    }

    @Override
    public void dismiss(final Worker worker) {
        serverThread(worker);
        onLogout(worker);
    }

    private static boolean inSurvival(final ServerPlayer player) {
        return player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL;
    }

    private ActivitySet set(final ServerPlayer player) {
        final ActivitySet have = sets.get(player.getUUID());
        if (have != null) return have;
        final long now = clock(player);
        final ActivitySet made = ActivitySet.restore(state.get(player).entries(), this::kind, now,
                gone -> LOG.warn("Heddle: {} had a running activity of kind {}, which is no longer registered; it is dropped", player.getGameProfile().getName(), gone.kind()));
        if (!tracked(player)) return made;                     // looked at, never kept: nothing is written or told
        sets.put(player.getUUID(), made);
        owners.put(player.getUUID(), player);
        // After a crash the save may hold activities whose kind ends on logout (no logout was seen): end them first.
        // The game sets a login's game mode with no event (ServerPlayer.loadGameTypes), so survival-only kinds are
        // checked here too. Then whatever nothing conflicts with any more resumes (a pauser whose kind is gone).
        final List<ActivitySet.Event> changed = new ArrayList<>(made.endWhere(a -> a.kind.rules().onLogout() == Keep.END, EndReason.LOGOUT, now));
        if (!inSurvival(player)) changed.addAll(made.endWhere(a -> a.kind.rules().survivalOnly(), EndReason.GAME_MODE, now));
        changed.addAll(made.settle(now));
        final Map<ActivitySet.Live, Long> stamps = new HashMap<>();
        for (final ActivitySet.Live a : made.live()) stamps.put(a, a.changes());
        save(player, made);
        // the ends first (those activities are not restored), then restored for each kept one, then its resumes, so an
        // owner that sets up its state in restored sees restored before resumed
        tell(player, changed.stream().filter(e -> e.type() == ActivitySet.Type.ENDED).toList());
        for (final ActivitySet.Live a : made.live()) {
            final Activity h = handle(player, a);
            final ActivityObserver o = observer;
            if (o != null) observe(() -> o.restored(player, h, a.timed()));
            call(a.kind, l -> l.restored(new ActivityChange(player, h, Optional.empty(), Optional.empty())));
        }
        // only resumes of activities nothing has changed since (a restored listener may pause, resume or end one meanwhile)
        tell(player, changed.stream().filter(e -> e.type() == ActivitySet.Type.RESUMED && e.activity().running()
                && stamps.get(e.activity()) != null && stamps.get(e.activity()) == e.activity().changes()).toList());
        return made;
    }

    private void endWhere(final ServerPlayer player, final Predicate<ActivitySet.Live> which, final EndReason reason) {
        final ActivitySet set = sets.get(player.getUUID());
        if (set == null) return;
        final List<ActivitySet.Event> events = set.endWhere(which, reason, clock(player));
        if (events.isEmpty()) return;
        save(player, set);
        tell(player, events);
    }

    void end(final UUID player, final ActivitySet.Live a, final EndReason reason, @Nullable final String note) {
        final ActivitySet set = sets.get(player);
        final ServerPlayer p = a.handle instanceof Handle h ? h.player() : null;
        if (set == null || p == null) return;
        final List<ActivitySet.Event> events = set.end(a, reason, note, clock(p));
        if (events.isEmpty()) return;
        save(p, set);
        tell(p, events);
    }

    private void save(final ServerPlayer player, final ActivitySet set) {
        state.set(player, set.entries());
    }

    private void tell(final ServerPlayer player, final List<ActivitySet.Event> events) {
        for (final ActivitySet.Event e : events) {
            if (!e.stands()) continue;                         // overtaken by what an owner did when told of an earlier one
            final Activity a = handle(player, e.activity());
            final Optional<Activity> by = e.by() == null ? Optional.empty() : Optional.of(handle(player, e.by()));
            final ActivityChange change = new ActivityChange(player, a, by, Optional.ofNullable(e.reason()), Optional.ofNullable(e.note()));
            final ActivityObserver o = observer;
            if (o != null) {
                switch (e.type()) {
                    case PAUSED -> observe(() -> o.paused(player, a));
                    case RESUMED -> observe(() -> o.resumed(player, a));
                    case ENDED -> observe(() -> o.ended(player, a, e.reason()));
                }
            }
            switch (e.type()) {
                case PAUSED -> call(e.activity().kind, l -> l.paused(change));
                case RESUMED -> call(e.activity().kind, l -> l.resumed(change));
                case ENDED -> call(e.activity().kind, l -> l.ended(change));
            }
        }
    }

    private static void observe(final Runnable r) {
        try {
            r.run();
        } catch (final RuntimeException e) {
            LOG.error("Heddle: the timed input service failed on an activity change", e);
        }
    }

    private static void call(final ActivitySet.Kind kind, final java.util.function.Consumer<ActivityListener> what) {
        try {
            what.accept(kind.listener());
        } catch (final RuntimeException e) {
            LOG.error("Heddle: the listener of activity kind {} failed", kind.id(), e);
        }
    }

    private Activity handle(final ServerPlayer player, final ActivitySet.Live a) {
        if (a.handle instanceof Handle h) {
            h.player = player;
            return h;
        }
        final Handle h = new Handle(this, player, a);
        a.handle = h;
        return h;
    }

    private static ActivityView view(final ActivitySet.Live a) {
        return new ActivityView(a.kind.id(), a.key, a.paused(), a.begun, a.ends, a.anchor);
    }

    private static Begun refused(final String key, final Object... args) {
        return new Begun.Refused(Component.translatable(key, args), Optional.empty());
    }

    private static void serverThread(final ServerPlayer player) {
        final MinecraftServer server = player.getServer();
        if (server == null || !server.isSameThread()) throw new IllegalStateException("Heddle: Activities is called on the server thread only");
    }

    /** An Activity handle: the live entry and the player it belongs to now (a respawn makes a new player object). */
    private static final class Handle implements Activity {
        private final ActivitiesImpl owner;
        private final ActivitySet.Live live;
        private final UUID uuid;
        private ServerPlayer player;

        Handle(final ActivitiesImpl owner, final ServerPlayer player, final ActivitySet.Live live) {
            this.owner = owner;
            this.player = player;
            this.uuid = player.getUUID();
            this.live = live;
        }

        ServerPlayer player() {
            final ServerPlayer now = player.getServer() == null ? null : player.getServer().getPlayerList().getPlayer(uuid);
            if (now != null) player = now;
            return player;
        }

        @Override
        public ResourceLocation kind() {
            return live.kind.id();
        }

        @Override
        public String key() {
            return live.key;
        }

        @Override
        public boolean paused() {
            return live.paused();
        }

        @Override
        public long begunAt() {
            return live.begun;
        }

        @Override
        public OptionalLong endsAt() {
            return live.ends;
        }

        @Override
        public Optional<ActivityAnchor> anchor() {
            return live.anchor;
        }

        @Override
        public boolean running() {
            return live.running();
        }

        @Override
        public void touch() {
            if (live.running()) live.touch(owner.clock(player()));
        }

        @Override
        public void end() {
            if (live.running()) owner.end(uuid, live, EndReason.OWNER, null);
        }

        @Override
        public void end(final String note) {
            Objects.requireNonNull(note, "note");
            if (live.running()) owner.end(uuid, live, EndReason.OWNER, note);
        }

        @Override
        public String toString() {
            return "Activity[" + live + "]";
        }
    }
}
