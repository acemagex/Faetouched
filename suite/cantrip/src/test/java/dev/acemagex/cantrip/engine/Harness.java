package dev.acemagex.cantrip.engine;

import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.api.AimRule;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.Nature;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * The engine's test world (sketch 11): stand-in combatants, an arena of pens on a flat plane, a clock, maps for the
 * casters' books and loadouts, and a rule host over Heddle's real reader (TestEnv). The caster stands at the origin; it
 * aims at the nearest living enemy.
 */
public final class Harness {

    public static ResourceLocation rl(final String s) {
        return ResourceLocation.parse(s.contains(":") ? s : "cantrip_test:" + s);
    }

    public static ResourceLocation c(final String path) {
        return ResourceLocation.fromNamespaceAndPath("cantrip", path);
    }

    /** A stand-in: float health as the game keeps it, Apothic Attributes' armour formula on Physical (the pack's config:
     *  damage × a / (a + armour), a = 10 below 20 damage, else 10 + (damage − 20) / 2). */
    public static class Stand implements Combatant {
        final UUID id;
        final String name;
        final boolean player;
        final boolean team;            // true: the caster's side
        final Nature nature;
        final float max;
        final int armour;
        float health;
        Vec3 pos;
        boolean undying;
        boolean spared;
        boolean tiny;
        /** Hits of a tiny player that were only felt. */
        int brushed;
        Optional<UUID> hunts = Optional.empty();
        Optional<UUID> tamedBy = Optional.empty();
        Optional<SummonRecord> summon = Optional.empty();
        public double taken;
        /** It refuses every hit, as a shielded creature does. */
        boolean refuses;
        /** Run inside its next hurt, before it is dealt: what the game sets off there. */
        Runnable onReceive;
        final List<String> pushes = new ArrayList<>();

        Stand(final String name, final boolean player, final boolean team, final Nature nature, final float health, final int armour, final Vec3 pos) {
            this.id = UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            this.name = name;
            this.player = player;
            this.team = team;
            this.nature = nature;
            this.max = health;
            this.health = health;
            this.armour = armour;
            this.pos = pos;
        }

        @Override public UUID id() { return id; }
        @Override public boolean alive() { return health > 0; }
        @Override public boolean isPlayer() { return player; }
        @Override public boolean spared() { return spared; }
        @Override public boolean tiny() { return tiny; }
        @Override public void brushed(final UUID by, final Vec3 impact) { brushed++; }
        @Override public Optional<UUID> hunts() { return hunts; }
        @Override public Optional<UUID> tamedBy() { return tamedBy; }
        @Override public double health() { return health; }
        @Override public double absorption() { return 0; }
        @Override public double maxHealth() { return max; }
        @Override public Nature nature() { return nature; }
        @Override public Vec3 position() { return pos; }
        @Override public boolean groundWithin(final double under) { return pos.y >= 0 && pos.y <= under; }
        @Override public Optional<SummonRecord> summon() { return summon; }

        @Override
        public Taken receive(final ResourceLocation element, final int amount, final CastRecord record, final Vec3 impact) {
            if (refuses) return Taken.REFUSED;
            if (onReceive != null) onReceive.run();
            float dmg = amount;
            if (element.equals(c("physical")) && armour > 0) {
                final float a = dmg < 20 ? 10F : 10F + (dmg - 20F) / 2F;
                dmg = dmg * a / (a + armour);
            }
            final float dealt = Math.min(health, dmg);
            taken += dmg;
            if (!undying) health -= dealt;
            return new Taken(dealt, !undying && health <= 0);
        }

        @Override
        public void heal(final double amount) {
            health = (float) Math.min(max, health + amount);
        }

        @Override
        public void push(final Vec3 from, final double strength) {
            pushes.add(strength + " from " + from);
        }

        /** A minion's place in the order they were made. */
        int number() {
            return name.startsWith("minion") ? Integer.parseInt(name.substring("minion".length())) : 0;
        }

        @Override
        public String toString() {
            return name + "(" + health + ")";
        }
    }

    /** The plane: stand-ins by ID, the caster at the origin facing the nearest living enemy. */
    public final class Pens implements Arena {
        final Map<UUID, Stand> stands = new TreeMap<>();
        Stand caster;
        int summoned;
        /** What the arena was told each bolt and line came to: its kind and whom it acts on, or how far off it ended. */
        final List<String> landed = new ArrayList<>();
        final List<Delivery> delivered = new ArrayList<>();

        @Override
        public void landed(final Delivery.Kind kind, final CastRecord record, final List<UUID> on, final Vec3 at) {
            landed.add(kind + " " + (on.isEmpty() ? "at " + Math.round(at.length()) : String.join(" ", on.stream().map(id -> stands.get(id).name).toList())));
        }

        public Stand add(final Stand s) {
            stands.put(s.id, s);
            return s;
        }

        List<Stand> enemies() {
            return stands.values().stream().filter(s -> !s.team && s.alive()).sorted(Comparator.comparingDouble((Stand s) -> s.pos.distanceTo(Vec3.ZERO)).thenComparing(s -> s.id)).toList();
        }

        @Override
        public Optional<Combatant> get(final UUID id) {
            return Optional.ofNullable(stands.get(id));
        }

        @Override
        public List<Combatant> near(final Vec3 at, final double radius) {
            return stands.values().stream().filter(Stand::alive).filter(s -> s.pos.distanceTo(at) <= radius)
                    .sorted(Comparator.comparingDouble((Stand s) -> s.pos.distanceTo(at)).thenComparing(s -> s.id)).map(s -> (Combatant) s).toList();
        }

        private Optional<Vec3> aimOf(final Delivery d) {
            if (d.toward().isPresent()) return get(d.toward().get()).map(Combatant::position);
            final List<Stand> e = enemies();
            return e.isEmpty() ? Optional.empty() : Optional.of(e.get(0).pos);
        }

        /** Every living stand but the shooter (its allies are in the way like anything else) whose centre lies within
         *  {@code half} of the ray from {@code from} along {@code dir}, there or ahead of it and within range, nearest first; none
         *  of those it passes. */
        private List<Stand> along(final Vec3 from, final Vec3 dir, final double range, final double half, final UUID shooter, final Set<UUID> passes) {
            final List<Stand> out = new ArrayList<>();
            for (final Stand s : stands.values()) {
                if (!s.alive() || s.id.equals(shooter) || passes.contains(s.id)) continue;
                final Vec3 rel = s.pos.subtract(from);
                final double t = rel.dot(dir);
                if (t < 0 || t > range) continue;
                final double off = rel.subtract(dir.scale(t)).length();
                if (off <= half) out.add(s);
            }
            out.sort(Comparator.comparingDouble((Stand s) -> s.pos.subtract(from).dot(dir)).thenComparing(s -> s.id));
            return out;
        }

        @Override
        public void deliver(final Delivery d, final Consumer<Landing> landed) {
            delivered.add(d);
            final Stand shooter = stands.get(d.caster());
            final Vec3 from = d.from().orElse(shooter == null ? Vec3.ZERO : shooter.pos);
            final Optional<Vec3> aim = aimOf(d);
            switch (d.kind()) {
                case BURST -> {
                    final Vec3 centre = d.toward().flatMap(this::get).map(Combatant::position).or(d::from).orElse(aim.orElse(from));
                    landed.accept(new Landing(0, near(centre, d.radiusOrWidth()).stream().map(Combatant::id).toList(), centre));
                }
                case LINE -> {
                    if (aim.isEmpty()) return;
                    final Vec3 dir = aim.get().subtract(from).normalize();
                    final List<Stand> hits = along(from, dir, d.range(), d.radiusOrWidth() / 2 + 0.3, d.caster(), d.passes());
                    landed.accept(new Landing(0, hits.stream().map(s -> s.id).toList(), from.add(dir.scale(d.range())), hits.stream().map(s -> s.pos).toList()));
                }
                case BOLT -> {
                    bolts += d.count();
                    if (aim.isEmpty()) return;
                    final Vec3 base = aim.get().subtract(from).normalize();
                    for (int i = 0; i < d.count(); i++) {
                        final double deg = (i - (d.count() - 1) / 2.0) * d.spread();
                        final double rad = Math.toRadians(deg);
                        final Vec3 dir = new Vec3(base.x * Math.cos(rad) - base.z * Math.sin(rad), 0, base.x * Math.sin(rad) + base.z * Math.cos(rad)).normalize();
                        final List<Stand> hit = along(from, dir, d.range(), 0.6, d.caster(), d.passes());
                        final List<UUID> ids = hit.stream().limit(1L + d.pierce()).map(s -> s.id).toList();
                        landed.accept(new Landing(i, ids, ids.isEmpty() ? from.add(dir.scale(d.range())) : stands.get(ids.get(0)).pos));
                    }
                }
            }
        }

        @Override
        public Optional<Vec3> aimPoint(final UUID caster, final double range) {
            final List<Stand> e = enemies();
            return e.isEmpty() ? Optional.empty() : Optional.of(e.get(0).pos);
        }

        @Override
        public Optional<Vec3> aimGround(final UUID caster, final double range) {
            return aimPoint(caster, range).flatMap(this::ground);
        }

        /** The ground is at 0, and looked for 4 blocks down, as in the game. */
        @Override
        public Optional<Vec3> ground(final Vec3 at) {
            return at.y >= 0 && at.y <= 4 ? Optional.of(new Vec3(at.x, 0, at.z)) : Optional.empty();
        }

        /** Bolts let fly so far, and times a place for a summon was looked for; with none, none is made. */
        int bolts;
        int tries;
        boolean noPlace;

        @Override
        public Optional<Combatant> summon(final SummonRequest r) {
            tries++;
            if (noPlace) return Optional.empty();
            final Stand owner = stands.get(r.owner());
            final Stand m = add(new Stand("minion" + summoned++, false, owner == null || owner.team, defs.nature(r.entity(), x -> false), r.health(), 0,
                    owner == null ? Vec3.ZERO : owner.pos.add(1, 0, summoned)));
            m.summon = Optional.of(new Combatant.SummonRecord(r.owner(), r.record(), c("physical"), 0, 0));
            return Optional.of(m);
        }

        @Override
        public void unsummon(final UUID summon) {
            stands.remove(summon);
        }

        @Override
        public Optional<Vec3> move(final UUID who, final double range) {
            final Stand s = stands.get(who);
            if (s == null) return Optional.empty();
            final Vec3 from = s.pos;
            s.pos = s.pos.add(-range, 0, 0);
            return Optional.of(from);
        }

        @Override
        public Optional<Combatant> aim(final Vec3 from, final Set<UUID> exclude, final AimRule rule, final double range, final RandomSource random,
                final Predicate<Combatant> allowed) {
            final List<Stand> c = stands.values().stream().filter(Stand::alive).filter(allowed).filter(s -> !exclude.contains(s.id))
                    .filter(s -> s.pos.distanceTo(from) <= range)
                    .sorted(Comparator.comparingDouble((Stand s) -> s.pos.distanceTo(from)).thenComparing(s -> s.id)).toList();
            if (c.isEmpty()) return Optional.empty();
            return Optional.of(rule == AimRule.RANDOM ? c.get(random.nextInt(c.size())) : c.get(0));
        }
    }

    /** The rule host over TestEnv's allocated level, seeded. */
    public static final class Host implements RuleHost {
        public final List<Outcome> outcomes = new ArrayList<>();
        /** The numbers a display was shown with, in order. */
        public final List<String> numbers = new ArrayList<>();

        @Override public double quantity(final Quantity q, final RuleContext ctx) { return q.value(ctx); }
        @Override public boolean condition(final Condition c, final RuleContext ctx) { return c.test(ctx).passed(); }
        /** What an outcome does when it runs, for a test that needs one to act. */
        public Runnable acts = () -> { };

        @Override public void outcome(final Outcome o, final RuleContext ctx) {
            outcomes.add(o);
            acts.run();
        }
        @Override public RuleContext of(final Combatant c) { return TestEnv.context(); }
        @Override public RuleContext of(final Combatant c, final ResourceLocation number, final double value) {
            numbers.add(number.getPath() + " " + (int) value);
            return TestEnv.context();
        }
        @Override public RuleContext event(final Event e, final UUID bearer) { return TestEnv.context(); }
    }

    /** The defaults with no creature ever broken: what a part does apart from the break. */
    static final Settings NO_BREAK = Settings.DEFAULTS.withBreaks(new Settings.Breaks(1_000_000, 100, 100, 0, 100));

    public final Definitions defs;
    public final Pens pens = new Pens();
    public final Host host = new Host();
    public long tick;
    public Settings settings = Settings.DEFAULTS;
    public final Map<UUID, ChargeBook> books = new HashMap<>();
    public final Map<UUID, Tempo> tempos = new HashMap<>();
    public final Map<UUID, Loadout> loadouts = new HashMap<>();
    public final Battle battle;

    public Harness(final Definitions defs) {
        this(defs, 1L);
    }

    public Harness(final Definitions defs, final long seed) {
        this.defs = defs;
        final Services.Clock clock = () -> tick;
        this.battle = new Battle(defs, () -> settings, new Services.Clocks() {
            @Override public Services.Clock of(final UUID who) { return clock; }
            @Override public Services.Clock game() { return clock; }
        }, new Services.CasterStore() {
            @Override public ChargeBook of(final UUID caster) { return books.computeIfAbsent(caster, k -> new ChargeBook()); }
            @Override public Tempo tempo(final UUID caster) { return tempos.computeIfAbsent(caster, k -> new Tempo()); }
        }, id -> Optional.ofNullable(loadouts.get(id)), pens, host,
                RandomSource.create(seed), Services.Policies.DEFAULTS, id -> Optional.ofNullable(TestEnv.PIECES.get(id)), TestEnv.REREAD);
    }

    /** The caster, a player at the origin. */
    public Stand caster() {
        if (pens.caster == null) pens.caster = pens.add(new Stand("caster", true, true, Nature.NONE, 20, 0, Vec3.ZERO));
        return pens.caster;
    }

    /** An enemy of one of the game's entity types, with the Kind, Types and Species the files give it; null: one they do
     *  not name. */
    public Stand enemy(final String name, final float health, final int armour, final String entity, final Vec3 at) {
        final Stand s = new Stand(name, false, false, entity == null ? Nature.NONE : defs.nature(ResourceLocation.withDefaultNamespace(entity), x -> false), health, armour, at);
        s.hunts = Optional.of(CASTER);
        return pens.add(s);
    }

    /** The caster's ID: {@link #enemy} hunts it, whether or not it stands there yet. */
    static final UUID CASTER = UUID.nameUUIDFromBytes("caster".getBytes(java.nio.charset.StandardCharsets.UTF_8));

    /** Another player, beside the caster's line. */
    public Stand player(final String name, final boolean team, final Vec3 at) {
        return pens.add(new Stand(name, true, team, Nature.NONE, 20, 0, at));
    }

    /** Puts a status on a stand for good, as a fixture's own gift: no cast, no event. */
    public void give(final Stand who, final String status) {
        battle.statuses().apply(who.id, defs.statuses().get(rl(status)), CastRecord.reactive(0, who.id), tick, java.util.OptionalInt.empty());
    }

    /** E1, E2, E4 or the swarm of six E3 (three on the caster's line along +x, three off it), as the slice's pens. */
    public List<Stand> pen(final String which) {
        return switch (which) {
            case "E1" -> List.of(enemy("e1", 20, 2, "zombie", new Vec3(5, 0, 0)));
            case "E2" -> List.of(enemy("e2", 60, 0, "iron_golem", new Vec3(5, 0, 0)));
            case "E4" -> List.of(enemy("e4", 300, 0, "ravager", new Vec3(1.5, 0, 0)));
            case "E3" -> List.of(enemy("e3a", 12, 0, "silverfish", new Vec3(6.5, 0, 0)), enemy("e3b", 12, 0, "silverfish", new Vec3(8, 0, 0)),
                    enemy("e3c", 12, 0, "silverfish", new Vec3(9.5, 0, 0)), enemy("e3d", 12, 0, "silverfish", new Vec3(8, 0, 1.3)),
                    enemy("e3e", 12, 0, "silverfish", new Vec3(8, 0, -1.3)), enemy("e3f", 12, 0, "silverfish", new Vec3(7, 0, 1.6)));
            default -> throw new IllegalArgumentException(which);
        };
    }

    public void loadout(final Stand who, final Loadout l) {
        loadouts.put(who.id, l);
    }

    /** Faces written short: "s1", or "s1+l1" with its glyph. */
    public static List<Loadout.Face> faces(final String... written) {
        final List<Loadout.Face> out = new ArrayList<>();
        for (final String w : written) {
            final int plus = w.indexOf('+');
            out.add(Loadout.Face.of(rl(plus < 0 ? w : w.substring(0, plus)), plus < 0 ? null : rl(w.substring(plus + 1))));
        }
        return out;
    }

    /** A staff of four faces and nothing else. */
    public static Loadout staff(final long version, final List<Loadout.Face> faces) {
        return staff(version, null, null, null, faces);
    }

    /** A whole staff; a curio named o... is a source, r... a result. */
    public static Loadout staff(final long version, final String frame, final String wood, final String enchantment, final List<Loadout.Face> faces,
            final String... curios) {
        final List<ResourceLocation> sources = new ArrayList<>();
        final List<ResourceLocation> results = new ArrayList<>();
        for (final String c : curios) (c.startsWith("o") ? sources : results).add(rl(c));
        return new Loadout(version, Optional.ofNullable(frame).map(Harness::rl), Optional.ofNullable(wood).map(Harness::rl),
                Optional.ofNullable(enchantment).map(Harness::rl), faces, sources, results);
    }

    /** Minions go from creature to creature, standing beside the one each strikes, and the creatures strike back: one minion
     *  bitten for {@code bite} every 40 ticks, the longest standing first. Off, each strikes the nearest and nothing hurts it. */
    public boolean roaming;
    public int bite = 10;

    /** One tick: the battle's tick, and every live minion attacks every 20 ticks: the nearest enemy, or the next in turn. */
    public void step() {
        tick++;
        final List<Stand> minions = pens.stands.values().stream().filter(s -> s.summon.isPresent() && s.alive()).sorted(Comparator.comparingInt(Stand::number)).toList();
        if (tick % 20 == 0) {
            for (final Stand m : minions) {
                final List<Stand> e = pens.enemies();
                if (e.isEmpty()) break;
                final Stand prey = roaming ? e.get((int) ((m.number() + tick / 20) % e.size())) : e.get(0);
                if (roaming) m.pos = prey.pos.add(0.2, 0, 0.2);
                battle.minionHit(m.id, prey.id);
            }
        }
        if (roaming && tick % 40 == 0 && !minions.isEmpty() && !pens.enemies().isEmpty()) bitten(minions.get(0), pens.enemies().get(0));
        battle.tick();
    }

    /** A creature strikes a minion, outside Cantrip: a death is the game's to report. */
    public void bitten(final Stand minion, final Stand by) {
        if (!minion.alive()) return;
        minion.health = Math.max(0, minion.health - bite);
        battle.hurt(minion, Optional.of(by.id), true, bite);
        if (!minion.alive()) battle.died(minion, Optional.of(by.id));
    }

    public void run(final int ticks) {
        for (int i = 0; i < ticks; i++) step();
    }
}
