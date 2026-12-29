package dev.acemagex.cantrip.engine;

import dev.acemagex.cantrip.api.AimRule;
import dev.acemagex.cantrip.api.ChargeSelector;
import dev.acemagex.cantrip.api.EffectPiece;
import dev.acemagex.cantrip.api.Who;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.RuleContext;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Cantrip's engine, one per server (sketch 2 and 5): the cast path, the damage function's steps in order, events and
 * triggers with depth, budgets and per-caster queues, statuses, zones and pools, summons, recharge. Everything the world answers
 * comes through the injected {@link Arena}, {@link Combatant}s, clocks, stores and {@link RuleHost}; nothing here names
 * the game's entities, so the whole engine runs in plain tests.
 *
 * <p>Not thread-safe: the server thread only.
 */
public final class Battle {

    public enum CastResult { CAST, NO_SPELL, NO_CHARGE, COOLDOWN, RECOVERY, SILENCED, DEAD, NOT_ALLOWED, TOO_SMALL }

    public enum SummonLoss { KILLED, EXPIRED, DISMISSED }

    /** What a landed hit reports to listeners (the tests' instruments, the core's effects). {@code resisted} is what it
     *  would land with no percentage on it, {@code landed} what was handed to the game. */
    public record HitReport(Hit hit, UUID target, int raw, int resisted, int landed, double dealt, boolean died) { }

    /** One hit through the damage function: its piece key is the engine's own (sketch 6.2 step 2). {@code minion}: the
     *  summon whose own attack it is, which the per-tick limit counts apart from its owner's spells. */
    public record Hit(UUID target, int amount, ResourceLocation element, CastRecord record, String key, long window,
            Optional<Vec3> impact, boolean hitsCaster, Optional<ResolvedSpell> spell, Optional<UUID> minion, Push push) { }

    /** The push a hit gives if it lands: its strength (below 0, a pull) and the point it is measured from. */
    public record Push(double strength, Optional<Vec3> from) {
        public static final Push NONE = new Push(0, Optional.empty());
    }

    /** A status on a combatant as it now stands: its stacks (0: it ended) and the ticks its longest one has left (empty: it is
     *  permanent, or ended). Clarity too, which fires no event. The core mirrors effects and holds bearers by it. */
    public record StatusChange(UUID who, ResourceLocation status, int stacks, OptionalInt ticksLeft) { }

    /** A zone or a pool laid down: the engine pulses it, the core shows it. */
    public record AreaMade(AreaKind kind, CastRecord record, Vec3 point, double radius, int duration, int pulse, Optional<ResolvedSpell> spell) { }

    /** A triggered action admitted to the queue: the record of the event that set it off, its own, the curio source it is
     *  one's, if it is, whether it is a staff's break effect, and what it acts on, if anything. */
    public record Admitted(CastRecord event, CastRecord action, Optional<ResourceLocation> source, boolean breakEffect, Optional<UUID> target) { }

    /** One element of a weapon hit [contract 2.12, point 7], with its part of the amount. */
    public record WeaponPart(ResourceLocation element, double amount) { }

    /** The number a break display's outcome reads: which step the meter stands at. */
    public static final ResourceLocation BREAK_STEP = ResourceLocation.fromNamespaceAndPath("cantrip", "break_step");

    private Definitions defs;
    private final Supplier<Settings> settings;
    private final Services.Clocks clocks;
    private final Services.CasterStore casters;
    private final Services.Loadouts loadouts;
    private final Arena arena;
    private final RuleHost host;
    private final RandomSource random;
    private final Services.Policies policies;
    private final Function<ResourceLocation, Optional<EffectPiece<?>>> pieces;
    private final Instruments instruments = new Instruments();
    private final Statuses statuses = new Statuses();
    private final Breaks breaks = new Breaks();
    private final Pipeline pipeline;
    private final Curios curios;

    private long nextId = 1;
    private Map<Model.EventKind, Double> nearRange;
    private final Map<String, long[]> ledger = new HashMap<>();                    // key -> {last tick, window}
    private final Map<String, int[]> targetTick = new HashMap<>();                 // target|caster (|minions) -> {tick, count}
    private final Map<Long, Root> roots = new TreeMap<>();
    private final Map<UUID, Deque<Action>> queues = new LinkedHashMap<>();
    private final Map<UUID, int[]> bearerTick = new HashMap<>();                   // bearer -> {tick, count}
    private final Map<UUID, int[]> creatureTick = new HashMap<>();                 // creature -> {tick, its own reactions}
    private final Map<UUID, Map<UUID, Long>> swings = new HashMap<>();             // struck -> player -> last weapon hit
    private final Map<String, Long> triggerReady = new HashMap<>();                // bearer|trigger key -> ready on the bearer's clock
    private final Map<UUID, Map<UUID, long[]>> touches = new HashMap<>();          // victim -> player -> {first touch, last touch}

    /** A player's spell touched a victim (a hit or a status): assists are ordered by first touch, timed by the last. */
    private void touch(final UUID victim, final UUID by) {
        if (victim.equals(by) || !arena.get(by).map(Combatant::isPlayer).orElse(false)) return;   // a self-buff is no touch
        final long now = now();
        touches.computeIfAbsent(victim, k -> new TreeMap<>()).merge(by, new long[] {now, now}, (old, n) -> new long[] {old[0], now});
    }
    private final Map<UUID, Map<UUID, Link>> chainHits = new HashMap<>();          // struck -> caster -> record and tick
    private final List<Area> areas = new ArrayList<>();
    private final Map<UUID, SummonState> summons = new TreeMap<>();
    private final Set<UUID> knownCasters = new java.util.TreeSet<>();
    private final List<Consumer<HitReport>> hitListeners = new ArrayList<>();
    private final List<Consumer<Event>> eventListeners = new ArrayList<>();
    private final List<Consumer<Admitted>> actionListeners = new ArrayList<>();
    private final List<BiConsumer<UUID, Instruments.Drop>> dropListeners = new ArrayList<>();
    private final List<Consumer<StatusChange>> statusListeners = new ArrayList<>();
    private final List<Consumer<AreaMade>> areaListeners = new ArrayList<>();
    private Hit inFlight;
    /** Who has died or left while a hit was in flight: a hit that finds its own target here on coming back from the game has
     *  nothing more to say of it. Emptied when the outermost hit is done. */
    private final Set<UUID> lost = new HashSet<>();

    /** A chain's bottom: whose queue it runs in, how many triggered actions it has had, and the once-a-cast triggers that
     *  have acted in it. All of it goes when nothing carries the root any longer. */
    private static final class Root {
        final UUID caster;
        int count;
        long lastAction;
        final Set<String> once = new HashSet<>();

        Root(final UUID caster, final long now) {
            this.caster = caster;
            this.lastAction = now;
        }
    }

    private record Link(CastRecord record, long tick) { }

    private record Action(CastRecord record, UUID bearer, List<Model.PieceCall> pieces, Optional<UUID> target, Optional<Vec3> point,
            Optional<UUID> source, Optional<ResolvedSpell> spell, long enqueued, boolean posthumous) { }

    private static final class Area {
        final AreaKind kind;
        final CastRecord record;
        final Vec3 point;
        final double radius;
        final long endsAt;
        final int pulse;
        long nextPulse;
        final Who who;
        final Model.PieceCall node;
        final ResolvedSpell spell;

        Area(final AreaKind kind, final CastRecord record, final Vec3 point, final double radius, final long endsAt, final int pulse, final long nextPulse,
                final Who who, final Model.PieceCall node, final ResolvedSpell spell) {
            this.kind = kind;
            this.record = record;
            this.point = point;
            this.radius = radius;
            this.endsAt = endsAt;
            this.pulse = pulse;
            this.nextPulse = nextPulse;
            this.who = who;
            this.node = node;
            this.spell = spell;
        }
    }

    private static final class SummonState {
        final UUID owner;
        final CastRecord record;
        final ResourceLocation entity;
        final long made;
        final ResourceLocation element;
        final int damage;
        final long endsAt;
        int attacks;

        SummonState(final UUID owner, final ResourceLocation entity, final long made, final CastRecord record, final ResourceLocation element,
                final int damage, final long endsAt) {
            this.owner = owner;
            this.entity = entity;
            this.made = made;
            this.record = record;
            this.element = element;
            this.damage = damage;
            this.endsAt = endsAt;
        }
    }

    public Battle(final Definitions defs, final Supplier<Settings> settings, final Services.Clocks clocks, final Services.CasterStore casters,
            final Services.Loadouts loadouts, final Arena arena, final RuleHost host, final RandomSource random, final Services.Policies policies,
            final Function<ResourceLocation, Optional<EffectPiece<?>>> pieces, final Pipeline.Reread reread) {
        this.defs = defs;
        this.settings = settings;
        this.clocks = clocks;
        this.casters = casters;
        this.loadouts = loadouts;
        this.arena = arena;
        this.host = host;
        this.random = random;
        this.policies = policies;
        this.pieces = pieces;
        this.pipeline = new Pipeline(reread, host, instruments);
        this.curios = new Curios(reread);
        this.nearRange = nearRange(defs);
    }

    // ---- access -------------------------------------------------------------------------------------------------------

    public Statuses statuses() {
        return statuses;
    }

    public Breaks breaks() {
        return breaks;
    }

    public Instruments instruments() {
        return instruments;
    }

    public Definitions definitions() {
        return defs;
    }

    /** After a reload: the new definitions, a new generation for the pipeline's cache (sketch D3). */
    public void definitions(final Definitions next) {
        this.defs = next;
        this.nearRange = nearRange(next);
        pipeline.clear();
        curios.clear();
    }

    /** How far a `near` trigger can reach in these definitions, by event: an event none waits for is not here, and looks
     *  for nobody near it, so a crowd of creatures with a near trigger for one event costs nothing at every other. */
    static Map<Model.EventKind, Double> nearRange(final Definitions d) {
        final Map<Model.EventKind, Double> max = new EnumMap<>(Model.EventKind.class);
        final List<Model.Trigger> all = new ArrayList<>();
        d.kinds().values().forEach(k -> all.addAll(k.triggers()));
        d.types().values().forEach(t -> all.addAll(t.triggers()));
        d.species().values().forEach(x -> all.addAll(x.triggers()));
        d.statuses().values().forEach(s -> all.addAll(s.boon().triggers()));
        d.curioSources().values().forEach(c -> all.add(c.trigger()));
        d.pairs().values().forEach(p -> all.addAll(p.triggers()));
        for (final Model.Trigger t : all) if (t.as() == Model.As.NEAR) max.merge(t.on(), t.range(), Math::max);
        return max;
    }

    public void onHit(final Consumer<HitReport> l) {
        hitListeners.add(l);
    }

    public void onEvent(final Consumer<Event> l) {
        eventListeners.add(l);
    }

    /** Told of every admitted triggered action (the tests count free actions per root). */
    public void onAction(final Consumer<Admitted> l) {
        actionListeners.add(l);
    }

    /** Told when an action of a player's own was dropped, and why: the depth cap, the root's or the tick's budget, the
     *  queue [contract 2.9], or a cap (summons, a volley's bolts). The core shows it as a small mark, at most once a second. */
    public void onDropped(final BiConsumer<UUID, Instruments.Drop> l) {
        dropListeners.add(l);
    }

    public void onStatus(final Consumer<StatusChange> l) {
        statusListeners.add(l);
    }

    public void onArea(final Consumer<AreaMade> l) {
        areaListeners.add(l);
    }

    private void tell(final UUID who, final ResourceLocation status) {
        if (statusListeners.isEmpty()) return;
        final Optional<Statuses.Active> held = statuses.get(who, status);
        final OptionalInt left = held.isEmpty() || held.get().stacks().stream().anyMatch(Statuses.Stack::permanent) ? OptionalInt.empty()
                : OptionalInt.of((int) (held.get().stacks().stream().mapToLong(Statuses.Stack::endsAt).max().orElse(now()) - now()));
        final StatusChange c = new StatusChange(who, status, held.map(a -> a.stacks().size()).orElse(0), left);
        for (final Consumer<StatusChange> l : statusListeners) l.accept(c);
    }

    private void tellEnded(final UUID who, final ResourceLocation status) {
        for (final Consumer<StatusChange> l : statusListeners) l.accept(new StatusChange(who, status, 0, OptionalInt.empty()));
    }

    /** A root's triggered-action count, or -1 once it is forgotten (tests: roots live while a carrier does). */
    int rootCount(final long root) {
        final Root r = roots.get(root);
        return r == null ? -1 : r.count;
    }

    /** The hit the game is handling now, if any: M2b matches a hurt or a death inside {@code receive} to it. */
    public Optional<Hit> inFlight() {
        return Optional.ofNullable(inFlight);
    }

    private long id() {
        return nextId++;
    }

    private long now() {
        return clocks.game().now();
    }

    private Settings s() {
        return settings.get();
    }

    private List<Model.Boon> statusBoons(final UUID who) {
        final List<Model.Boon> out = new ArrayList<>();
        for (final ResourceLocation st : statuses.of(who).keySet()) {
            final Defs.Status d = defs.statuses().get(st);
            if (d != null) out.add(d.boon());
        }
        return out;
    }

    /** What a bearer's attuned staff, its frame and its wood, adds to a resistance [contract 2.11 step 1]. */
    private int staffResistance(final UUID who, final ResourceLocation element) {
        final Optional<Loadout> l = loadouts.of(who);
        if (l.isEmpty()) return 0;
        return l.get().frame().map(defs.frames()::get).map(f -> f.resistances().getOrDefault(element, 0)).orElse(0)
                + wood(who).map(w -> w.resistances().getOrDefault(element, 0)).orElse(0);
    }

    /** The wood of a bearer's attuned staff, if a file knows it. */
    public Optional<Defs.Wood> wood(final UUID who) {
        return loadouts.of(who).flatMap(Loadout::wood).map(defs.woods()::get);
    }

    private List<Curios.Joined> curios(final UUID who) {
        return loadouts.of(who).map(l -> curios.of(defs, who, l)).orElse(List.of());
    }

    private Root root(final CastRecord record) {
        return roots.computeIfAbsent(record.rootId(), k -> new Root(record.caster(), now()));
    }

    private Supplier<RuleContext> ctxOf(final UUID who) {
        return () -> arena.get(who).map(host::of).orElseThrow(() -> new IllegalStateException("no combatant " + who));
    }

    /** The resolved spell of a bearer's slot (a paid cast's, or for its recharge). */
    public Optional<ResolvedSpell> resolve(final UUID bearer, final int slot) {
        final Optional<Loadout> l = loadouts.of(bearer);
        if (l.isEmpty()) return Optional.empty();
        return pipeline.resolve(defs, bearer, l.get(), slot, statusBoons(bearer), statuses.version(bearer), ctxOf(bearer));
    }

    /** What a face of a staff they do not bear would come to for them, with nothing that is on them at the moment: for a screen. The
     *  loadout's version is one no other loadout has. */
    public Optional<ResolvedSpell> previewed(final UUID who, final Loadout loadout, final int slot) {
        return pipeline.resolve(defs, who, loadout, slot, List.of(), -1, ctxOf(who));
    }

    private boolean silenced(final UUID who) {
        for (final Model.Boon b : statusBoons(who)) if (b.controls().silence()) return true;
        for (final ResourceLocation st : statuses.of(who).keySet()) {
            final Defs.Status d = defs.statuses().get(st);
            if (d != null && d.controls().silence()) return true;
        }
        return false;
    }

    // ---- the cast path --------------------------------------------------------------------------------------------------

    /** A player's paid cast from its loadout's slot [contract 2.8 step 8]. */
    public CastResult cast(final Combatant caster, final int slot) {
        return cast(caster, slot, true);
    }

    /** What {@link #cast} would answer now. {@code waits}: the ticks until the recovery or the cooldown that stands against it is
     *  over. {@code spell}: the face's, if it has one. */
    public record Ready(CastResult result, int waits, Optional<ResolvedSpell> spell) { }

    /** Asks, and changes nothing. */
    public Ready ready(final Combatant caster, final int slot, final boolean spends) {
        if (!caster.alive()) return new Ready(CastResult.DEAD, 0, Optional.empty());
        final Optional<ResolvedSpell> r = resolve(caster.id(), slot);
        if (r.isEmpty()) return new Ready(CastResult.NO_SPELL, 0, r);
        if (silenced(caster.id())) return new Ready(CastResult.SILENCED, 0, r);
        if (tinyPlayer(caster) && r.get().cast().has(SUMMON)) return new Ready(CastResult.TOO_SMALL, 0, r);
        final Tempo tempo = casters.tempo(caster.id());
        final long t = clocks.of(caster.id()).now();
        if (tempo.recovering(t)) return new Ready(CastResult.RECOVERY, (int) (tempo.recoveryUntil() - t), r);
        final ChargeBook book = casters.of(caster.id());
        final ResourceLocation spell = r.get().spell();
        final Optional<ChargeBook.Refusal> refused = book.check(spell, r.get().whole(StatDef.MAX_CHARGES, 0), t);
        // Its last charge spent and cooling: the charge is what stands against it, so no one waits for a cast that cannot come.
        if (refused.isPresent() && spends && book.current(spell, r.get().whole(StatDef.MAX_CHARGES, 0)) <= 0) return new Ready(CastResult.NO_CHARGE, 0, r);
        if (refused.filter(ChargeBook.Refusal.COOLDOWN::equals).isPresent()) return new Ready(CastResult.COOLDOWN, (int) (book.state(spell).readyAt() - t), r);
        return new Ready(CastResult.CAST, 0, r);
    }

    /** The same; {@code spends} false, in creative: no charge is needed and none is spent, the cooldown and the recovery run. */
    public CastResult cast(final Combatant caster, final int slot, final boolean spends) {
        final Paid p = pay(caster, slot, spends);
        p.record().ifPresent(r -> new Run(p.spell(), r, p.spell().cast(), Optional.empty(), Optional.empty(), Optional.empty(), 1, null).first().runNode());
        return p.result();
    }

    /** A cast paid for and told of, its tree not yet run. {@code spell} is null and {@code record} empty where it was refused. */
    private record Paid(CastResult result, ResolvedSpell spell, Optional<CastRecord> record) { }

    private Paid pay(final Combatant caster, final int slot, final boolean spends) {
        final Ready ready = ready(caster, slot, spends);
        if (ready.spell().isPresent()) knownCasters.add(caster.id());
        if (ready.result() != CastResult.CAST) return new Paid(ready.result(), null, Optional.empty());
        final ResolvedSpell spell = ready.spell().orElseThrow();
        final ChargeBook book = casters.of(caster.id());
        final Tempo tempo = casters.tempo(caster.id());
        final long t = clocks.of(caster.id()).now();
        final int max = spell.whole(StatDef.MAX_CHARGES, 0);
        final Optional<Defs.TimeAvenue> time = Optional.ofNullable(defs.recharges().get(spell.recharge())).flatMap(Defs.Recharge::time);
        final int before = book.current(spell.spell(), max);
        if (spends) book.spend(spell.spell(), spell.whole(StatDef.COOLDOWN, 0), time, tempo.inCombat(t), t);
        else book.cool(spell.spell(), spell.whole(StatDef.COOLDOWN, 0), t);
        tempo.recover(t, spell.whole(StatDef.RECOVERY, 0));
        final long id = id();
        final CastRecord record = CastRecord.paid(id, caster.id(), CastRecord.About.of(spell), slot);
        roots.put(id, new Root(caster.id(), now()));
        fire(new Event(Model.EventKind.CAST, record, Optional.of(caster.id()), Optional.empty(), Optional.of(caster.position()), Optional.empty(), Event.Fields.NONE));
        chargesChanged(caster.id(), Optional.of(record), spell.spell(), before, book.current(spell.spell(), max), max, "spent");
        return new Paid(CastResult.CAST, spell, Optional.of(record));
    }

    /**
     * A stream under way [contract 3.3; the sketch of 0.5.0, section 7]: one cast, one charge, its tree run again each pulse for as
     * long as its caster holds it. Whoever opened it says when a pulse is due and when it is over.
     */
    public static final class Stream {
        private final CastRecord record;
        private final ResolvedSpell spell;
        private int pulses;

        private Stream(final CastRecord record, final ResolvedSpell spell) {
            this.record = record;
            this.spell = spell;
        }

        public ResolvedSpell spell() {
            return spell;
        }

        public int pulses() {
            return pulses;
        }
    }

    /** What opening a stream came to: the stream, with its first pulse run, or why not. */
    public record Opened(CastResult result, Optional<Stream> stream) { }

    /** Pays for a stream as for any cast, and runs its first pulse. Its recovery and cooldown are set as if it will be held to its
     *  end, and {@link #close} pulls them in: whatever cuts it off without a word leaves the longer wait, never a shorter one. */
    public Opened open(final Combatant caster, final int slot, final boolean spends) {
        final Paid p = pay(caster, slot, spends);
        if (p.record().isEmpty()) return new Opened(p.result(), Optional.empty());
        final Stream s = new Stream(p.record().get(), p.spell());
        waits(s, s.spell.whole(StatDef.CAST_TIME, 0));
        pulse(s);
        return new Opened(CastResult.CAST, Optional.of(s));
    }

    /** One pulse: the spell as it was when the stream was opened, from where its caster stands and looks now. The first is a cast
     *  like any other; the later ones are marked as a zone's and a pool's are, so a trigger that does not ask for pulses answers a stream once. */
    public void pulse(final Stream s) {
        if (arena.get(s.record.caster()).filter(Combatant::alive).isEmpty()) return;
        final int n = s.pulses++;
        root(s.record).lastAction = now();                                               // its chain's count is kept while it is held
        // Its own keys: a slow bolt of one pulse and a quick one of the next are two hits, however close they land.
        new Run(s.spell, n == 0 ? s.record : s.record.asPeriodic(), s.spell.cast(), Optional.empty(), Optional.empty(), Optional.empty(), 1, null)
                .keyBase("stream|" + s.record.castId() + "|" + n).first().runNode();
    }

    /** A stream is over: its recovery and its cooldown run from now, not from when it was opened. */
    public void close(final Stream s) {
        waits(s, 0);
    }

    private void waits(final Stream s, final int more) {
        final UUID who = s.record.caster();
        final long t = clocks.of(who).now();
        casters.tempo(who).recover(t, sum(more, s.spell.whole(StatDef.RECOVERY, 0)));
        if (loadouts.of(who).filter(l -> l.slotOf(s.spell.spell()) >= 0).isPresent()) casters.of(who).cool(s.spell.spell(), sum(more, s.spell.whole(StatDef.COOLDOWN, 0)), t);
    }

    /** Two waits after each other. Each may be as long as an int holds, and their sum is no shorter. */
    private static int sum(final int a, final int b) {
        return (int) Math.min(Integer.MAX_VALUE, (long) a + b);
    }

    /** A free cast (a trigger's): resolved through the bearer's loadout when the spell is in it (sketch 6.3); no checks
     *  but that the caster is there. It is a cast of its own: a new ID, one deeper than what cast it, so a spell whose
     *  tree casts itself (or A casting B casting A) meets the depth cap like any chain. {@code at}: whom the piece that
     *  casts it acts on, for a cast aimed at just that one. */
    private void freeCast(final CastRecord record, final UUID caster, final ResourceLocation spellId, final Vec3 from, final Set<UUID> exclude,
            final AimRule aim, final double range, final Optional<UUID> at) {
        if (arena.get(caster).filter(Combatant::alive).isEmpty()) return;
        if (record.depth() + 1 > s().maxDepth()) {
            refuse(caster, Instruments.Drop.DEPTH);                                       // its action was let through and now does nothing: the player is told
            return;
        }
        final Optional<ResolvedSpell> r = pipeline.resolveFree(defs, caster, loadouts.of(caster), spellId, statusBoons(caster), statuses.version(caster), ctxOf(caster));
        if (r.isEmpty()) return;
        final Optional<Combatant> aimed = aim == AimRule.AT_TARGET ? at.filter(t -> !t.equals(caster)).flatMap(arena::get).filter(Combatant::alive)
                : arena.aim(from, exclude, aim, range, random, aimableBy(caster));
        final CastRecord free = record.freeCast(id(), caster, CastRecord.About.of(r.get()));
        fire(new Event(Model.EventKind.CAST, free, Optional.of(caster), aimed.map(Combatant::id), Optional.of(from), Optional.empty(), Event.Fields.NONE));
        new Run(r.get(), free, r.get().cast(), aimed.map(Combatant::id), Optional.of(from), aimed.map(Combatant::id), 1, null)
                .passes(aim == AimRule.AT_TARGET ? Set.of() : exclude).runNode();
    }

    /** How long ago a player's spell or weapon may have struck a creature that hunts nobody and still keep it from being at
     *  peace: three seconds [contract 2.13]. */
    static final int PEACE_WINDOW = 60;

    /** What an aim that picks for itself may take for this caster [contract 2.13]: enemies only, never what is spared, and
     *  for a player's side never a creature at peace: one that hunts neither the player nor theirs and that the player has
     *  not struck in the last three seconds. */
    private Predicate<Combatant> aimableBy(final UUID caster) {
        final Optional<Combatant> c = arena.get(caster);
        if (c.isEmpty()) return x -> false;
        final boolean players = Relations.ofPlayers(arena, c.get());
        final UUID lead = Relations.lead(arena, c.get());
        return x -> !x.spared() && Relations.of(arena, c.get(), x) == Who.Relation.ENEMY && !(players && atPeace(lead, x));
    }

    private boolean atPeace(final UUID player, final Combatant creature) {
        if (creature.isPlayer() || !Relations.huntsNone(arena, player, creature)) return false;
        final long[] touched = touches.getOrDefault(creature.id(), Map.of()).get(player);
        final Long swung = swings.getOrDefault(creature.id(), Map.of()).get(player);
        return (touched == null || now() - touched[1] > PEACE_WINDOW) && (swung == null || now() - swung > PEACE_WINDOW);
    }

    // ---- a tiny caster (docs/playable-core.md, "Cast While Tiny") ---------------------------------------------------------

    private static final ResourceLocation SUMMON = ResourceLocation.fromNamespaceAndPath("cantrip", "summon");

    private static boolean tinyPlayer(final Combatant c) {
        return c.isPlayer() && c.tiny();
    }

    /** Whether they are too large for this chain: a tiny player's, and their own body isn't tiny. What a summon does that was called
     *  before its caster shrank is not meant. */
    private boolean tooLarge(final CastRecord chain, final Combatant on) {
        return !on.tiny() && !chain.marks().minion() && arena.get(chain.caster()).filter(Battle::tinyPlayer).isPresent();
    }

    /** Whether nothing at all of this chain reaches them: too large for it, and no friend of its caster's. Counted when so. */
    private boolean unreached(final CastRecord chain, final Combatant on) {
        if (!tooLarge(chain, on) || arena.get(chain.caster()).filter(c -> Relations.of(arena, c, on) == Who.Relation.ENEMY).isEmpty()) return false;
        instruments.drop(Instruments.Drop.TOO_LARGE);
        return true;
    }

    /** Whether this status of the chain's does not take: as {@link #unreached}, and on a friend who is too large, one that harms. */
    private boolean unreached(final CastRecord chain, final Combatant on, final Defs.Status status) {
        if (unreached(chain, on)) return true;
        if (!tooLarge(chain, on) || !harms(status, on)) return false;
        instruments.drop(Instruments.Drop.TOO_LARGE);
        return true;
    }

    private static boolean harms(final Defs.Status d, final Combatant on) {
        return d.controls().root() || d.controls().silence() || !d.groups().isEmpty() || d.mobEffects().stream().anyMatch(on::harmedBy)
                || d.pulse().filter(p -> p.actions().stream().anyMatch(a -> a.has(DAMAGE))).isPresent();
    }

    private static final ResourceLocation DAMAGE = ResourceLocation.fromNamespaceAndPath("cantrip", "damage");

    /** The summon whose blow is on its way now, if the hit in flight is one's. */
    public Optional<UUID> striking() {
        return Optional.ofNullable(inFlight).flatMap(Hit::minion);
    }

    // ---- the damage function [contract 2.4; sketch 6.2] -----------------------------------------------------------------

    private void hit(final Hit h, final Set<UUID> visited) {
        final Optional<Combatant> found = arena.get(h.target());
        if (found.isEmpty() || !found.get().alive()) return;
        final Combatant target = found.get();
        final long now = now();
        // 1. Spared.
        if (target.spared() || target.id().equals(h.record().caster()) && !h.hitsCaster()) {
            instruments.drop(Instruments.Drop.SPARED);
            return;
        }
        // 1b. Too large for it: no more of the hit than what they feel, and nobody's trigger hears of it.
        if (tooLarge(h.record(), target)) {
            instruments.drop(Instruments.Drop.TOO_LARGE);
            if (!h.record().marks().periodic()) target.brushed(h.record().caster(), h.impact().orElse(target.position()));
            return;
        }
        // 2. The ledger: once per window per key; a cap per target per tick for each caster, so friends do not cancel each
        //    other's hits (the author's standard, 2026-12-16), with a caster's minions' attacks counted apart.
        final long[] last = ledger.get(h.key());
        if (last != null && (last[1] == Long.MAX_VALUE || now - last[0] < last[1])) {
            instruments.drop(Instruments.Drop.CADENCE);
            return;
        }
        final int[] tt = targetTick.computeIfAbsent(target.id() + "|" + h.record().caster() + (h.minion().isPresent() ? "|minions" : ""), k -> new int[] {(int) now, 0});
        if (tt[0] != (int) now) {
            tt[0] = (int) now;
            tt[1] = 0;
        }
        if (tt[1] >= s().hitsPerTargetTick()) {
            instruments.drop(Instruments.Drop.TARGET_TICK_CAP);
            return;
        }
        ledger.put(h.key(), new long[] {now, h.window()});
        tt[1]++;
        // 3. Redirects: the hit restarts at step 1 with its new target, keeping its visited set.
        for (final ResourceLocation st : statuses.of(target.id()).keySet()) {
            final Defs.Status d = defs.statuses().get(st);
            if (d == null || d.boon().redirect().isEmpty()) continue;
            final Optional<Statuses.Active> held = statuses.get(target.id(), d.boon().redirect().get().status());
            if (held.isEmpty()) continue;
            final UUID to = held.get().oldest().record().caster();
            if (visited.contains(to) || to.equals(target.id())) {
                instruments.drop(Instruments.Drop.REDIRECT_LOOP);
                continue;
            }
            final Set<UUID> next = new LinkedHashSet<>(visited);
            next.add(target.id());
            hit(new Hit(to, h.amount(), h.element(), h.record(), h.key() + ">" + to, h.window(), h.impact(), h.hitsCaster(), h.spell(), h.minion(), h.push()), next);
            return;
        }
        // 4. Resistance, as it stands when the hit arrives; nothing is rounded yet.
        settleBreak(target);
        final Resisted at = resistance(target, h.element());
        final int r = at.counted();
        final int heals = DamageFunction.heals(h.amount(), r);
        final int resisted = heals > 0 ? -heals : DamageFunction.lands(h.amount(), r, 0, s().rounding());
        final Event.Fields base = fields(h.element(), h.amount(), resisted, 0);
        if (heals > 0) {
            // Past 100%, the hit heals (the author, 2026-12-12): no hit_pre, no ward spent, no hurt; a HEALED event, which
            // is not a hit for any trigger on hits.
            heal(target, heals, h.record(), Optional.of(h.record().caster()), h.impact(), base.why("resistance"));
            return;
        }
        if (r >= 100) {
            // Immune, or past it with a heal too small to be a point.
            fire(new Event(Model.EventKind.RESISTED, h.record(), Optional.of(h.record().caster()), Optional.of(target.id()), h.impact(), Optional.empty(),
                    base.why("resistance")));
            return;
        }
        // 5. Before the hit: inline triggers, their percents summed; then resistance and percents together, rounded once.
        final PreHit pre = new PreHit();
        hitPre(h, target, base, pre);
        if (pre.cancelled) {
            // A cancel fires resisted (reason cancelled), as a percent that takes the hit to 0 does: a trigger sees every
            // hit stopped before it lands.
            fire(new Event(Model.EventKind.RESISTED, h.record(), Optional.of(h.record().caster()), Optional.of(target.id()), h.impact(), Optional.empty(),
                    base.why("cancelled")));
            return;
        }
        int amount = DamageFunction.lands(h.amount(), r, pre.percent, s().rounding());
        if (amount <= 0) {
            // 0 stops here: no ward, no hurt, and a trigger sees it: the percents took it (hit_pre), or, only under the
            // optional rounding toward zero, it was too small to get through the resistance whatever they did.
            fire(new Event(Model.EventKind.RESISTED, h.record(), Optional.of(h.record().caster()), Optional.of(target.id()), h.impact(), Optional.empty(),
                    base.why(resisted > 0 ? "hit_pre" : "resistance")));
            return;
        }
        // 6. Wards, then the break, judged before the damage is dealt, then a floor.
        if (statuses.spendWard(target.id())) {
            fire(new Event(Model.EventKind.WARD_LOST, h.record(), Optional.of(h.record().caster()), Optional.of(target.id()), h.impact(), Optional.empty(), base));
            return;
        }
        // What it does to the meter is settled here, by the amount as it stands before the damage is dealt, and written down
        // once the game has taken the hit: before hit, kill and died, so a one-shot still breaks. The creature may be broken
        // from then on; this hit keeps the amount it was judged at (the author, 2026-12-14).
        final int judged = amount;
        final Optional<Effect> effect = effectOf(h);
        final Runnable judging = heldLikeAPlayer(target) ? () -> { } : () -> judge(target, judged, at.whole() < 0, h.element(), h.record(), false, effect);
        final OptionalInt floor = floor(target.id());
        if (floor.isPresent()) amount = (int) Math.max(0, Math.min(amount, Math.floor(target.health() + target.absorption() - floor.getAsInt())));
        if (amount <= 0) {                                                                // a floor does not undo a break
            judging.run();
            return;
        }
        // 7. The game's own hurt. A hit set off inside it is in flight in its turn, then this one again.
        final Hit outer = inFlight;
        if (outer == null) lost.clear();                                                  // here, not after: a hurt that threw left it as it was
        inFlight = h;
        final Combatant.Taken taken;
        try {
            taken = target.receive(h.element(), amount, h.record(), h.impact().orElse(target.position()));
        } finally {
            inFlight = outer;
        }
        final boolean over = lost.contains(target.id());
        if (!over && counts(taken)) judging.run();
        instruments.hit(amount);
        // 8. The hit: listeners, the combat clocks, who touched it, the chain link.
        final HitReport report = new HitReport(h, target.id(), h.amount(), resisted, amount, taken.dealt(), !over && taken.died());
        for (final Consumer<HitReport> l : hitListeners) l.accept(report);
        // It died of another hit set off inside this one, or left the world: its death is told, its meter forgotten. No more of it.
        if (over) return;
        if (taken.dealt() > 0) {
            if (arena.get(h.record().caster()).map(Combatant::isPlayer).orElse(false)) casters.tempo(h.record().caster()).pushCombat(clocks.of(h.record().caster()).now(), s().combatLinger());
            if (target.isPlayer()) casters.tempo(target.id()).pushCombat(clocks.of(target.id()).now(), s().combatLinger());
        }
        final boolean casterPlayer = arena.get(h.record().caster()).map(Combatant::isPlayer).orElse(false);
        if (casterPlayer) touch(target.id(), h.record().caster());
        chainHits.computeIfAbsent(target.id(), k -> new TreeMap<>()).put(h.record().caster(), new Link(h.record(), now));
        final Event.Fields done = new Event.Fields(Optional.of(h.element()), Optional.empty(), Optional.empty(), false, Optional.empty(),
                h.amount(), resisted, taken.dealt(), 0, Optional.empty(), Optional.empty(), Map.of());
        fire(new Event(Model.EventKind.HIT, h.record(), Optional.of(h.record().caster()), Optional.of(target.id()), h.impact(), Optional.empty(), done));
        // The target's hurt, from a Cantrip hit: it carries the hit's record (sketch 6.5).
        final boolean living = arena.get(h.record().caster()).filter(Combatant::alive).isPresent();
        fire(new Event(Model.EventKind.HURT, h.record(), Optional.of(h.record().caster()), Optional.of(target.id()), h.impact(), Optional.empty(),
                new Event.Fields(Optional.of(h.element()), Optional.empty(), Optional.empty(), false, Optional.of(living), h.amount(), resisted, taken.dealt(), 0,
                        Optional.empty(), Optional.empty(), h.minion().<Map<String, Object>>map(m -> Map.of(Event.STRIKER, m)).orElse(Map.of()))));
        if (taken.took() && !taken.died() && h.push().strength() != 0) target.push(h.push().from().orElse(target.position()), h.push().strength());
        // 9. Death.
        if (taken.died()) died(target, Optional.of(h.record()), Optional.of(h.record().caster()), h.record());
    }

    /** A resistance [contract 2.11]: {@code whole}, steps 1 to 3, which says whether an element is a weakness; and
     *  {@code counted}, what a hit meets now: halved or doubled while broken, then clamped. Only the total is capped (the
     *  author, 2026-12-12): a player, or a player's summon, at 125 with a −25 status is at 100. */
    private record Resisted(int whole, int counted) { }

    private Resisted resistance(final Combatant target, final ResourceLocation element) {
        final boolean creature = !heldLikeAPlayer(target);
        final int whole = Resistances.of(defs, target, creature, element, statusBoons(target.id()),
                target.isPlayer() ? staffResistance(target.id(), element) : 0, s(), host, instruments);
        final int now = creature && breaks.broken(target.id(), now()) ? DamageFunction.broken(whole) : whole;
        return new Resisted(whole, DamageFunction.clamp(now, s().resistanceFloor(), s().ceilingFor(!creature)));
    }

    /** Restores health and says so: {@code healed} with what was restored; nothing at full health, no event [contract 2.13]. */
    private void heal(final Combatant target, final double amount, final CastRecord record, final Optional<UUID> healer, final Optional<Vec3> at, final Event.Fields f) {
        final double before = target.health();
        target.heal(amount);
        final double healed = target.health() - before;
        if (healed > 0) fire(new Event(Model.EventKind.HEALED, record, healer, Optional.of(target.id()), at.or(() -> Optional.of(target.position())), Optional.empty(), f.dealt(healed)));
    }

    // ---- the break [contract 2.4 step 6b, 2.13] ---------------------------------------------------------------------------

    /** Whether a hit counts toward the break: one the creature refused does not, since nothing was dealt (the author,
     *  2026-12-16, 158 A). */
    private static boolean counts(final Combatant.Taken taken) {
        return taken.took();
    }

    /** What a hit of an element meets on a combatant now: its resistance, halved or doubled while it is broken. */
    public int resistanceNow(final Combatant c, final ResourceLocation element) {
        return resistance(c, element).counted();
    }

    /** A creature's own resistance to an element, for what shows it for good [contract 2.11]: without its statuses, which show
     *  themselves and end, and the same whether it is broken or not. A player's is what their staff gives, held at the
     *  player ceiling. */
    public int ownResistance(final Combatant c, final ResourceLocation element) {
        final boolean creature = !heldLikeAPlayer(c);
        final int own = Resistances.of(defs, c, creature, element, List.of(), c.isPlayer() ? staffResistance(c.id(), element) : 0, s(), host, instruments);
        return DamageFunction.clamp(own, s().resistanceFloor(), s().ceilingFor(!creature));
    }

    /** Whether a creature's Kind, Types and Species count for it: not for a player, nor for a player's summon, whatever it is. */
    public boolean natural(final Combatant c) {
        return !heldLikeAPlayer(c);
    }

    /** How a creature's Species has it answer spells and blows, in the file's order. */
    public List<Defs.Behaviour> behaviours(final Combatant c) {
        return natural(c) ? c.species().map(defs.species()::get).map(Defs.Species::behaviours).orElse(List.of()) : List.of();
    }

    /** A meter now: how full it is, in whole percent, and the ticks its creature is still broken. */
    public record MeterNow(int fill, int broken) { }

    /** A creature's meter now; empty, and never broken, for a player and a player's summon, which have none. */
    public MeterNow meterNow(final Combatant c) {
        final Optional<Kept.Meter> m = heldLikeAPlayer(c) ? Optional.empty() : breaks.keep(c.id(), now());
        return m.map(x -> new MeterNow(x.broken() > 0 ? 100 : (int) (x.fill() * 100L / breakRule(c).size()), x.broken())).orElse(new MeterNow(0, 0));
    }

    /** A meter in words, for a command. */
    public String meter(final Combatant c) {
        if (heldLikeAPlayer(c)) return "no meter";
        final Optional<Kept.Meter> m = breaks.keep(c.id(), now());
        final int size = breakRule(c).size();
        if (m.isEmpty()) return "0 of " + size;
        if (m.get().broken() > 0) return "broken, " + m.get().broken() + " ticks left";
        return m.get().fill() + " of " + size + (m.get().pause() > 0 ? ", fills again in " + m.get().pause() + " ticks" : "");
    }

    /** The step a creature's meter display stands at ({@code cantrip:break_step}). */
    public int breakStep(final UUID who) {
        return breaks.step(who);
    }

    /** Whose break effect a hit may fire: a player's, and the enchantment that holds it (its effect source). */
    private record Effect(UUID player, ResourceLocation enchantment) { }

    /** A spell's hit fires its caster's attuned staff's effect when it names a spell in one of that staff's faces now,
     *  pulses and minions included (the author, 127 A), and nothing in its chain is a break effect's (129 C). */
    private Optional<Effect> effectOf(final Hit h) {
        final CastRecord r = h.record();
        if (r.fromBreak() || r.spell().isEmpty()) return Optional.empty();
        return loadouts.of(r.caster()).filter(l -> l.slotOf(r.spell().get()) >= 0).flatMap(Loadout::enchantment).map(e -> new Effect(r.caster(), e));
    }

    private Breaks.Rule breakRule(final Combatant c) {
        final Defs.BreakRule own = c.species().map(defs.species()::get).map(Defs.Species::breaks).orElse(Defs.BreakRule.NONE);
        final Settings.Breaks pack = s().breaks();
        return new Breaks.Rule(Breaks.size(c.maxHealth(), own.share().orElse(pack.share())), own.window().orElse(pack.window()), own.lockout().orElse(pack.lockout()));
    }

    /** One hit on a creature's meter: filled by what it lands, judged, and, if the creature is broken now, the break
     *  effect of a player who has not had theirs queued (it runs at the end of the tick, after the hit). */
    private void judge(final Combatant target, final int landed, final boolean onWeakness, final ResourceLocation element, final CastRecord record, final boolean weapon,
            final Optional<Effect> effect) {
        final Breaks.Rule rule = breakRule(target);
        final boolean broke = breaks.fill(target.id(), Breaks.fills(landed, onWeakness, s().breaks().weaknessFill()), rule, now());
        // Where the creature stands, not the hit's impact: an area's is its centre, and a break is each creature's own.
        final Optional<Vec3> at = Optional.of(target.position());
        if (broke || !breaks.broken(target.id(), now())) showFill(target, rule.size(), record);
        if (broke) {
            defs.breakDisplay().flatMap(Defs.BreakDisplay::onBreak).ifPresent(o -> run(o, target, record));
            fire(new Event(Model.EventKind.BREAK, record, Optional.of(record.caster()), Optional.of(target.id()), at, Optional.empty(),
                    Event.Fields.NONE.of(element).with(Event.WEAPON, weapon)));
        }
        if (effect.isPresent() && breaks.broken(target.id(), now())) fireEffect(effect.get(), target, record, at);
    }

    /** Once a break for each player (the author, 123 A). A player joins the break's set only when the effect is admitted:
     *  one refused by its cooldown, depth or a budget may fire on their next qualifying hit. */
    private void fireEffect(final Effect e, final Combatant target, final CastRecord under, final Optional<Vec3> at) {
        final Defs.Enchantment enchantment = defs.enchantments().get(e.enchantment());
        if (enchantment == null || breaks.fired(target.id(), e.player())) return;
        final String key = e.player() + "|" + enchantment.id();
        final long clock = clocks.of(e.player()).now();
        if (clock < triggerReady.getOrDefault(key, Long.MIN_VALUE)) return;
        final CastRecord action = under.breakEffect(id(), e.player());
        final Optional<Deque<Action>> q = admit(action, root(under), e.player());
        if (q.isEmpty()) return;
        breaks.fire(target.id(), e.player());
        if (enchantment.cooldown() > 0) triggerReady.put(key, clock + enchantment.cooldown());
        q.get().add(new Action(action, e.player(), enchantment.breakEffect(), Optional.of(target.id()), at, Optional.of(e.player()), Optional.empty(), now(), false));
        for (final Consumer<Admitted> l : actionListeners) l.accept(new Admitted(under, action, Optional.empty(), true, Optional.of(target.id())));
    }

    private void showFill(final Combatant c, final int size, final CastRecord record) {
        if (defs.breakDisplay().isEmpty()) return;
        final int step = breaks.crossed(c.id(), size, defs.breakDisplay().get().steps());
        if (step >= 0) defs.breakDisplay().get().onFill().ifPresent(o -> run(o, host.of(c, BREAK_STEP, step), record));
    }

    /** Ends a creature's break if its window has run out. Asked at each hit too, so a hit never meets a window that is over. */
    private void settleBreak(final Combatant c) {
        if (breaks.settle(c.id(), now())) breakEnded(c, "window");
    }

    private void breakEnded(final Combatant c, final String reason) {
        defs.breakDisplay().flatMap(Defs.BreakDisplay::onEnd).ifPresent(o -> host.outcome(o, host.of(c)));
        fire(new Event(Model.EventKind.BREAK_ENDED, CastRecord.reactive(id(), c.id()), Optional.empty(), Optional.of(c.id()), Optional.of(c.position()), Optional.empty(),
                Event.Fields.NONE.why(reason)));
    }

    /**
     * A player's weapon hit [contract 2.12, point 7], judged where the core says it stands after the shield and armour:
     * each part meets its element's resistance, rounded up once (left as it is at 0), and fills the meter. Returns the
     * amount the game goes on with. It is no Cantrip hit: no spared step (the game's own rules decide), no ward, no limit, no {@code hit} event, no kill as a spell.
     *
     * @param enchantment the weapon's own effect source, when weapons have one; a staff's effect waits for its spells
     */
    public double weaponHit(final Combatant player, final Combatant target, final List<WeaponPart> parts, final Optional<ResourceLocation> enchantment) {
        if (!target.alive()) return parts.stream().mapToDouble(WeaponPart::amount).sum();
        final CastRecord record = CastRecord.reactive(id(), player.id());
        final boolean creature = !heldLikeAPlayer(target);
        settleBreak(target);
        double out = 0;
        for (final WeaponPart p : parts) {
            final Resisted at = resistance(target, p.element());
            if (at.counted() > 100) {
                final int heals = (int) (p.amount() * (at.counted() - 100) / 100);
                if (heals > 0) heal(target, heals, record, Optional.of(player.id()), Optional.empty(), Event.Fields.NONE.of(p.element()).why("resistance"));
                continue;
            }
            final double landed = at.counted() == 0 ? p.amount() : s().rounding().weapon(p.amount(), at.counted());
            if (landed <= 0) continue;
            out += landed;
            if (creature) judge(target, (int) Math.max(1, Math.ceil(landed - Rounding.HAIR)), at.whole() < 0, p.element(), record, true, enchantment.map(e -> new Effect(player.id(), e)));
        }
        if (out > 0) {
            swings.computeIfAbsent(target.id(), k -> new HashMap<>()).put(player.id(), now());
            casters.tempo(player.id()).pushCombat(clocks.of(player.id()).now(), s().combatLinger());
        }
        return out;
    }

    private Event.Fields fields(final ResourceLocation element, final int raw, final int resisted, final double dealt) {
        return new Event.Fields(Optional.of(element), Optional.empty(), Optional.empty(), false, Optional.empty(), raw, resisted, dealt, 0,
                Optional.empty(), Optional.empty(), Map.of());
    }

    private OptionalInt floor(final UUID who) {
        int best = Integer.MIN_VALUE;
        for (final ResourceLocation st : statuses.of(who).keySet()) {
            final Defs.Status d = defs.statuses().get(st);
            if (d == null) continue;
            if (d.controls().floor().isPresent()) best = Math.max(best, d.controls().floor().getAsInt());
            if (d.boon().controls().floor().isPresent()) best = Math.max(best, d.boon().controls().floor().getAsInt());
        }
        return best == Integer.MIN_VALUE ? OptionalInt.empty() : OptionalInt.of(best);
    }

    /** A death the game reports that no Cantrip hit dealt: a sword, a fall, another mod's magic. {@code by}: who caused it,
     *  if anyone did. One inside {@link #inFlight}'s own hurt is that hit's, and is not told twice. */
    public void died(final Combatant victim, final Optional<UUID> by) {
        if (inFlight != null && inFlight.target().equals(victim.id())) return;
        died(victim, Optional.empty(), by, CastRecord.reactive(id(), by.orElse(victim.id())));
    }

    /** In order: the kill, if a Cantrip hit's; a summon's loss; {@code died}, while the victim still counts as broken and
     *  holds its statuses; the statuses' ends; the break's end. */
    private void died(final Combatant victim, final Optional<CastRecord> killing, final Optional<UUID> by, final CastRecord record) {
        if (inFlight != null) lost.add(victim.id());
        final Map<UUID, long[]> touched = touches.remove(victim.id());
        if (killing.isPresent()) killed(victim, killing.get(), touched);
        if (summons.containsKey(victim.id())) summonLost(victim.id(), SummonLoss.KILLED, killing, by);
        fire(new Event(Model.EventKind.DIED, record, by, Optional.of(victim.id()), Optional.of(victim.position()), Optional.empty(), Event.Fields.NONE));
        for (final Map.Entry<ResourceLocation, Statuses.Active> st : List.copyOf(statuses.of(victim.id()).entrySet())) {
            final Defs.Status d = defs.statuses().get(st.getKey());
            if (d != null) ended(d, victim.id(), st.getValue().oldest().record(), "death");
            else tellEnded(victim.id(), st.getKey());
        }
        statuses.forget(victim.id());
        if (breaks.forget(victim.id())) breakEnded(victim, "death");
        chainHits.remove(victim.id());
        swings.remove(victim.id());
    }

    private void killed(final Combatant victim, final CastRecord killer, final Map<UUID, long[]> touched) {
        final long now = now();
        fire(new Event(Model.EventKind.KILL, killer, Optional.of(killer.caster()), Optional.of(victim.id()), Optional.of(victim.position()), Optional.empty(), Event.Fields.NONE));
        if (touched != null) {
            final List<Map.Entry<UUID, long[]>> order = new ArrayList<>(touched.entrySet());
            order.sort((a, b) -> a.getValue()[0] != b.getValue()[0] ? Long.compare(a.getValue()[0], b.getValue()[0]) : a.getKey().compareTo(b.getKey()));
            for (final Map.Entry<UUID, long[]> e : order) {
                if (e.getKey().equals(killer.caster()) || now - e.getValue()[1] > s().assistWindow()) continue;
                fire(new Event(Model.EventKind.KILL, killer, Optional.of(e.getKey()), Optional.of(victim.id()), Optional.of(victim.position()), Optional.empty(),
                        new Event.Fields(Optional.empty(), Optional.empty(), Optional.empty(), true, Optional.empty(), 0, 0, 0, 0, Optional.empty(), Optional.empty(), Map.of())));
            }
        }
    }

    // ---- hit_pre ----------------------------------------------------------------------------------------------------------

    private static final class PreHit {
        int percent;
        boolean cancelled;
    }

    /** Step 5's inline triggers, in the fixed order: the target's statuses, then its Kind's, Types' and Species'; the
     *  caster's statuses, then its own the same way if a creature casts; the spell's pair (a curio never changes a hit). Only cantrip:modify_hit runs here; no budget is spent. */
    private void hitPre(final Hit h, final Combatant target, final Event.Fields f, final PreHit pre) {
        final Event e = new Event(Model.EventKind.HIT_PRE, h.record(), Optional.of(h.record().caster()), Optional.of(target.id()), h.impact(), Optional.empty(), f);
        final UUID caster = h.record().caster();
        final List<Bound> order = new ArrayList<>();
        for (final Model.Boon b : statusBoons(target.id())) for (final Model.Trigger t : b.triggers()) order.add(Bound.status(target.id(), t, false));
        for (final Model.Trigger t : natureTriggers(target)) order.add(Bound.status(target.id(), t, true));
        for (final Model.Boon b : statusBoons(caster)) for (final Model.Trigger t : b.triggers()) order.add(Bound.status(caster, t, false));
        arena.get(caster).ifPresent(c -> { for (final Model.Trigger t : natureTriggers(c)) order.add(Bound.status(caster, t, true)); });
        h.spell().ifPresent(sp -> { for (final Model.Trigger t : sp.pairTriggers()) order.add(Bound.pair(caster, t, sp)); });
        for (final Bound b : order) {
            if (b.trigger().on() != Model.EventKind.HIT_PRE || !admits(b, e)) continue;
            spend(b, e.record());
            for (final Model.PieceCall p : b.trigger().actions()) {
                new Run(b.spell().orElse(null), h.record(), p, Optional.of(target.id()), h.impact(), Optional.empty(), 1, pre).runNode();
                if (pre.cancelled) return;
            }
        }
    }

    /** A creature's Kind's, Types' and Species' reactions, in that order; a player and a player's summon have none. */
    private List<Model.Trigger> natureTriggers(final Combatant c) {
        if (heldLikeAPlayer(c)) return List.of();
        final List<Model.Trigger> out = new ArrayList<>();
        c.kind().map(defs.kinds()::get).ifPresent(k -> out.addAll(k.triggers()));
        for (final ResourceLocation t : c.types()) if (defs.types().containsKey(t)) out.addAll(defs.types().get(t).triggers());
        c.species().map(defs.species()::get).ifPresent(s -> out.addAll(s.triggers()));
        return out;
    }

    /** A trigger with its bearer, the resolved spell if it is a pair's, and the source's ID if it is a curio's. {@code own}:
     *  it is a creature's own reaction, charged to the creature and never to the chain that set it off [contract 2.9]. */
    private record Bound(UUID bearer, Model.Trigger trigger, Optional<ResolvedSpell> spell, Optional<ResourceLocation> source, boolean own) {
        static Bound status(final UUID bearer, final Model.Trigger t, final boolean own) {
            return new Bound(bearer, t, Optional.empty(), Optional.empty(), own);
        }

        static Bound pair(final UUID bearer, final Model.Trigger t, final ResolvedSpell spell) {
            return new Bound(bearer, t, Optional.of(spell), Optional.empty(), false);
        }

        static Bound curio(final UUID bearer, final Curios.Joined j) {
            return new Bound(bearer, j.trigger(), Optional.empty(), Optional.of(j.source()), false);
        }

        /** Its mark in a chain's record: the wearer's own copy of the source, so a friend's is another. */
        Optional<String> mark() {
            return source.map(s -> bearer + "|" + s);
        }

        /** What its cooldown and its once-a-cast are kept under. */
        String key() {
            return bearer + "|" + trigger.key();
        }
    }

    // ---- events and triggers [contract 2.9; sketch 6.5] -----------------------------------------------------------------

    /** Raises an event: listeners first, then every trigger that admits it, its actions queued (budgets checked here). */
    public void fire(final Event e) {
        for (final Consumer<Event> l : eventListeners) l.accept(e);
        if (e.kind() == Model.EventKind.HIT_PRE) return;
        for (final Bound b : bound(e)) {
            if (b.trigger().on() != e.kind() || !admits(b, e)) continue;
            // A cooldown and a once-a-cast are spent on admission, never before (contract 2.9): a refused trigger costs nothing.
            if (enqueue(e, b)) spend(b, e.record());
        }
    }

    /** The triggers of every bearer the event reaches that wait for its kind, in order: by As (caster, target, owner, near),
     *  each bearer's statuses, its Kind's, Types' and Species', its joined curios, then its staff's pairs. */
    private List<Bound> bound(final Event e) {
        final List<Bound> out = new ArrayList<>();
        final Map<UUID, Model.As> seen = new LinkedHashMap<>();
        e.caster().ifPresent(c -> seen.putIfAbsent(c, Model.As.CASTER));
        e.target().ifPresent(t -> seen.putIfAbsent(t, Model.As.TARGET));
        e.summonRecord().ifPresent(r -> seen.putIfAbsent(r.caster(), Model.As.OWNER));
        final List<UUID> bearers = new ArrayList<>(seen.keySet());
        final Double reach = nearRange.get(e.kind());
        if (e.position().isPresent() && reach != null) {
            for (final Combatant c : arena.near(e.position().get(), reach)) if (!bearers.contains(c.id())) bearers.add(c.id());
        }
        for (final UUID b : bearers) {
            final Optional<Combatant> who = arena.get(b);
            for (final Statuses.Active held : statuses.of(b).values()) {
                final Defs.Status d = defs.statuses().get(held.status());
                if (d == null || d.boon().triggers().isEmpty()) continue;
                final boolean own = who.isPresent() && itsOwn(who.get(), held.oldest().record().caster());
                for (final Model.Trigger t : d.boon().triggers()) out.add(Bound.status(b, t, own));
            }
            if (who.isPresent()) for (final Model.Trigger t : natureTriggers(who.get())) out.add(Bound.status(b, t, true));
            for (final Curios.Joined j : curios(b)) out.add(Bound.curio(b, j));
            final Optional<Loadout> l = loadouts.of(b);
            if (l.isPresent()) {
                for (int i = 0; i < Loadout.FACES; i++) {
                    if (!l.get().firstOfItsSpell(i)) continue;
                    final Optional<ResolvedSpell> r = resolve(b, i);
                    if (r.isEmpty()) continue;
                    for (final Model.Trigger t : r.get().pairTriggers()) out.add(Bound.pair(b, t, r.get()));
                }
            }
        }
        return out;
    }

    /** Whether a status on a creature is its own or another creature's work, its trigger then charged as the creature's
     *  reaction. One a player laid on it stays that player's chain's to pay for while the player is there; one whose layer
     *  is gone is nobody's but the creature's, since no player is ever charged for a creature [contract 2.9]. */
    private boolean itsOwn(final Combatant bearer, final UUID laidBy) {
        if (heldLikeAPlayer(bearer)) return false;
        return laidBy.equals(bearer.id()) || arena.get(laidBy).map(c -> !Relations.ofPlayers(arena, c)).orElse(true);
    }

    /** The event's other party, for a match's {@code relation} [contract 2.9]: for its caster what it was done to, for its
     *  target who did it, for one near whom it happened to (who casts, for a cast); for the owner of a lost summon, who killed it. */
    private Optional<UUID> other(final Model.As as, final Event e) {
        return switch (as) {
            case CASTER -> e.target();
            case TARGET -> e.caster();
            case OWNER -> e.kind() == Model.EventKind.SUMMON_LOST ? e.killer() : e.target();
            case NEAR -> e.kind() == Model.EventKind.CAST ? e.caster() : e.target().or(e::caster);
        };
    }

    private boolean stands(final Bound b, final Event e, final Who.Relation relation) {
        final Optional<Combatant> bearer = arena.get(b.bearer());
        final Optional<Combatant> other = other(b.trigger().as(), e).flatMap(arena::get);
        return bearer.isPresent() && other.isPresent() && Relations.of(arena, bearer.get(), other.get()) == relation;
    }

    private boolean ofItsSpecies(final Bound b, final Event e) {
        final Optional<ResourceLocation> own = arena.get(b.bearer()).flatMap(Combatant::species);
        return own.isPresent() && own.equals(other(b.trigger().as(), e).flatMap(arena::get).flatMap(Combatant::species));
    }

    /** Whether a bound trigger answers an event: its side, match, marks, when, its chain, its once-a-cast, its cooldown.
     *  Changes nothing: {@link #spend} does, once the action is admitted. */
    private boolean admits(final Bound b, final Event e) {
        final Model.Trigger t = b.trigger();
        final boolean side = switch (t.as()) {
            case CASTER -> e.caster().filter(b.bearer()::equals).isPresent();
            case TARGET -> e.target().filter(b.bearer()::equals).isPresent();
            case OWNER -> e.summonRecord().map(CastRecord::caster).filter(b.bearer()::equals).isPresent();
            case NEAR -> e.position().isPresent() && arena.get(b.bearer()).map(c -> c.position().distanceTo(e.position().get()) <= t.range()).orElse(false);
        };
        if (!side) return false;
        if (b.spell().isPresent() && !t.anySpell() && !e.spell().filter(b.spell().get().spell()::equals).isPresent()) return false;
        final Model.Match m = t.match();
        if (m.spell().isPresent() && !e.spell().equals(m.spell())) return false;
        final CastRecord.About about = e.kind() == Model.EventKind.SUMMON_LOST && e.summonRecord().isPresent() ? e.summonRecord().get().about() : e.record().about();
        if (m.tag().isPresent() && !about.tags().contains(m.tag().get())) return false;
        if (m.hasStat().isPresent() && !about.stats().contains(m.hasStat().get())) return false;
        if (!m.targetStatus().isEmpty()) {
            if (e.target().isEmpty() || java.util.Collections.disjoint(statuses.of(e.target().get()).keySet(), m.targetStatus())) return false;
        }
        if (m.reason().isPresent() && !e.fields().reason().equals(m.reason())) return false;
        if (m.element().isPresent() && !e.fields().element().equals(m.element())) return false;
        if (m.status().isPresent() && !e.fields().status().equals(m.status())) return false;
        if (m.fresh().isPresent() && !e.fields().fresh().equals(m.fresh())) return false;
        if (m.byBearer().isPresent() && m.byBearer().get() != e.record().caster().equals(b.bearer())) return false;
        if (m.sourceLiving().isPresent() && !e.fields().sourceLiving().equals(m.sourceLiving())) return false;
        if (m.broken().isPresent() && (e.target().isEmpty() || breaks.broken(e.target().get(), now()) != m.broken().get())) return false;
        if (m.relation().isPresent() && !stands(b, e, m.relation().get())) return false;
        if (m.sameSpecies().isPresent() && ofItsSpecies(b, e) != m.sameSpecies().get()) return false;
        if (e.record().free() && !t.include().free()) return false;
        if (e.record().periodic() && !t.include().periodic()) return false;
        if (e.record().minion() && !t.include().minions()) return false;
        if (e.fields().assist() && !t.include().assists()) return false;
        if (t.when().isPresent() && !host.condition(t.when().get(), host.event(e, b.bearer()))) return false;
        // A source never fires again in a chain it is already part of; another source may (the author, 2026-12-16).
        if (b.mark().filter(e.record().marks().sources()::contains).isPresent()) {
            instruments.drop(Instruments.Drop.OWN_CHAIN);
            return false;
        }
        if (t.oncePerCast()) {
            final Root root = roots.get(e.record().rootId());
            if (root != null && root.once.contains(b.key())) return false;
        }
        if (t.cooldown() > 0) {
            final Long ready = triggerReady.get(b.key());
            if (ready != null && clocks.of(b.bearer()).now() < ready) return false;
        }
        return true;
    }

    /** An admitted trigger's cooldown started and its once-a-cast used. */
    private void spend(final Bound b, final CastRecord under) {
        if (b.trigger().cooldown() > 0) triggerReady.put(b.key(), clocks.of(b.bearer()).now() + b.trigger().cooldown());
        if (b.trigger().oncePerCast()) root(under).once.add(b.key());
    }

    /** A dropped action, counted, and told to its player. */
    private boolean refuse(final UUID bearer, final Instruments.Drop why) {
        instruments.drop(why);
        if (!dropListeners.isEmpty() && arena.get(bearer).map(Combatant::isPlayer).orElse(false)) {
            for (final BiConsumer<UUID, Instruments.Drop> l : dropListeners) l.accept(bearer, why);
        }
        return false;
    }

    /** Queues a bound trigger's action, if its budgets let it: a player's on its chain's root, a creature's own reaction on
     *  a root of its own. Whether it was admitted. */
    private boolean enqueue(final Event e, final Bound b) {
        final CastRecord record = b.own() ? e.record().reaction(id(), b.bearer())
                : e.record().triggered(id(), b.bearer(), b.spell().map(CastRecord.About::of).orElse(CastRecord.About.NOTHING), b.mark());
        final Optional<Deque<Action>> q = b.own() ? admitReaction(record) : admit(record, root(e.record()), b.bearer());
        if (q.isEmpty()) return false;
        final Optional<Vec3> point = e.kind() == Model.EventKind.MOVED ? e.fields().from().or(e::position) : e.position();
        // What a creature does at its own death runs though it is dead; nothing else of the dead does.
        final boolean posthumous = e.kind() == Model.EventKind.DIED && e.target().filter(b.bearer()::equals).isPresent();
        q.get().add(new Action(record, b.bearer(), b.trigger().actions(), e.target(), point, e.caster(), b.spell(), now(), posthumous));
        for (final Consumer<Admitted> l : actionListeners) l.accept(new Admitted(e.record(), record, b.source(), false, e.target()));
        return true;
    }

    /** Budgets in order, each counting an action only once admitted: depth, the root's budget, the bearer's per-tick
     *  budget, the root caster's queue (sketch 6.5). The queue it may join; empty if it was refused. */
    private Optional<Deque<Action>> admit(final CastRecord record, final Root root, final UUID bearer) {
        if (record.depth() > s().maxDepth()) return refused(bearer, Instruments.Drop.DEPTH);
        if (root.count >= s().rootBudget()) return refused(bearer, Instruments.Drop.ROOT_BUDGET);
        final int[] bt = thisTick(bearerTick, bearer);
        if (bt[1] >= s().playerTickBudget()) return refused(bearer, Instruments.Drop.TICK_BUDGET);
        final Deque<Action> q = queues.computeIfAbsent(root.caster, k -> new ArrayDeque<>());
        if (q.size() >= s().queueCap()) return refused(bearer, Instruments.Drop.QUEUE_CAP);
        root.count++;
        root.lastAction = now();
        bt[1]++;
        return Optional.of(q);
    }

    /** A creature's own reaction [contract 2.9]: the depth it inherited and its own budget a tick, in its own queue. It
     *  spends nothing of any player's. */
    private Optional<Deque<Action>> admitReaction(final CastRecord record) {
        final UUID creature = record.caster();
        if (record.depth() > s().maxDepth()) return refused(creature, Instruments.Drop.CREATURE);
        final int[] ct = thisTick(creatureTick, creature);
        if (ct[1] >= s().creatureTickBudget()) return refused(creature, Instruments.Drop.CREATURE);
        ct[1]++;
        final Root root = root(record);
        root.count++;
        root.lastAction = now();
        return Optional.of(queues.computeIfAbsent(creature, k -> new ArrayDeque<>()));
    }

    private int[] thisTick(final Map<UUID, int[]> counts, final UUID who) {
        final int[] c = counts.computeIfAbsent(who, k -> new int[] {(int) now(), 0});
        if (c[0] != (int) now()) {
            c[0] = (int) now();
            c[1] = 0;
        }
        return c;
    }

    private Optional<Deque<Action>> refused(final UUID bearer, final Instruments.Drop why) {
        refuse(bearer, why);
        return Optional.empty();
    }

    // ---- the outside events M2b raises -----------------------------------------------------------------------------------

    /**
     * A hurt from a source that is not Cantrip's (M2b's damage events). Its record: a chain's, one deeper, when the
     * bearer's chain struck the causing entity within the link window; else a new reactive root (sketch 6.5).
     */
    public void hurt(final Combatant bearer, final Optional<UUID> causing, final boolean causedByLiving, final double amount) {
        final long now = now();
        CastRecord record = null;
        if (causing.isPresent()) {
            final Map<UUID, Link> struck = chainHits.get(causing.get());
            final Link link = struck == null ? null : struck.get(bearer.id());
            if (link != null && now - link.tick() <= s().hurtLinkWindow()) record = link.record().answered(id());
        }
        if (record == null) {
            final long rid = id();
            record = CastRecord.reactive(rid, bearer.id());
            roots.put(rid, new Root(bearer.id(), now));
        }
        if (causedByLiving && bearer.isPlayer()) casters.tempo(bearer.id()).pushCombat(clocks.of(bearer.id()).now(), s().combatLinger());
        fire(new Event(Model.EventKind.HURT, record, causing, Optional.of(bearer.id()), Optional.of(bearer.position()), Optional.empty(),
                new Event.Fields(Optional.empty(), Optional.empty(), Optional.empty(), false, Optional.of(causedByLiving), 0, 0, amount, 0,
                        Optional.empty(), Optional.empty(), Map.of())));
    }

    /** A heal the game reports of a combatant, not one of Cantrip's own [contract 2.9]; {@code amount}: what was restored. */
    public void healed(final Combatant who, final double amount, final Optional<UUID> healer) {
        if (amount <= 0) return;
        fire(new Event(Model.EventKind.HEALED, CastRecord.reactive(id(), healer.orElse(who.id())), healer, Optional.of(who.id()), Optional.of(who.position()), Optional.empty(),
                Event.Fields.NONE.dealt(amount).why("game")));
    }

    /** A creature joins the world for the first time (never again when its chunk loads): its Types' and its Species'
     *  statuses, put on by the engine under a record of the creature's own, refused by no budget [contract 2.13]. Whether
     *  its files name any, which is what has to be remembered of it. */
    public boolean joined(final Combatant c) {
        if (heldLikeAPlayer(c)) return false;
        final List<ResourceLocation> start = new ArrayList<>();
        for (final ResourceLocation t : c.types()) if (defs.types().containsKey(t)) start.addAll(defs.types().get(t).statuses());
        c.species().map(defs.species()::get).ifPresent(x -> start.addAll(x.statuses()));
        for (final ResourceLocation st : start) {
            final Defs.Status d = defs.statuses().get(st);
            if (d != null) apply(c, d, CastRecord.reactive(id(), c.id()), d.duration());
        }
        return !start.isEmpty();
    }

    /** A combatant left the world alive (its chunk unloaded, its player logged out), once the core has saved what it keeps of
     *  its statuses and its meter: the battle forgets it, so nothing of it is held for the length of a server's run. */
    public void gone(final UUID who) {
        if (inFlight != null) lost.add(who);
        knownCasters.remove(who);
        statuses.forget(who);
        breaks.forget(who);
        touches.remove(who);
        chainHits.remove(who);
        swings.remove(who);
    }

    /** Lays a status outright, under a record of its bearer's own (a command, a test): a hold is refused as any other where its
     *  bearer is held or clear. Whether it took. */
    public boolean lay(final Combatant c, final ResourceLocation status) {
        final Defs.Status d = defs.statuses().get(status);
        if (d == null || !c.alive() || !d.groups().isEmpty() && heldOrClear(c.id(), d.groups())) return false;
        apply(c, d, CastRecord.reactive(id(), c.id()), d.duration());
        return true;
    }

    /** The record whose outcome runs now, if one does: what the outcome gives belongs to its chain. */
    private Optional<CastRecord> running = Optional.empty();

    /** Runs a pack's outcome on a combatant, for what this record did. */
    private void run(final Outcome o, final Combatant on, final CastRecord record) {
        run(o, host.of(on), record);
    }

    private void run(final Outcome o, final RuleContext ctx, final CastRecord record) {
        final Optional<CastRecord> before = running;
        running = Optional.of(record);
        try {
            host.outcome(o, ctx);
        } finally {
            running = before;
        }
    }

    /**
     * Gives a status for a rule ({@code cantrip:give_status}), by the rules a spell's meets: none past {@code max_depth}, and a
     * hold takes on nobody spared, held or clear. One given inside a chain is the chain's, one deeper than what gave it, so a
     * status that gives itself ends; else it is the source's, or its bearer's own with none. Whether it was given.
     *
     * @param source the player the rule names as its actor
     */
    public boolean give(final Combatant c, final ResourceLocation status, final Optional<UUID> source) {
        final Defs.Status d = defs.statuses().get(status);
        if (d == null || !c.alive()) return false;
        final CastRecord record = running.map(r -> r.deeper(id())).orElseGet(() -> CastRecord.reactive(id(), source.orElse(c.id())));
        if (record.depth() > s().maxDepth()) return refuse(record.caster(), Instruments.Drop.DEPTH);
        if (unreached(record, c, d)) return false;
        if (!d.groups().isEmpty() && c.spared()) {
            instruments.drop(Instruments.Drop.SPARED);
            return false;
        }
        if (!d.groups().isEmpty() && heldOrClear(c.id(), d.groups())) {
            instruments.drop(Instruments.Drop.CONTROL);
            return false;
        }
        apply(c, d, record, d.duration());
        return true;
    }

    /** Whether a creature is broken now ({@code cantrip:broken}): never one this battle has no meter of, nor a player. */
    public boolean broken(final UUID who) {
        return breaks.broken(who, now());
    }

    /** A player is here: their staff recharges from now on, whether or not they have cast. */
    public void present(final UUID player) {
        knownCasters.add(player);
    }

    /** What this battle holds of a combatant that must outlive it: its statuses, wards and meter; empty when there is none.
     *  Changes nothing. */
    public Optional<Kept> keep(final UUID who) {
        final Kept k = new Kept(statuses.keep(who, now()), statuses.wards(who), breaks.keep(who, now()));
        return k.statuses().isEmpty() && k.wards() == 0 && k.meter().isEmpty() ? Optional.empty() : Optional.of(k);
    }

    /** Takes a combatant up with what a battle kept of it, this one earlier or another's: no event, no show outcome, since
     *  nothing has happened to it. A status whose file is gone is left out. Its records get IDs of this battle's, stacks that
     *  shared a chain sharing one still, so an old number never counts against a new chain. Its wards are added to what it has:
     *  call {@link #gone} first where the same battle still holds it. */
    public void takeUp(final Combatant c, final Kept kept) {
        final Map<Long, Long> chains = new HashMap<>();
        for (final Map.Entry<ResourceLocation, Kept.Status> e : kept.statuses().entrySet()) {
            if (!defs.statuses().containsKey(e.getKey())) continue;
            if (statuses.takeUp(c.id(), e.getKey(), e.getValue(), r -> r.renumbered(id(), chains.computeIfAbsent(r.rootId(), k -> id())), now())) tell(c.id(), e.getKey());
        }
        statuses.addWards(c.id(), kept.wards(), OptionalInt.empty());
        kept.meter().ifPresent(m -> breaks.takeUp(c.id(), m, now()));
    }

    /** A minion's attack: a Cantrip hit with the summon's record, its element and damage, keyed on its attack counter. */
    public void minionHit(final UUID summon, final UUID target) {
        final SummonState st = summons.get(summon);
        if (st == null) return;
        st.attacks++;
        hit(new Hit(target, st.damage, st.element, st.record.asMinion(), "minion|" + summon + "|" + st.attacks, Long.MAX_VALUE,
                arena.get(target).map(Combatant::position), false, Optional.empty(), Optional.of(summon), Push.NONE), new LinkedHashSet<>());
    }

    /** A summon's loss: the killing hit's record (if a Cantrip hit killed it) beside the summon's own. */
    public void summonLost(final UUID summon, final SummonLoss reason, final Optional<CastRecord> killer) {
        summonLost(summon, reason, killer, killer.map(CastRecord::caster));
    }

    /** {@code by}: who killed it, Cantrip's hit or not, if anyone did. */
    private void summonLost(final UUID summon, final SummonLoss reason, final Optional<CastRecord> killer, final Optional<UUID> by) {
        final SummonState st = summons.remove(summon);
        if (st == null) return;
        final Vec3 at = arena.get(summon).map(Combatant::position).orElse(Vec3.ZERO);
        final CastRecord record = killer.orElse(st.record);
        fire(new Event(Model.EventKind.SUMMON_LOST, record, Optional.of(record.caster()), Optional.of(summon), Optional.of(at), Optional.of(st.record),
                by.map(b -> Event.Fields.NONE.with(Event.KILLER, b)).orElse(Event.Fields.NONE).why(reason.name().toLowerCase(java.util.Locale.ROOT))));
    }

    /** Whether an owner may have one more of these: below the setting's most, or in the place of one that {@code max_active} replaces. */
    public boolean mayStand(final UUID owner, final ResourceLocation entity, final OptionalInt maxActive) {
        return summons.values().stream().filter(st -> st.owner.equals(owner)).count() < s().summonCap() || standing(owner, entity).size() >= maxActive.orElse(Integer.MAX_VALUE);
    }

    /** A summon's owner, its spell's record and what its blows do, while this battle has it. */
    public Optional<Combatant.SummonRecord> summoned(final UUID summon) {
        return Optional.ofNullable(summons.get(summon)).map(s -> new Combatant.SummonRecord(s.owner, s.record, s.element, s.damage, s.endsAt));
    }

    /** The owner died or left: its summons vanish (the author, 2026-12-12, choice 8.16 (a)), each lost as dismissed. */
    public void ownerGone(final UUID owner) {
        for (final Map.Entry<UUID, SummonState> e : List.copyOf(summons.entrySet())) {
            if (e.getValue().owner.equals(owner)) dismiss(e.getKey());
        }
    }

    private void dismiss(final UUID summon) {
        summonLost(summon, SummonLoss.DISMISSED, Optional.empty());
        arena.unsummon(summon);
    }

    /** An owner's standing summons of one entity type, the oldest first ({@code max_active} counts these). */
    private List<UUID> standing(final UUID owner, final ResourceLocation entity) {
        return summons.entrySet().stream().filter(e -> e.getValue().owner.equals(owner) && e.getValue().entity.equals(entity))
                .sorted(java.util.Comparator.comparingLong(e -> e.getValue().made)).map(Map.Entry::getKey).toList();
    }

    /** Takes a status off a combatant ({@code cantrip:remove_status}): it ends as removed, and a
     *  hold leaves its clarity. Never one that blocks a control group: clarity cannot be cleansed [contract 2.10]. */
    public boolean removeStatus(final UUID who, final ResourceLocation status) {
        final Defs.Status d = defs.statuses().get(status);
        if (d == null || !d.controls().blocks().isEmpty()) return false;
        final Optional<Statuses.Active> was = statuses.remove(who, status);
        was.ifPresent(a -> ended(d, who, a.oldest().record(), "removed"));
        return was.isPresent();
    }

    /** A restore avenue for a caster's spells (sketch 6.4): rest, site, items or triggers, each honouring the profile. */
    public enum Avenue { REST, SITE, ITEMS, TRIGGERS }

    public void restore(final UUID caster, final Avenue avenue, final ChargeSelector which, final OptionalInt amount) {
        restore(caster, avenue, which, amount, Optional.empty());
    }

    /** {@code under}: the record of the trigger whose action restores them, if one does, so the chain is not lost. */
    private void restore(final UUID caster, final Avenue avenue, final ChargeSelector which, final OptionalInt amount, final Optional<CastRecord> under) {
        if (loadouts.of(caster).isEmpty()) return;
        final ChargeBook book = casters.of(caster);
        for (int i = 0; i < Loadout.FACES; i++) {
            final Optional<ResolvedSpell> r = resolve(caster, i);
            if (r.isEmpty()) continue;
            final ResolvedSpell sp = r.get();
            if (which.spell().isPresent() && !which.spell().get().equals(sp.spell())) continue;
            if (which.tag().isPresent() && !sp.tagSet().contains(which.tag().get())) continue;
            final Defs.Recharge p = defs.recharges().get(sp.recharge());
            if (p == null) continue;
            final int max = sp.whole(StatDef.MAX_CHARGES, 0);
            final int before = book.current(sp.spell(), max);
            switch (avenue) {
                case REST -> { if (!p.rest().none()) book.restore(sp.spell(), max, p.rest().all(), p.rest().amount()); }
                case SITE -> { if (!p.site().none()) book.restore(sp.spell(), max, p.site().all(), p.site().amount()); }
                case ITEMS -> { if (p.items()) book.restore(sp.spell(), max, amount.isEmpty(), amount.orElse(0)); }
                case TRIGGERS -> { if (p.triggers()) book.restore(sp.spell(), max, amount.isEmpty(), amount.orElse(0)); }
            }
            chargesChanged(caster, under.map(u -> u.about(sp.spell())), sp.spell(), before, book.current(sp.spell(), max), max, avenue.name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    /**
     * A {@code charges} event when a spell's count on the caster's staff changed [contract 2.9]: on a spend (under the paid
     * cast's record), a trigger's restore (under that trigger's record, about the restored spell, so its chain goes on being counted), or any other
     * restore or a recharge (each a reactive root of its own, made only when the count moved). The
     * event's {@code stacks} is the new count; {@code extra} holds {@code before} and {@code max}; {@code reason} is
     * {@code spent}, {@code recharge} or the restore's avenue.
     */
    private void chargesChanged(final UUID caster, final Optional<CastRecord> under, final ResourceLocation spell, final int before,
            final int after, final int max, final String reason) {
        if (before == after) return;
        final CastRecord record = under.orElseGet(() -> {
            final long rid = id();
            roots.put(rid, new Root(caster, now()));
            return CastRecord.upkeep(rid, caster, spell);
        });
        fire(new Event(Model.EventKind.CHARGES, record, Optional.of(caster), Optional.empty(), arena.get(caster).map(Combatant::position),
                Optional.empty(), new Event.Fields(Optional.empty(), Optional.empty(), Optional.empty(), false, Optional.empty(), 0, 0, 0, after,
                        Optional.of(reason), Optional.empty(), Map.of("before", before, "max", max))));
    }

    // ---- the tick -------------------------------------------------------------------------------------------------------

    /** Once a server tick: statuses (pulses, ends), breaks past their window, zones and pools, summons past their end, recharge, the queues, root clean-up. */
    public void tick() {
        final long now = now();
        // Pulses first, then ends: a stack's pulse on the tick it ends still lands (a 60-tick stack pulses at 20, 40, 60).
        for (final Statuses.Due due : statuses.duePulses(now, st -> Optional.ofNullable(defs.statuses().get(st)))) {
            final Defs.Status d = defs.statuses().get(due.status());
            final Model.Pulse p = d.pulse().get();
            final CastRecord record = due.record().deeper(id()).asPeriodic();
            if (record.depth() > s().maxDepth()) {
                instruments.drop(Instruments.Drop.DEPTH);
                continue;
            }
            final Optional<Vec3> at = arena.get(due.who()).map(Combatant::position);
            int i = 0;
            for (final Model.PieceCall call : p.actions()) {
                final Model.PieceCall keyed = new Model.PieceCall(call.piece(), call.settings(), call.read(), call.children(), "status/" + due.status() + "/" + i++);
                new Run(null, record, keyed, Optional.of(due.who()), at, Optional.empty(), p.perStack() ? due.stacks() : 1, null)
                        .keyBase("pulse|" + due.record().castId() + "|" + due.status()).window(p.every()).runNode();
            }
        }
        final List<Statuses.Change> changes = statuses.expire(now);
        for (final Statuses.Change c : changes) {                                             // all that end now are over before the first of their outcomes runs
            final Defs.Status d = defs.statuses().get(c.status());
            if (d != null && c.after() == 0) gone(d, c.who(), c.record(), "ran_out");
        }
        for (final Statuses.Change c : changes) {
            final Defs.Status d = defs.statuses().get(c.status());
            if (d == null) {                                                              // its file went in a reload: no outcome, no event, but what mirrors it is told
                if (c.after() == 0) tellEnded(c.who(), c.status());
                continue;
            }
            final Optional<Combatant> who = arena.get(c.who());
            if (c.after() == 0) {
                afterEnd(d, c.who(), c.record(), "ran_out");
                continue;
            }
            d.show().change().ifPresent(o -> who.ifPresent(w -> run(o, w, c.record())));
            tell(c.who(), c.status());
        }
        for (final UUID who : breaks.tracked()) {
            final Optional<Combatant> c = arena.get(who);
            if (c.isEmpty()) continue;
            settleBreak(c.get());
            if (breaks.decayed(who, s().breaks().decay(), now)) showFill(c.get(), breakRule(c.get()).size(), CastRecord.reactive(id(), who));
        }
        for (final Area z : List.copyOf(areas)) {
            if (now >= z.nextPulse && now <= z.endsAt) {                                  // a pulse at the end tick counts: 160 ticks of 20 are 8 pulses
                z.nextPulse += z.pulse;
                // It hits at its own record's depth, periodic (contract 2.9: what a cast makes acts at that record's depth).
                final CastRecord record = z.record.asPeriodic();
                final List<UUID> inside = arena.near(z.point, z.radius).stream().filter(c -> z.kind == AreaKind.ZONE || c.groundWithin(AreaKind.JUMP)).map(Combatant::id).toList();
                final List<UUID> reached = reachedBy(z.record.caster(), z.who, inside);
                // Nothing reached runs nothing: an empty target list would run each piece once on no one.
                if (z.who.all() || !reached.isEmpty()) {
                    new Run(z.spell, record, z.node, Optional.empty(), Optional.of(z.point), Optional.empty(), 1, null)
                            .keyBase("area|" + z.record.castId()).window(z.pulse).delivered(z.who).children("each_pulse", reached, Optional.of(z.point));
                }
            }
            if (now >= z.endsAt) {
                areas.remove(z);
                new Run(z.spell, z.record, z.node, Optional.empty(), Optional.of(z.point), Optional.empty(), 1, null)
                        .keyBase("area_end|" + z.record.castId()).children("on_end", List.of(), Optional.of(z.point));
            }
        }
        for (final Map.Entry<UUID, SummonState> e : List.copyOf(summons.entrySet())) {
            if (now >= e.getValue().endsAt) {
                summonLost(e.getKey(), SummonLoss.EXPIRED, Optional.empty());
                arena.unsummon(e.getKey());
            }
        }
        for (final UUID caster : List.copyOf(knownCasters)) recharge(caster);                  // a charges event may send one away
        drain(now);
        if (now % 20 == 0) cleanRoots(now);
    }

    /** Those of these a piece with this {@code who} reaches for this caster, in their order. */
    private List<UUID> reachedBy(final UUID caster, final Who who, final List<UUID> there) {
        if (who.all()) return there;
        final Optional<Combatant> bearer = arena.get(caster);
        if (bearer.isEmpty()) return List.of();
        return there.stream().filter(t -> arena.get(t).map(c -> who.reaches(Relations.of(arena, bearer.get(), c))).orElse(false)).toList();
    }

    // ---- clarity [contract 2.10] -----------------------------------------------------------------------------------------

    /** Whether a target is held by any of these control groups, or clear of any: no status of theirs can then take,
     *  whoever casts it, so every hold ends on its own time and its clarity always follows. */
    private boolean heldOrClear(final UUID who, final Set<ResourceLocation> groups) {
        for (final ResourceLocation st : statuses.of(who).keySet()) {
            final Defs.Status d = defs.statuses().get(st);
            if (d == null) continue;
            if (!java.util.Collections.disjoint(d.groups(), groups) || !java.util.Collections.disjoint(d.controls().blocks(), groups)) return true;
        }
        return false;
    }

    /** A hold's end leaves the clarity of each of its groups, put on by the engine: no depth or budget can refuse it, and
     *  it fires no event a trigger could answer. */
    private void giveClarity(final Defs.Status hold, final UUID who, final CastRecord record) {
        final Optional<Combatant> c = arena.get(who);
        if (c.isEmpty() || !c.get().alive()) return;
        for (final ResourceLocation g : new TreeSet<>(hold.groups())) {
            final Defs.ControlGroup group = defs.controlGroups().get(g);
            final Defs.Status clarity = group == null ? null : defs.statuses().get(group.clarity());
            if (clarity == null) continue;
            final Statuses.Applied a = statuses.apply(who, clarity, record, now(), clarityLasts(c.get(), g, clarity));
            if (a.fresh()) clarity.show().start().ifPresent(o -> run(o, c.get(), record));
            if (a.changed()) tell(who, clarity.id());
        }
    }

    /** How long a clarity lasts: the Species' own time for that group of holds, if it writes one, else the clarity's. */
    private OptionalInt clarityLasts(final Combatant c, final ResourceLocation group, final Defs.Status clarity) {
        if (heldLikeAPlayer(c)) return clarity.duration();
        final Integer own = c.species().map(defs.species()::get).map(s -> s.clarity().get(group)).orElse(null);
        return own == null ? clarity.duration() : OptionalInt.of(own);
    }

    /** A status put on a combatant: its show outcome, and STATUS_APPLIED unless it is one that blocks (clarity). */
    private void apply(final Combatant who, final Defs.Status d, final CastRecord record, final OptionalInt duration) {
        final UUID t = who.id();
        final Optional<Statuses.Active> held = statuses.get(t, d.id());
        final Statuses.Applied a = statuses.apply(t, d, record, now(), duration);
        if (!a.changed()) return;
        // A replace ends the old status (its end show, STATUS_ENDED "replaced") and starts the new one: its start show
        // runs again, so the status is never left on with its end outcome applied (sketch 6.7).
        final boolean replaced = d.stacking() == Model.Stacking.REPLACE && held.isPresent();
        if (replaced) ended(d, t, held.get().oldest().record(), "replaced");
        tell(t, d.id());
        touch(t, record.caster());
        if (a.fresh() || replaced) d.show().start().ifPresent(o -> run(o, who, record));
        else if (a.before() != a.after()) d.show().change().ifPresent(o -> run(o, who, record));
        if (!d.controls().blocks().isEmpty()) return;                                     // clarity fires no event, whoever puts it on
        fire(new Event(Model.EventKind.STATUS_APPLIED, record, Optional.of(record.caster()), Optional.of(t), Optional.of(who.position()), Optional.empty(),
                new Event.Fields(Optional.empty(), Optional.of(d.id()), Optional.of(a.fresh()), false, Optional.empty(), 0, 0, 0, a.after(),
                        Optional.empty(), Optional.empty(), Map.of())));
    }

    /** A status gone from a combatant: its show outcome's end, STATUS_ENDED with the reason (ran_out, removed, death,
     *  replaced), and a hold's clarity, which a death does not give. Clarity itself ends without an event. */
    private void ended(final Defs.Status d, final UUID who, final CastRecord record, final String reason) {
        gone(d, who, record, reason);
        afterEnd(d, who, record, reason);
    }

    /** The first half of an end: it is told, and clarity is on, before any outcome could give a hold again. */
    private void gone(final Defs.Status d, final UUID who, final CastRecord record, final String reason) {
        if (!reason.equals("replaced")) tellEnded(who, d.id());
        if (!reason.equals("death")) giveClarity(d, who, record);
    }

    private void afterEnd(final Defs.Status d, final UUID who, final CastRecord record, final String reason) {
        final Optional<Combatant> c = arena.get(who);
        d.show().end().ifPresent(o -> c.ifPresent(w -> run(o, w, record)));
        if (!d.controls().blocks().isEmpty()) return;
        fire(new Event(Model.EventKind.STATUS_ENDED, record, Optional.of(record.caster()), Optional.of(who), c.map(Combatant::position),
                Optional.empty(), new Event.Fields(Optional.empty(), Optional.of(d.id()), Optional.empty(), false, Optional.empty(), 0, 0, 0, 0,
                        Optional.of(reason), Optional.empty(), Map.of())));
    }

    private void recharge(final UUID caster) {
        if (loadouts.of(caster).isEmpty()) return;
        final ChargeBook book = casters.of(caster);
        final long t = clocks.of(caster).now();
        for (int i = 0; i < Loadout.FACES; i++) {
            final Optional<ResolvedSpell> r = resolve(caster, i);
            if (r.isEmpty()) continue;
            final Defs.Recharge p = defs.recharges().get(r.get().recharge());
            final int max = r.get().whole(StatDef.MAX_CHARGES, 0);
            final int before = book.current(r.get().spell(), max);
            book.tick(r.get().spell(), max, p == null ? Optional.empty() : p.time(), casters.tempo(caster).inCombat(t), t);
            chargesChanged(caster, Optional.empty(), r.get().spell(), before, book.current(r.get().spell(), max), max, "recharge");
        }
    }

    /** Drains each caster's queue once, in order of first enqueue; actions enqueued while draining wait a tick. */
    private void drain(final long now) {
        for (final Deque<Action> q : List.copyOf(queues.values())) {
            int n = q.size();
            while (n-- > 0) {
                final Action a = q.poll();
                if (a == null) break;
                if (a.enqueued() >= now) {
                    q.add(a);
                    continue;
                }
                instruments.queueTicks((int) (now - a.enqueued()));
                if (!a.posthumous() && arena.get(a.bearer()).filter(Combatant::alive).isEmpty()) continue;
                int i = 0;
                for (final Model.PieceCall p : a.pieces()) {
                    final Model.PieceCall keyed = new Model.PieceCall(p.piece(), p.settings(), p.read(), p.children(), "action/" + i++);
                    new Run(a.spell().orElse(null), a.record(), keyed, a.target(), a.point(), Optional.empty(), 1, null).source(a.source()).runNode();
                }
            }
        }
    }

    /** A root's count lives while anything holds its record; root_expiry runs from when the last is gone (sketch 6.5). */
    private void cleanRoots(final long now) {
        final Set<Long> live = new java.util.HashSet<>();
        for (final UUID who : statuses.bearers()) for (final Statuses.Active a : statuses.of(who).values()) for (final Statuses.Stack st : a.stacks()) live.add(st.record().rootId());
        for (final Area z : areas) live.add(z.record.rootId());
        for (final SummonState st : summons.values()) live.add(st.record.rootId());
        for (final Deque<Action> q : queues.values()) for (final Action a : q) live.add(a.record().rootId());
        roots.entrySet().removeIf(e -> !live.contains(e.getKey()) && now - e.getValue().lastAction > s().rootExpiry());
        roots.forEach((k, v) -> { if (live.contains(k)) v.lastAction = Math.max(v.lastAction, now); });
        // A windowed key goes once its window has passed; a once-only key (minion attacks, a cast's single hit) after
        // ONCE_KEEP ticks, far past any root's life, so the map does not grow for the length of a server's run.
        ledger.entrySet().removeIf(e -> e.getValue()[1] != Long.MAX_VALUE
                ? now - e.getValue()[0] > e.getValue()[1] + 20
                : now - e.getValue()[0] > Math.max(ONCE_KEEP, 4L * s().rootExpiry()));
        touches.values().forEach(m -> m.values().removeIf(t -> now - t[1] > Math.max(s().assistWindow(), PEACE_WINDOW)));
        touches.values().removeIf(Map::isEmpty);
        chainHits.values().forEach(m -> m.values().removeIf(l -> now - l.tick() > s().hurtLinkWindow()));
        chainHits.values().removeIf(Map::isEmpty);
        targetTick.values().removeIf(t -> t[0] != (int) now);
        bearerTick.values().removeIf(t -> t[0] != (int) now);
        creatureTick.values().removeIf(t -> t[0] != (int) now);
        swings.values().forEach(m -> m.values().removeIf(t -> now - t > PEACE_WINDOW));
        swings.values().removeIf(Map::isEmpty);
        queues.values().removeIf(Deque::isEmpty);
        breaks.trim(now);
        // Ready times are on the bearer's own clock (the key starts with the bearer's id), never the game's.
        triggerReady.entrySet().removeIf(e -> e.getValue() <= clocks.of(UUID.fromString(e.getKey().substring(0, 36))).now());
        pipeline.trim();
        curios.keepOnly(who -> loadouts.of(who).isPresent());
    }

    /**
     * Whether a target's resistance is held at the player ceiling (the author, 2026-12-12: a player can't pass 100%): a
     * player, and a summon whose owner is a player, so a player's minions cannot be healed by the player's own spells
     * either. A creature, and a summon of a creature, has no upper cap.
     */
    private boolean heldLikeAPlayer(final Combatant target) {
        if (target.isPlayer()) return true;
        return target.summon().flatMap(s -> arena.get(s.owner())).map(Combatant::isPlayer).orElse(false);
    }

    /** How long a once-only ledger key is kept (two minutes). */
    static final long ONCE_KEEP = 2400;

    /** For tests: whether a player's spell counts as having touched a victim (for assists). */
    boolean touched(final UUID victim, final UUID by) {
        return touches.containsKey(victim) && touches.get(victim).containsKey(by);
    }

    /** For tests: how many keys the battle's bookkeeping maps hold between them (they must not grow without end). */
    int trackedKeys() {
        return ledger.size() + touches.size() + chainHits.size() + targetTick.size() + bearerTick.size() + creatureTick.size() + swings.size() + breaks.size() + triggerReady.size()
                + pipeline.cacheSize();
    }

    // ---- running pieces -------------------------------------------------------------------------------------------------

    /** One piece running: the resolved spell (or none for a curio's or status's action), the record, the node, what it
     *  acts on. Implements the api's PieceRun and the internal DeliveryRun. */
    private final class Run implements DeliveryRun {
        private final ResolvedSpell spell;
        private final CastRecord record;
        private final Model.PieceCall node;
        private final Optional<UUID> target;
        private final Optional<Vec3> point;
        private final Optional<UUID> toward;
        private final int stacks;
        private final PreHit pre;
        private String keyBase;
        private long window = Long.MAX_VALUE;
        private int instance;
        private Optional<UUID> source = Optional.empty();
        private boolean delivered;
        private boolean first;
        private Set<UUID> passes = Set.of();
        private boolean reachesSelf;

        /** What this run acts on was reached by a delivery (a bolt, a line, a burst, a zone's or a pool's pulse), not chosen (self, a
         *  trigger's own target): the caster and spared entities are then spared statuses too, as they are hits, unless
         *  the delivery's {@code who} names the caster. */
        Run delivered(final Who who) {
            this.delivered = true;
            this.reachesSelf = who.namesSelf();
            return this;
        }

        Run source(final Optional<UUID> s) {
            this.source = s;
            return this;
        }

        @Override
        public Optional<UUID> source() {
            return source;
        }

        Run(final ResolvedSpell spell, final CastRecord record, final Model.PieceCall node, final Optional<UUID> target, final Optional<Vec3> point,
                final Optional<UUID> toward, final int stacks, final PreHit pre) {
            this.spell = spell;
            this.record = record;
            this.node = node;
            this.target = target;
            this.point = point;
            this.toward = toward;
            this.stacks = stacks;
            this.pre = pre;
            this.keyBase = Long.toString(record.castId());
        }

        /** The first piece of a spell as it is cast; what it lets go in turn is not. */
        Run first() {
            first = true;
            return this;
        }

        /** Whom its own bolts and lines go through: a free cast starts where they stand, and is meant for somebody else. */
        Run passes(final Set<UUID> whom) {
            passes = whom;
            return this;
        }

        Run keyBase(final String k) {
            this.keyBase = k;
            return this;
        }

        Run window(final long w) {
            this.window = w;
            return this;
        }

        private Run child(final Model.PieceCall n, final Optional<UUID> t, final Optional<Vec3> at) {
            final Run r = new Run(spell, record, n, t, at, Optional.empty(), stacks, pre);
            r.keyBase = keyBase;
            r.window = window;
            r.instance = instance;
            r.source = source;
            r.delivered = delivered;
            r.reachesSelf = reachesSelf;
            return r;
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        void runNode() {
            final Optional<EffectPiece<?>> piece = pieces.apply(node.piece());
            if (piece.isEmpty()) return;
            ((EffectPiece) piece.get()).run(node.read(), this);
        }

        @Override
        public OptionalDouble stat(final ResourceLocation stat) {
            return spell == null ? OptionalDouble.empty() : spell.stat(stat);
        }

        @Override
        public Set<ResourceLocation> tags() {
            return spell == null ? record.tags() : spell.tagSet();
        }

        @Override
        public List<ResourceLocation> damageTypes() {
            return spell == null ? List.of() : spell.damageTypes();
        }

        @Override public long castId() { return record.castId(); }
        @Override public long rootId() { return record.rootId(); }
        @Override public int depth() { return record.depth(); }
        @Override public boolean paid() { return record.paid(); }
        @Override public boolean periodic() { return record.periodic(); }
        @Override public UUID caster() { return record.caster(); }
        @Override public Optional<UUID> target() { return target; }
        @Override public Optional<Vec3> point() { return point.or(() -> target.flatMap(arena::get).map(Combatant::position)); }
        @Override public Optional<Vec3> place(final UUID who) { return arena.get(who).map(Combatant::position); }
        @Override public int stacks() { return stacks; }

        @Override
        public void hit(final UUID t, final ResourceLocation element, final int amount, final boolean hitsCaster) {
            hit(t, element, amount, hitsCaster, 0, Optional.empty());
        }

        @Override
        public void hit(final UUID t, final ResourceLocation element, final int amount, final boolean hitsCaster, final double push, final Optional<Vec3> from) {
            if (amount <= 0) return;
            final String key = keyBase + "|" + node.path() + "|" + instance + "|" + element + "|" + t;
            Battle.this.hit(new Hit(t, amount, element, record, key, window, point(), hitsCaster, Optional.ofNullable(spell), Optional.empty(), push == 0 ? Push.NONE : new Push(push, from)), new LinkedHashSet<>());
        }

        @Override
        public void hitEachType(final UUID t, final int amount, final boolean hitsCaster, final double push, final Optional<Vec3> from) {
            switch (policies.multiType()) {
                case PER_TYPE -> {
                    // One blow in several elements pushes once, with its first.
                    double left = push;
                    for (final ResourceLocation el : damageTypes()) {
                        hit(t, el, amount, hitsCaster, left, from);
                        left = 0;
                    }
                }
            }
        }

        @Override
        public Optional<Vec3> casterAt() {
            return arena.get(record.caster()).map(Combatant::position);
        }

        @Override
        public void instance(final int index, final Runnable part) {
            final int was = instance;
            instance = index;
            try {
                part.run();
            } finally {
                instance = was;
            }
        }

        @Override
        public void applyStatus(final UUID t, final ResourceLocation status, final int extraDuration) {
            final Defs.Status d = defs.statuses().get(status);
            final Optional<Combatant> who = arena.get(t);
            if (d == null || who.isEmpty() || !who.get().alive()) return;
            if (delivered && (who.get().spared() || t.equals(record.caster()) && !reachesSelf)) {
                instruments.drop(Instruments.Drop.SPARED);                                // a delivered status spares as a hit does (2.4 step 1)
                return;
            }
            if (record.depth() > s().maxDepth()) {
                refuse(record.caster(), Instruments.Drop.DEPTH);
                return;
            }
            if (unreached(record, who.get(), d)) return;
            if (!d.groups().isEmpty() && heldOrClear(t, d.groups())) {
                instruments.drop(Instruments.Drop.CONTROL);                               // the rest of the spell still lands
                return;
            }
            apply(who.get(), d, record, d.duration().isPresent() ? OptionalInt.of(d.duration().getAsInt() + extraDuration) : OptionalInt.empty());
        }

        @Override
        public void removeStatus(final UUID t, final ResourceLocation status) {
            final Optional<Combatant> who = arena.get(t);
            if (who.isEmpty() || !who.get().alive()) return;
            if (delivered && (who.get().spared() || t.equals(record.caster()) && !reachesSelf)) {
                instruments.drop(Instruments.Drop.SPARED);
                return;
            }
            if (!unreached(record, who.get())) Battle.this.removeStatus(t, status);
        }

        @Override
        public void ward(final UUID t, final int wards, final OptionalInt upTo) {
            final Optional<Combatant> who = arena.get(t).filter(Combatant::alive);
            if (who.isEmpty() || unreached(record, who.get())) return;
            final int given = statuses.addWards(t, wards, upTo);
            if (given > 0) fire(new Event(Model.EventKind.WARDED, record, Optional.of(record.caster()), Optional.of(t), Optional.of(who.get().position()), Optional.empty(),
                    Event.Fields.NONE.stacks(given)));
        }

        @Override
        public void heal(final UUID t, final double amount) {
            // A heal piece heals whole points. Its written amount is made whole by the rounding setting: up by default
            // (the reference game's rule, the author, 2026-12-12), so 2.5 heals 3; toward zero under TOWARD_ZERO, 2.
            // (Whole stats, the heal stat among them, always round up; the setting does not touch them.)
            final long whole = s().rounding().whole(amount);
            if (whole <= 0) return;
            arena.get(t).filter(Combatant::alive).filter(c -> !unreached(record, c)).ifPresent(c -> Battle.this.heal(c, whole, record, Optional.of(record.caster()), Optional.empty(), Event.Fields.NONE.why("piece")));
        }

        @Override
        public void freeCast(final ResourceLocation spellId, final Vec3 from, final Set<UUID> exclude, final AimRule aim, final double range) {
            if (record.depth() > s().maxDepth()) {
                refuse(record.caster(), Instruments.Drop.DEPTH);
                return;
            }
            Battle.this.freeCast(record, record.caster(), spellId, from, exclude, aim, range, target);
        }

        @Override
        public void restoreCharges(final ChargeSelector which, final OptionalInt amount) {
            restore(record.caster(), Avenue.TRIGGERS, which, amount, Optional.of(record));
        }

        @Override
        public void outcome(final Outcome o, final UUID subject) {
            arena.get(subject).filter(c -> !unreached(record, c)).ifPresent(c -> run(o, c, record));
        }

        @Override
        public void children(final String list, final Collection<UUID> targets, final Optional<Vec3> at) {
            children(list, targets, at, t -> at);
        }

        /** The same, with a place for each target. */
        private void children(final String list, final Collection<UUID> targets, final Optional<Vec3> at, final Function<UUID, Optional<Vec3>> of) {
            for (final Model.PieceCall c : node.children(list)) {
                if (targets.isEmpty()) {
                    child(c, Optional.empty(), at).runNode();
                } else {
                    for (final UUID t : targets) child(c, Optional.of(t), of.apply(t)).runNode();
                }
            }
        }

        @Override
        public void modifyHit(final int percent) {
            if (pre != null) pre.percent += percent;
        }

        @Override
        public void cancelHit() {
            if (pre != null) pre.cancelled = true;
        }

        // ---- deliveries ----

        private Optional<Vec3> from() {
            return point;
        }

        /** One landing: what the delivery's {@code who} lets it act on, at most {@code max} of them, in order. A landing in
         *  which {@code who} leaves nobody runs nothing. */
        private void land(final Arena.Delivery.Kind kind, final Arena.Landing l, final String child, final Who who, final int max) {
            final List<UUID> reached = reachedBy(record.caster(), who, l.targets()).stream().limit(max).toList();
            if (kind != Arena.Delivery.Kind.BURST) arena.landed(kind, record, reached, l.point());
            if (reached.isEmpty() && !who.all()) return;
            asDelivery(l.instance(), who, () -> children(child, reached, Optional.of(l.point()), t -> Optional.of(l.at(t))));
        }

        private void asDelivery(final int index, final Who who, final Runnable part) {
            final int was = instance;
            final boolean wasDelivered = delivered;
            final boolean reachedSelf = reachesSelf;
            instance = index;
            delivered(who);
            try {
                part.run();
            } finally {
                instance = was;
                delivered = wasDelivered;
                reachesSelf = reachedSelf;
            }
        }

        @Override
        public void bolts(final int count, final double spread, final double speed, final double range, final boolean gravity, final int pierce, final String child) {
            arena.deliver(new Arena.Delivery(Arena.Delivery.Kind.BOLT, record.caster(), from(), toward, range, 0, count, spread, speed, gravity, pierce, false, record, first, damageTypes(), passes),
                    l -> land(Arena.Delivery.Kind.BOLT, l, child, Who.ALL, Integer.MAX_VALUE));
        }

        @Override
        public void line(final double range, final double width, final int maxTargets, final Who who, final String child) {
            arena.deliver(new Arena.Delivery(Arena.Delivery.Kind.LINE, record.caster(), from(), toward, range, width, 1, 0, 0, false, 0, false, record, first, damageTypes(), passes),
                    l -> land(Arena.Delivery.Kind.LINE, l, child, who, maxTargets));
        }

        @Override
        public void burst(final double range, final double radius, final boolean needsSurface, final Who who, final String child) {
            arena.deliver(new Arena.Delivery(Arena.Delivery.Kind.BURST, record.caster(), from(), toward, range, radius, 1, 0, 0, false, 0, needsSurface, record, first, damageTypes(), Set.of()),
                    l -> land(Arena.Delivery.Kind.BURST, l, child, who, Integer.MAX_VALUE));
        }

        @Override
        public void chain(final int targets, final double range, final String child) {
            if (target.isEmpty()) return;
            final Predicate<Combatant> allowed = aimableBy(record.caster());
            final Set<UUID> reached = new LinkedHashSet<>();
            reached.add(target.get());
            Optional<Vec3> at = arena.get(target.get()).map(Combatant::position).or(() -> point);
            while (reached.size() < targets && at.isPresent()) {
                final Optional<Combatant> next = arena.aim(at.get(), reached, AimRule.NEAREST_ENEMY, range, random, allowed);
                if (next.isEmpty()) break;
                reached.add(next.get().id());
                at = Optional.of(next.get().position());
                arena.landed(Arena.Delivery.Kind.LINE, record, List.of(next.get().id()), at.get());
            }
            asDelivery(0, Who.ALL, () -> {
                for (final UUID t : reached) children(child, List.of(t), arena.get(t).map(Combatant::position));
            });
        }

        @Override
        public int volley(final int asked) {
            final int most = s().boltCap();
            if (asked > most) refuse(record.caster(), Instruments.Drop.BOLT_CAP);
            return Math.clamp(asked, 1, most);
        }

        @Override
        public void area(final AreaKind kind, final double range, final double radius, final int duration, final int pulse, final Who who, final String child, final String onEnd) {
            if (record.depth() > s().maxDepth()) {
                refuse(record.caster(), Instruments.Drop.DEPTH);
                return;
            }
            // As a burst does: a free cast's to whom it is aimed at, else where it was laid, else where the caster looks.
            final Optional<Combatant> on = toward.flatMap(arena::get);
            final Optional<Vec3> at = switch (kind) {
                case ZONE -> on.map(Combatant::middle).or(this::from).or(() -> arena.aimPoint(record.caster(), range));
                case POOL -> {
                    final Optional<Vec3> laid = on.map(Combatant::position).or(this::from);
                    yield laid.isPresent() ? laid.flatMap(arena::ground) : arena.aimGround(record.caster(), range);
                }
            };
            if (at.isEmpty()) return;
            final long now = now();
            areas.add(new Area(kind, record, at.get(), radius, now + duration, pulse, now + pulse, who, node, spell));
            for (final Consumer<AreaMade> l : areaListeners) l.accept(new AreaMade(kind, record, at.get(), radius, duration, pulse, Optional.ofNullable(spell)));
        }

        @Override
        public void summon(final ResourceLocation entity, final int count, final int health, final int damage, final int duration, final ResourceLocation element,
                final OptionalInt maxActive) {
            if (record.depth() > s().maxDepth()) {
                refuse(record.caster(), Instruments.Drop.DEPTH);
                return;
            }
            final UUID owner = record.caster();
            if (arena.get(owner).filter(Battle::tinyPlayer).isPresent()) {
                refuse(owner, Instruments.Drop.TOO_SMALL);
                return;
            }
            final int most = maxActive.orElse(Integer.MAX_VALUE);
            // One more than may stand is refused below. More tries than that would each look for a place in this one tick.
            for (int i = 0; i < Math.min(Math.min(count, most), s().summonCap() + 1); i++) {
                if (!mayStand(owner, entity, maxActive)) {
                    refuse(owner, Instruments.Drop.SUMMON_CAP);
                    return;
                }
                final Optional<Combatant> made = arena.summon(new Arena.SummonRequest(owner, entity, health, from(), record));
                if (made.isEmpty()) continue;
                summons.put(made.get().id(), new SummonState(owner, entity, id(), record, element, damage, now() + duration));
                fire(new Event(Model.EventKind.SUMMON_MADE, record, Optional.of(owner), Optional.of(made.get().id()), Optional.of(made.get().position()),
                        Optional.of(record), Event.Fields.NONE));
                // One more than may stand: the oldest is dismissed, not killed, so nothing that waits for a death answers.
                final List<UUID> now = standing(owner, entity);
                for (int k = 0; k < now.size() - most; k++) dismiss(now.get(k));
            }
        }

        @Override
        public void blink(final double range) {
            final Optional<Vec3> left = arena.move(record.caster(), range);
            if (left.isEmpty()) return;
            arena.landed(Arena.Delivery.Kind.LINE, record, List.of(record.caster()), left.get());
            // The event's place is where the caster left from (sketch 6.5, E21): near bearers and an action's point are measured there.
            fire(new Event(Model.EventKind.MOVED, record, Optional.of(record.caster()), Optional.empty(), Optional.of(left.get()), Optional.empty(),
                    new Event.Fields(Optional.empty(), Optional.empty(), Optional.empty(), false, Optional.empty(), 0, 0, 0, 0, Optional.empty(),
                            Optional.of(left.get()), Map.of())));
        }

        @Override
        public void self(final String child) {
            // Self is chosen, not delivered, even inside a burst's on_hit: the caster's own status is not spared.
            final boolean wasDelivered = delivered;
            delivered = false;
            try {
                children(child, List.of(record.caster()), arena.get(record.caster()).map(Combatant::position));
            } finally {
                delivered = wasDelivered;
            }
        }
    }
}
