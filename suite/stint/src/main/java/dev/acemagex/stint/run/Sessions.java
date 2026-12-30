package dev.acemagex.stint.run;

import dev.acemagex.heddle.api.Activity;
import dev.acemagex.heddle.api.ActivityAnchor;
import dev.acemagex.heddle.api.ActivityChange;
import dev.acemagex.heddle.api.ActivityListener;
import dev.acemagex.heddle.api.ActivityRules;
import dev.acemagex.heddle.api.BeginRequest;
import dev.acemagex.heddle.api.Begun;
import dev.acemagex.heddle.api.Claims;
import dev.acemagex.heddle.api.GameCauses;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Keep;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.TouchOrigin;
import dev.acemagex.heddle.api.TouchQuery;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.heddle.api.WhenOutranked;
import dev.acemagex.stint.data.Defs.SessionDef;
import dev.acemagex.stint.data.Defs.TargetFile;
import dev.acemagex.stint.record.Rec;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The session: one player working one act-driven target, or a party of them one live session (Stint 0.9.0), each with a
 * Heddle activity of their own, of the kind {@code stint:session} (a live session's: {@code stint:live}) at priority 20
 * (the band for a stint's session), claiming attack, use and, for an act-driven one, the beat ({@link Claims}), anchored around
 * the target; and Stint's touch guard, which keeps another player's hands off a held target and the members of every
 * record (docs/architecture.md). Holders are never saved. Server thread only.
 */
public final class Sessions {

    public static final ResourceLocation KIND = ResourceLocation.fromNamespaceAndPath("stint", "session");
    /** 0.9.0: a live session's holder: no idle time-out (watching plants grow is no reason to lose one's place). */
    public static final ResourceLocation LIVE = ResourceLocation.fromNamespaceAndPath("stint", "live");
    public static final ResourceLocation GUARD = ResourceLocation.fromNamespaceAndPath("stint", "records");
    /** Starting values (the sketch's open point 2): a session idle this long, or this far from its target, ends. */
    public static final int IDLE_TICKS = 1200;
    public static final double MAX_DISTANCE = 8;

    private final Engine engine;

    /**
     * identity key -> its holders (one, or a live session's party), kept as the player objects: a holder is found by its
     * session, never by a lookup in the server's player list, which a machine's stand-in is not in (and a holder that logs
     * out or dies has its session ended by Heddle, which removes it here).
     */
    private final Map<String, Holders<ServerPlayer>> holders = new HashMap<>();

    Sessions(final Engine engine) {
        this.engine = engine;

    }

    /**
     * The session's rules: band 20, claiming attack, the beat and (0.3.1) the held use button, {@code heddle:use}, so a
     * stint begun beneath a spell's channel ends the channel (Heddle's activities.md, "The use button, held").
     */
    public static ActivityRules rules() {
        return ActivityRules.builder()
                .priority(20).claims(Set.of(Claims.ATTACK, Claims.BEAT, Claims.USE)).whenOutranked(WhenOutranked.END)
                .onDeath(Keep.END).onLogout(Keep.END).onChangeDimension(Keep.END).onReload(Keep.KEEP)
                .survivalOnly().idleTicks(IDLE_TICKS).maxDistance(MAX_DISTANCE)
                .build();
    }

    /** 0.9.0: a live session's: the same band, attack and use (no beat), no idle time-out, the same distance from the zone's box. */
    public static ActivityRules liveRules() {
        return ActivityRules.builder()
                .priority(20).claims(Set.of(Claims.ATTACK, Claims.USE)).whenOutranked(WhenOutranked.END)
                .onDeath(Keep.END).onLogout(Keep.END).onChangeDimension(Keep.END).onReload(Keep.KEEP)
                .survivalOnly().maxDistance(MAX_DISTANCE)
                .build();
    }

    /** The activity listener Stint registers with its kinds: a session that ends lets its holder go and tells the steps. */
    public static ActivityListener listener(final java.util.function.Supplier<Engine> engine) {
        return new ActivityListener() {
            @Override
            public void ended(final ActivityChange change) {
                final Engine e = engine.get();
                if (e != null) e.sessions().ended(change.player(), change.activity(), change.reason());
            }
        };
    }

    private Optional<Holders<ServerPlayer>> of(final String key) {
        return Optional.ofNullable(holders.get(key));
    }

    /** A player's session on a record, of either kind. */
    public static Optional<Activity> activity(final ServerPlayer p, final String key) {
        return HeddleApi.activities().get(p, KIND, key).or(() -> HeddleApi.activities().get(p, LIVE, key));
    }

    public Set<UUID> holders(final Rec r) {
        return of(r.identity().asKey()).<Set<UUID>>map(h -> new java.util.LinkedHashSet<>(h.ids())).orElse(Set.of());
    }

    /** The holders whose session still runs, in the order they joined. */
    public Set<ServerPlayer> online(final Rec r) {
        final String key = r.identity().asKey();
        final Set<ServerPlayer> out = new java.util.LinkedHashSet<>();
        of(key).ifPresent(h -> {
            for (final ServerPlayer p : h.players()) if (activity(p, key).isPresent()) out.add(p);
        });
        return out;
    }

    /** 0.24.0: each player at work on something. */
    void each(final java.util.function.Consumer<ServerPlayer> with) {
        holders.values().forEach(h -> h.players().forEach(with));
    }

    public boolean holds(final ServerPlayer p, final Rec r) {
        return of(r.identity().asKey()).map(h -> h.has(p.getUUID())).orElse(false);
    }

    /** Takes the session on {@code r} for {@code p}: empty when taken (or already held by them), else why not. */
    Optional<Component> claim(final ServerPlayer p, final Rec r) {
        final String key = r.identity().asKey();
        final boolean mine = holds(p, r);
        final int cap = engine.lives().cap(r);
        final Holders<ServerPlayer> all = holders.computeIfAbsent(key, k -> new Holders<>());
        if (!all.room(p.getUUID(), cap, h -> activity(h, key).isPresent())) {
            return Optional.of(cap == 1 ? Component.translatable("stint.session.held", all.first().orElseThrow().getDisplayName())
                    : Component.translatable("stint.session.full", all.size(), cap));
        }
        if (all.isEmpty()) holders.remove(key);
        // a player works one target at a time: touching another leaves the first (leaving loses nothing)
        for (final String at : java.util.List.copyOf(holders.keySet())) {
            if (!at.equals(key) && of(at).map(h -> h.has(p.getUUID())).orElse(false)) activity(p, at).ifPresent(Activity::end);
        }
        final Optional<Component> refused = start(p, r, engine.lives().playing(r) ? LIVE : KIND);
        if (refused.isPresent()) return refused;
        holders.computeIfAbsent(key, k -> new Holders<>()).put(p.getUUID(), p);
        if (!mine) engine.listenerHolders(r);
        return Optional.empty();
    }

    /** Begins (or touches) a player's activity on a record; why not, when Heddle refuses it. */
    private Optional<Component> start(final ServerPlayer p, final Rec r, final ResourceLocation kind) {
        // one they hold already stays whichever kind it is: a live session resolved and waiting to be finished is no longer
        // played, and Heddle would refuse its holder a second of the same band
        final Optional<Activity> runs = activity(p, r.identity().asKey());
        if (runs.isPresent()) {
            runs.get().touch();
            return Optional.empty();
        }
        final Optional<ActivityAnchor> anchor = anchor(r);
        final Begun b = HeddleApi.activities().begin(p, request(kind, r.identity().asKey(), anchor, engine.data().target(r.file).map(TargetFile::session).orElse(SessionDef.DEFAULT)));
        if (b instanceof Begun.Refused no) return Optional.of(no.reason());
        if (b instanceof Begun.Started s) s.activity().touch();
        if (b instanceof Begun.AlreadyRunning a) a.activity().touch();
        return Optional.empty();
    }

    /** 0.14.0: a session with its target's own idle time and distance where the file sets them. A live session has no idle time. */
    static BeginRequest request(final ResourceLocation kind, final String key, final Optional<ActivityAnchor> anchor, final SessionDef own) {
        BeginRequest req = BeginRequest.of(kind, key);
        if (anchor.isPresent()) req = req.anchor(anchor.get());
        if (own.idleTicks().isPresent() && !kind.equals(LIVE)) req = req.idleTicks(own.idleTicks().getAsInt());
        if (own.maxDistance().isPresent()) req = req.maxDistance(own.maxDistance().getAsDouble());
        return req;
    }

    /**
     * 0.9.0: the live step began: each holder's session becomes a live one. They are out of the set meanwhile, so nothing
     * hears them leave; the old one ends first, since Heddle refuses a second of the same band sharing a claim.
     */
    void toLive(final Rec r) {
        final String key = r.identity().asKey();
        final Holders<ServerPlayer> was = holders.remove(key);
        if (was == null) return;
        for (final ServerPlayer p : was.players()) {
            HeddleApi.activities().get(p, KIND, key).ifPresent(Activity::end);
            final Optional<Component> refused = start(p, r, LIVE);
            if (refused.isEmpty()) holders.computeIfAbsent(key, k -> new Holders<>()).put(p.getUUID(), p);
            else Engine.LOG.warn("Stint: {} could not hold the live session on {}: {}", p.getScoreboardName(), key, refused.get().getString());
        }
    }

    void touch(final ServerPlayer p, final Rec r) {
        activity(p, r.identity().asKey()).ifPresent(Activity::touch);
    }

    /** 0.25.0: one holder lets go; the record stays as it is. */
    public void leave(final ServerPlayer p, final Rec r) {
        if (holds(p, r)) activity(p, r.identity().asKey()).ifPresent(Activity::end);
    }

    /** The record ended: every holder's activity ends, and nobody holds it. */
    void release(final Rec r) {
        final String key = r.identity().asKey();
        final Holders<ServerPlayer> all = holders.remove(key);
        if (all != null) for (final ServerPlayer h : all.players()) activity(h, key).ifPresent(Activity::end);
    }

    /** Heddle ended a session (left, idle, too far, death, logout, travel, game mode, an owner's end). */
    void ended(final ServerPlayer p, final Activity a, final Optional<dev.acemagex.heddle.api.EndReason> why) {
        final Holders<ServerPlayer> all = holders.get(a.key());
        if (all == null || !all.remove(p.getUUID())) return;
        final boolean last = all.isEmpty();
        if (last) holders.remove(a.key());
        engine.recordByKey(a.key()).ifPresent(r -> {
            if (!engine.lives().playing(r)) {
                engine.left(r, p);
                if (engine.alive(r)) engine.listenerHolders(r);
                return;
            }
            engine.listenerHolders(r);
            // 0.9.0: the others play on; a step hears "left" only when nobody holds the target any more. Told once the
            // mechanic's own call is over, when it is what ended the session (a holder killed on its tick)
            engine.lives().afterCalls(r, () -> {
                engine.lives().holder(r, p, dev.acemagex.stint.api.HolderChange.LEFT, why);
                if (last && engine.alive(r) && holders(r).isEmpty()) engine.left(r, p);
            });
        });
    }

    private Optional<ActivityAnchor> anchor(final Rec r) {
        return switch (r.identity().id()) {
            case TargetId.OfEntity e -> HeddleApi.targets().entity(engine.server(), e.uuid()).map(ActivityAnchor::following);
            case TargetId.Zone z -> Optional.of(ActivityAnchor.around(r.identity().dimension().orElseThrow(),
                    BoundingBox.fromCorners(z.corner(), z.corner().offset(z.size().getX() - 1, z.size().getY() - 1, z.size().getZ() - 1))));
            case TargetId.AtBlock b -> {
                BoundingBox box = new BoundingBox(b.pos());
                for (final BlockPos m : r.target.members()) box = box.encapsulate(m);
                yield Optional.of(ActivityAnchor.around(r.identity().dimension().orElseThrow(), box));
            }
        };
    }

    /**
     * Stint's touch guard. At a member of a block record (any state): a game break by a player is refused unless the
     * player is in creative (the author's C20: "A player in creative mode may break a vein block by hand."), an
     * explosion is refused, and a suite break other than Stint's own harvest is refused; a workpiece whose stint was reset
     * is open to all three, and one nobody is at to a player (0.14.0); a station ({@link Engine#station}) is open to the
     * player at it, and to any player once nobody is (0.14.0). At a held record's member,
     * another player's interaction is refused. Everything else passes (a zone is watched, not defended).
     */
    public Verdict guard(final TouchQuery q) {
        final Optional<Rec> r = engine.file().at(q.level().dimension(), q.pos());
        if (r.isEmpty() || !(r.get().identity().id() instanceof TargetId.AtBlock)) return Verdict.yes();
        final Optional<ServerPlayer> player = q.actor() instanceof TouchActor.Player tp ? Optional.of(tp.player()) : Optional.empty();
        final TouchKind kind = q.kind();
        if (kind == TouchKind.BREAK) {
            if (q.origin() == TouchOrigin.SUITE && q.asker().equals(Engine.HARVEST)) return Verdict.yes();
            // 0.7.0: a carving's own chip at block resolution, by the record's holder (the analyst's check, 7a)
            if (q.origin() == TouchOrigin.SUITE && q.asker().equals(dev.acemagex.stint.step.CarveStep.BREAK_CAUSE) && player.isPresent()
                    && holds(player.get(), r.get())) {
                return Verdict.yes();
            }
            // 0.23.0: what a stint without a harvest pays with may be its target, whoever's outcome takes it, for the player paid; a blast takes none
            if (player.isPresent() && !q.asker().equals(GameCauses.EXPLOSION) && engine.mayTakeAsPay(r.get(), player.get())) return Verdict.yes();
            if (player.isPresent() && player.get().isCreative() && q.origin() == TouchOrigin.GAME && q.asker().equals(GameCauses.BREAK)) {
                engine.recheckAt(q.level(), q.pos());
                return Verdict.yes();
            }
            // 0.14.0: a reset leaves a vein as shut as before, but a workpiece with no stint under way is its owner's to break or take
            if (!engine.underWay(q.level(), q.pos()) && dev.acemagex.stint.work.Workpiece.is(q.level().getBlockState(q.pos()))) {
                engine.recheckAt(q.level(), q.pos());
                return Verdict.yes();
            }
            // ... and one in work gives itself back as it stands, so a player may break it once nobody is at it, or lift it
            if (player.isPresent() && q.asker().equals(GameCauses.BREAK) && engine.mayBreakPiece(r.get(), q.level(), q.pos())) {
                engine.recheckAt(q.level(), q.pos());
                return Verdict.yes();
            }
            // ... and a station is broken by hand by whoever is at it, or by anyone once nobody is; what was laid in lies there
            final boolean free = player.isPresent() && (holders(r.get()).isEmpty() || holds(player.get(), r.get()));
            if (free && q.asker().equals(GameCauses.BREAK) && engine.station(r.get()) && !dev.acemagex.stint.work.Workpiece.is(q.level().getBlockState(q.pos()))) {
                engine.recheckAt(q.level(), q.pos());
                return Verdict.yes();
            }
            return Verdict.no(Component.translatable("stint.guard.member"));
        }
        if (kind == TouchKind.PLACE) return Verdict.yes();
        if (player.isPresent() && !holders(r.get()).isEmpty() && !holds(player.get(), r.get())) {
            return Verdict.no(Component.translatable("stint.guard.held"));
        }
        return Verdict.yes();
    }
}
