package dev.acemagex.cantrip.world;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.CantripConfig;
import dev.acemagex.cantrip.api.PieceReadEnv;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.data.Nature;
import dev.acemagex.cantrip.engine.Arena;
import dev.acemagex.cantrip.engine.Battle;
import dev.acemagex.cantrip.engine.Combatant;
import dev.acemagex.cantrip.engine.Model;
import dev.acemagex.cantrip.engine.Services;
import dev.acemagex.cantrip.engine.StatDef;
import dev.acemagex.cantrip.piece.Rereader;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.Staves;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.RuleReader;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

/**
 * One level's magic: its battle and what the battle asks of the level (the sketch of 0.4.0, N1). Two levels share nothing, so
 * two fights at one pair of coordinates never hear each other; what a player keeps between levels lies with the player.
 */
public final class World {

    /** One hit of ours the game is dealing: known by its source, the very object, so a hit inside a hit is never mistaken for
     *  the outer one. */
    static final class Dealing {
        final DamageSource source;
        /** What was taken off health and golden hearts together. */
        double dealt;

        Dealing(final DamageSource source) {
            this.source = source;
        }
    }

    final ServerLevel level;
    final Staves staves;
    final Battle battle;
    final WorldArena arena;
    private final StatusMirror mirror;
    private final HeddleRules rules;
    /** How the creatures here answer spells and blows, by their Species. */
    final Behaves behaves = new Behaves(this);
    private final Deque<Dealing> dealing = new ArrayDeque<>();
    private final Map<EntityType<?>, Nature> natures = new HashMap<>();
    /** Whether a heal of Cantrip's own is being given: the battle tells of those itself. */
    boolean healing;
    private long generation;

    World(final ServerLevel level, final Staves staves) {
        this.level = level;
        this.staves = staves;
        this.arena = new WorldArena(this);
        this.rules = new HeddleRules(this);
        this.generation = Cantrip.definitions().generation();
        final Services.Clocks clocks = new Services.Clocks() {
            @Override
            public Services.Clock of(final UUID who) {
                // Any player's who is on the server, not only of this level: a shot may land after its shooter has left.
                final ServerPlayer p = level.getServer().getPlayerList().getPlayer(who);
                return p != null && !(p instanceof FakePlayer) ? () -> HeddleApi.activities().clock(p) : game();
            }

            @Override
            public Services.Clock game() {
                return level::getGameTime;
            }
        };
        this.battle = new Battle(Cantrip.definitions(), CantripConfig::current, clocks, staves, this::loadout, arena, rules, level.getRandom(),
                Services.Policies.DEFAULTS, id -> Cantrip.pieces().get(id), new Rereader(id -> Cantrip.pieces().get(id).orElse(null), READ));
        this.mirror = new StatusMirror(this);
        battle.onStatus(mirror::changed);
        battle.onArea(arena::show);
        battle.onEvent(x -> {
            behaves.heard(x);
            if (x.kind() == Model.EventKind.BREAK) x.target().flatMap(this::living).ifPresent(b -> Shows.broken(level, Aim.middle(b), x.record(), x.fields().element().orElseThrow()));
        });
        battle.onHit(h -> {
            if (h.hit().minion().isEmpty()) struck(h.hit().record().caster(), h.target());
        });
    }

    /** Only of those in this level: a zone or a pool whose caster has gone elsewhere finds no staff, and no context to ask for. */
    private Optional<dev.acemagex.cantrip.engine.Loadout> loadout(final UUID who) {
        return level.getPlayerByUUID(who) == null ? Optional.empty() : staves.loadout(who);
    }

    /** What a piece is read again with when a pair's settings are laid over it: the load has checked every ID already. */
    private static final PieceReadEnv READ = new PieceReadEnv() {
        @Override
        public boolean isStat(final ResourceLocation id) {
            return StatDef.all().containsKey(id);
        }

        @Override
        public boolean isElement(final ResourceLocation id) {
            return Cantrip.definitions().elements().containsKey(id);
        }

        @Override
        public boolean isStatus(final ResourceLocation id) {
            return Cantrip.definitions().statuses().containsKey(id);
        }

        @Override
        public boolean isSpell(final ResourceLocation id) {
            return Cantrip.definitions().spells().containsKey(id);
        }

        @Override
        public RuleReader rules() {
            return HeddleApi.rules();
        }
    };

    public ServerLevel level() {
        return level;
    }

    /** Casts, as one player's press: a bolt of it says so, for the client that drew it at the press to know it by. */
    public <T> T pressed(final int press, final Supplier<T> cast) {
        arena.press = press;
        try {
            return cast.get();
        } finally {
            arena.press = 0;
        }
    }

    public Battle battle() {
        return battle;
    }

    /** The files as they are now; after a reload the battle and what was worked out from them start afresh. */
    void refresh() {
        if (Cantrip.definitions().generation() == generation) return;
        generation = Cantrip.definitions().generation();
        natures.clear();
        battle.definitions(Cantrip.definitions());
        behaves.reread();
        reread = true;
    }

    // ---- what shows a creature's own resistances [contract 2.11] ----

    /** Whether the files have been read again since every creature here was last shown. */
    private boolean reread;
    /** What {@code cantrip:resistance} answers, and of whom: only while a display of theirs is run. */
    private record Showing(UUID who, int value) { }

    private @Nullable Showing showing;
    /** The version of the loadout each player was last shown with; -1 for none. */
    private final Map<UUID, Long> shownWith = new HashMap<>();

    Optional<Integer> showing(final UUID who) {
        return Optional.ofNullable(showing).filter(s -> s.who().equals(who)).map(Showing::value);
    }

    /** Runs the resistance displays that are due for a creature. {@code afresh}: it has come into the level, or the files were
     *  read again. */
    void show(final LivingEntity e, final boolean afresh) {
        final java.util.Collection<Defs.ResistanceDisplay> displays = Cantrip.definitions().resistanceDisplays().values();
        if (displays.isEmpty()) return;
        final LivingCombatant c = of(e);
        final Map<ResourceLocation, Integer> own = new HashMap<>();
        for (final Defs.ResistanceDisplay d : displays) own.put(d.element(), battle.ownResistance(c, d.element()));
        final Keeping k = e.getData(CantripItems.KEEPING.get());
        final List<Shown.Due> due = Shown.due(displays, own::get, k.shown(), afresh, e instanceof ServerPlayer);
        k.shows(Shown.after(displays, own::get));
        for (final Shown.Due d : due) {
            final Showing outer = showing;
            showing = new Showing(e.getUUID(), d.value());
            try {
                rules.outcome(d.display().show(), rules.of(c));
            } finally {
                showing = outer;
            }
        }
    }

    /** Once a tick: everyone here after a reload, and each player whose staff is another than when they were last shown. */
    void showChanged() {
        if (reread) {
            reread = false;
            final List<LivingEntity> all = new java.util.ArrayList<>();
            for (final Entity e : level.getAllEntities()) if (e instanceof LivingEntity x) all.add(x);
            for (final LivingEntity e : all) if (found(e)) show(e, true);
        }
        for (final ServerPlayer p : level.players()) {
            final long version = staves.loadout(p.getUUID()).map(dev.acemagex.cantrip.engine.Loadout::version).orElse(-1L);
            final Long was = shownWith.put(p.getUUID(), version);
            if (was == null || was != version) show(p, false);
        }
    }

    HeddleRules rules() {
        return rules;
    }

    Nature nature(final EntityType<?> type) {
        return natures.computeIfAbsent(type, t -> Cantrip.definitions().nature(EntityType.getKey(t),
                tag -> t.is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE, tag))));
    }

    public Combatant combatant(final LivingEntity e) {
        return of(e);
    }

    /** Whether one more of these could be put down where this player looks: ground, and room for its body. */
    public boolean summonFits(final ServerPlayer owner, final ResourceLocation type) {
        return arena.summonPlace(owner.getUUID(), type, Optional.empty()).isPresent();
    }

    /** Who is within a distance of a point, as the battle finds them. */
    public List<Combatant> combatants(final Vec3 at, final double radius) {
        return arena.near(at, radius);
    }

    /** Whether this very creature is the one the level finds under its ID. */
    boolean found(final LivingEntity e) {
        return level.getEntity(e.getUUID()) == e;
    }

    /** The creature being let go now: the level no longer finds it, and what the battle has is still its. */
    private @Nullable LivingEntity leaving;

    /** Whether what the battle has under this creature's ID is this creature's. */
    boolean holds(final LivingEntity e) {
        return e == leaving || found(e);
    }

    /** It leaves the level, and what the battle has of it goes with it [contract 4]. One that another has replaced under its ID
     *  takes nothing. */
    void leaving(final LivingEntity e) {
        final Entity now = level.getEntity(e.getUUID());
        if (now != null && now != e) return;
        behaves.gone(e.getUUID());
        if (e.isDeadOrDying()) {                                                          // dead things keep nothing, and some remove themselves as they die
            if (battle.inFlight().filter(h -> h.target().equals(e.getUUID())).isEmpty()) battle.gone(e.getUUID());
            return;
        }
        leaving = e;
        try {
            e.getData(CantripItems.KEEPING.get()).leave();
        } finally {
            leaving = null;
        }
    }

    /** What it brought with it goes to the battle, before anything else is asked of it. From here on it has what writes its
     *  state: the game saves only what is there, and a level that stands frozen takes nobody up by itself. */
    void takeUp(final LivingEntity e) {
        if (!found(e)) return;
        final Keeping k = e.getData(CantripItems.KEEPING.get());
        if (!k.holds()) return;
        k.take().ifPresent(x -> battle.takeUp(new LivingCombatant(e, this), x));
        mirror.hold(e);
    }

    LivingCombatant of(final LivingEntity e) {
        takeUp(e);
        return new LivingCombatant(e, this);
    }

    Optional<LivingEntity> living(final UUID id) {
        final Entity e = level.getEntity(id);
        return e instanceof LivingEntity l && !l.isRemoved() ? Optional.of(l) : Optional.empty();
    }

    /** Owners who left this level or died since its last tick. Their summons go in the next one, never while the game is
     *  going through its entities. */
    final java.util.Set<UUID> ownersGone = new java.util.LinkedHashSet<>();

    void dismissOwnerless() {
        for (final UUID o : List.copyOf(ownersGone)) {
            battle.ownerGone(o);
            lastStruck.remove(o);
            if (level.getPlayerByUUID(o) == null) shownWith.remove(o);
        }
        ownersGone.clear();
    }

    private final Map<UUID, UUID> lastStruck = new HashMap<>();

    /** Who a caster or a fighter last struck, which is whom their summons go for. */
    void struck(final UUID by, final UUID target) {
        if (!by.equals(target) && level.getPlayerByUUID(by) != null) lastStruck.put(by, target);
    }

    /** Whom a summon of this owner's fights: the one the owner last struck, else the one who last struck the owner, else the
     *  nearest that is after them. Never one of the owner's own side. */
    Optional<LivingEntity> foeOf(final UUID owner, final double reach) {
        final Optional<LivingEntity> o = living(owner);
        if (o.isEmpty()) return Optional.empty();
        final java.util.function.Predicate<LivingEntity> fair = e -> e.isAlive() && e != o.get() && e.distanceToSqr(o.get()) <= reach * reach
                && !of(e).spared() && battle.summoned(e.getUUID()).filter(s -> s.owner().equals(owner)).isEmpty() && !o.get().isAlliedTo(e)
                && !(e instanceof net.minecraft.world.entity.OwnableEntity t && owner.equals(t.getOwnerUUID()));
        return Optional.ofNullable(lastStruck.get(owner)).flatMap(this::living).filter(fair)
                .or(() -> Optional.ofNullable(o.get().getLastHurtByMob()).filter(fair))
                .or(() -> level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, o.get().getBoundingBox().inflate(reach), m -> m.getTarget() == o.get() && fair.test(m))
                        .stream().min(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(o.get()))).map(m -> (LivingEntity) m));
    }

    /** The level as deliveries see it. */
    public Arena arena() {
        return arena;
    }

    /** A creature as the battle has it, in plain lines ({@code /cantrip target}). */
    public List<String> describe(final LivingEntity e) {
        final LivingCombatant c = of(e);
        final long now = level.getGameTime();
        final List<String> out = new java.util.ArrayList<>();
        final Nature n = battle.natural(c) ? c.nature() : Nature.NONE;
        out.add("Kind " + n.kind().map(ResourceLocation::toString).orElse("none") + ", Types " + (n.types().isEmpty() ? "none" : n.types()) + ", Species " + n.species().map(ResourceLocation::toString).orElse("none")
                + (c.spared() ? ", spared" : ""));
        final StringBuilder r = new StringBuilder("Resistances:");
        for (final ResourceLocation el : Cantrip.definitions().elements().keySet()) {
            final int v = battle.resistanceNow(c, el);
            if (v != 0) r.append(' ').append(el.getPath()).append(' ').append(v);
        }
        out.add(r.length() == 12 ? "Resistances: none" : r.toString());
        out.add("Break: " + battle.meter(c));
        for (final var s : battle.statuses().of(e.getUUID()).values()) {
            final long left = s.stacks().stream().mapToLong(dev.acemagex.cantrip.engine.Statuses.Stack::endsAt).max().orElse(now);
            out.add("Status " + s.status() + " x" + s.stacks().size() + (left == Long.MAX_VALUE ? ", for good" : ", " + (left - now) + " ticks left"));
        }
        if (battle.statuses().wards(e.getUUID()) > 0) out.add("Wards " + battle.statuses().wards(e.getUUID()));
        return out;
    }

    // ---- our hits, as the game deals them ----

    void begin(final Dealing d) {
        dealing.push(d);
    }

    void end() {
        dealing.pop();
    }

    /** The hit of ours this source is, if it is one being dealt now. */
    Optional<Dealing> ours(final DamageSource source) {
        for (final Dealing d : dealing) if (d.source == source) return Optional.of(d);
        return Optional.empty();
    }
}
