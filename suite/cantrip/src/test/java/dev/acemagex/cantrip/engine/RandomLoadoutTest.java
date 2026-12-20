package dev.acemagex.cantrip.engine;

import static dev.acemagex.cantrip.engine.Harness.rl;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.Nature;
import dev.acemagex.cantrip.data.Defs;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * The random-loadout test of the contract's 5.7 over the slice: seeded staves (a frame or none, a wood or none, four
 * faces of any spell and any glyph, an enchantment or none, any curios) fought in every pen, every stat and hit checked
 * against an oracle written apart from the engine, and the limits: those that do not scale with damage in every run, the
 * damage limits only in runs without the test-only +50% status. Then the negative controls, each of which must see its
 * guard act. The same fights over a folder of real data are {@link Staves}'s.
 *
 * <p>A break effect is counted on its own row, once for each player, creature and break, and every other free action of one
 * cast is held to ten (the author, 153 C). <b>A cast that kills a minion of the caster's own is allowed play</b> (154 A: "A
 * kill is a kill."): it has limits of its own, the SPENT ones, from the simulator (kills of one's own, `own.js`).
 */
class RandomLoadoutTest {

    /** 2,000, or fewer for the mutants' many runs (`-PcantripQuick`); a release's build always runs them all. */
    static final int LOADOUTS = Integer.getInteger("cantrip.loadouts", 2000);
    static final int TICKS = 600;

    /** The slice's most is 38: S2 on F1 on a broken E2 with a cut. */
    static final int ONE_HIT = 45;
    /** A cast's direct damage is summed over its tick and the five after it: a chain's every link runs a tick later. */
    static final int WINDOW = 5;
    static final int CAST_ON_ONE = 75;
    static final int CAST_ON_ONE_WITH_EFFECTS = 80;
    static final int CAST_LIFE = 85;
    static final int CAST_ON_ALL = 180;
    static final int CAST_ON_ALL_WITH_EFFECTS = 215;
    static final int MINIONS = 220;
    /** Break effects apart: 8 is the most the slice can make while nobody kills their own. */
    static final int FREE_ACTIONS = 10;
    static final int FREE_CASTS = 6;
    /** The same for a cast that kills minions of the caster's own, each just above the worst there is: one S2 + L3 through
     *  every wounded minion its staff can own, at creatures broken, chilled and cut (SliceFiguresTest, the simulator's
     *  `own.js`: 280 on one, 1011 on six, 18 actions, 14 free casts). */
    static final int SPENT_ON_ONE = 300;
    static final int SPENT_LIFE = 300;
    static final int SPENT_ON_ALL = 1050;
    static final int SPENT_ACTIONS = 24;
    static final int SPENT_CASTS = 16;

    private static final Definitions DEFS = EngineRulesTest.with(
            "status", "cantrip_test:test_boost", "{\"format\":1,\"stacking\":\"refresh\",\"duration\":\"permanent\",\"boon\":{\"bonuses\":["
                    + "{\"scope\":\"global\",\"stat\":\"cantrip:damage\",\"percent\":50},{\"scope\":\"global\",\"stat\":\"cantrip:minion_damage\",\"percent\":50}]}}",
            "spell", "cantrip_test:loop_spell", "{\"format\":1,\"tags\":[\"cantrip:physical\"],\"damage_types\":[\"cantrip:physical\"],"
                    + "\"stats\":{\"range\":50,\"max_charges\":99,\"recovery\":0},\"recharge\":\"cantrip_test:heavy\","
                    + "\"cast\":{\"piece\":\"cantrip:burst\",\"radius\":0.5,\"on_hit\":[{\"piece\":\"cantrip:damage\",\"element\":\"cantrip:physical\",\"amount\":100}]}}",
            "spell", "cantrip_test:zap", "{\"format\":1,\"tags\":[],\"damage_types\":[],\"stats\":{\"range\":50,\"max_charges\":99,\"recovery\":0},"
                    + "\"recharge\":\"cantrip_test:heavy\",\"cast\":{\"piece\":\"cantrip:burst\",\"radius\":0.5,\"on_hit\":[{\"piece\":\"cantrip:damage\",\"element\":\"cantrip:physical\",\"amount\":1}]}}",
            "status", "cantrip_test:t_loop", "{\"format\":1,\"duration\":\"permanent\",\"boon\":{\"triggers\":[{\"on\":\"kill\",\"as\":\"caster\",\"include_free\":true,"
                    + "\"do\":[{\"piece\":\"cantrip:cast\",\"spell\":\"cantrip_test:loop_spell\",\"from\":\"target\",\"aim\":\"nearest_enemy\",\"range\":50}]}]}}",
            "status", "cantrip_test:t_bounce", "{\"format\":1,\"duration\":\"permanent\",\"boon\":{\"triggers\":[{\"on\":\"hurt\",\"as\":\"target\",\"include_free\":true,"
                    + "\"do\":[{\"piece\":\"cantrip:damage\",\"element\":\"cantrip:physical\",\"amount\":1,\"to\":\"source\"}]}]}}",
            "glyph", "cantrip_test:l7", "{\"format\":1,\"paths\":\"cantrip_test:glyph_7\"}",
            "pair", "cantrip_test:l7_s5", "{\"format\":1,\"spell\":\"cantrip_test:s5\",\"glyph\":\"cantrip_test:l7\",\"stats\":{\"num_summons\":{\"flat\":7}},"
                    + "\"triggers\":[{\"on\":\"summon_lost\",\"as\":\"owner\",\"include_free\":true,\"do\":[{\"piece\":\"cantrip:burst\",\"radius\":1.5,"
                    + "\"on_hit\":[{\"piece\":\"cantrip:damage\",\"element\":\"cantrip:physical\",\"amount\":30}]}]}]}",
            // Contagion through a trigger (a pulse that applies itself is refused at load: aStatusWhosePulseAppliesItselfIsRefusedAtLoad below).
            "status", "cantrip_test:plague", "{\"format\":1,\"stacking\":\"refresh\",\"duration\":200,\"boon\":{\"triggers\":[{\"on\":\"status_applied\","
                    + "\"as\":\"target\",\"include_free\":true,\"match\":{\"status\":\"cantrip_test:plague\"},\"do\":[{\"piece\":\"cantrip:burst\",\"radius\":2.5,"
                    + "\"on_hit\":[{\"piece\":\"cantrip:status\",\"status\":\"cantrip_test:plague\"}]}]}]}}",
            "spell", "cantrip_test:apply_plague", "{\"format\":1,\"tags\":[],\"damage_types\":[],\"stats\":{\"range\":50,\"max_charges\":99,\"recovery\":0},"
                    + "\"recharge\":\"cantrip_test:heavy\",\"cast\":{\"piece\":\"cantrip:burst\",\"radius\":0.5,\"on_hit\":[{\"piece\":\"cantrip:status\",\"status\":\"cantrip_test:plague\"}]}}");

    // ---- the oracle: written apart from the engine, in long hundredths ----------------------------------------------------

    private static long h(final BigDecimal v) {
        return v.movePointRight(2).longValueExact();
    }

    private static long hDouble(final double v) {
        return Math.round(v * 100);
    }

    private static boolean applies(final Bonus b, final ResourceLocation spell, final Set<ResourceLocation> tags) {
        if (b.scope() == Bonus.Scope.GLOBAL) return true;
        if (b.scope() == Bonus.Scope.SPELL) return spell.equals(b.key());
        return tags.contains(b.key());
    }

    private static long constant(final Amount a) {
        return hDouble(((Amount.Const) a).value());
    }

    /** Every stat of one slot by contract 2.3, independently: Σ percent and Σ flat in hundredths, ceil for whole stats. */
    static Map<ResourceLocation, Long> oracleStats(final Definitions d, final Loadout l, final int slot, final boolean boosted) {
        final Loadout.Face s = l.faces().get(slot);
        final Defs.Spell spell = d.spells().get(s.spell().orElseThrow());
        final Map<ResourceLocation, Long> base = new HashMap<>();
        for (final var e : spell.stats().entrySet()) base.put(e.getKey(), h(e.getValue()));
        base.putIfAbsent(StatDef.RECOVERY, 1000L);
        final Set<ResourceLocation> tags = new LinkedHashSet<>(spell.tags());
        final Map<ResourceLocation, long[]> sums = new HashMap<>();
        if (s.glyph().isPresent()) {
            for (final Defs.Pair g : d.pairs().values()) {
                if (!g.spell().equals(spell.id()) || !g.glyph().equals(s.glyph().get())) continue;
                tags.addAll(g.addTags());
                for (final var e : g.stats().entrySet()) {
                    final long flat = constant(e.getValue().flat());
                    final long pct = constant(e.getValue().percent());
                    if (!base.containsKey(e.getKey())) {
                        base.put(e.getKey(), flat);
                        sums.computeIfAbsent(e.getKey(), k -> new long[2])[0] += pct;
                    } else {
                        final long[] a = sums.computeIfAbsent(e.getKey(), k -> new long[2]);
                        a[0] += pct;
                        a[1] += flat;
                    }
                }
            }
        }
        final List<Bonus> others = new ArrayList<>();
        l.frame().ifPresent(f -> others.addAll(d.frames().get(f).bonuses()));
        l.wood().ifPresent(w -> others.addAll(d.woods().get(w).bonuses()));
        if (boosted) others.addAll(d.statuses().get(rl("test_boost")).boon().bonuses());
        for (final Bonus b : others) {
            if (!applies(b, spell.id(), tags)) continue;
            final long[] a = sums.computeIfAbsent(b.stat(), k -> new long[2]);
            a[0] += constant(b.percent());
            a[1] += constant(b.flat());
        }
        final Map<ResourceLocation, Long> out = new HashMap<>();
        for (final var e : base.entrySet()) {
            final long[] a = sums.getOrDefault(e.getKey(), new long[2]);
            final StatDef def = StatDef.get(e.getKey()).orElseThrow();
            final long n = e.getValue() * (10000 + a[0]) + a[1] * 10000;     // the value × 1,000,000
            long v = def.whole() ? Math.ceilDiv(n, 1_000_000L) * 100 : Math.round(n / 10_000.0);
            if (def.floor() != null) v = Math.max(v, h(def.floor()));
            out.put(e.getKey(), v);
        }
        return out;
    }

    /** A resistance before any break, independently of the engine: the default, every Type's and the Species' value, each
     *  status held once; a Kind's immunity in place of it all; a creature's Physical at most 99. {@code creature}: not a
     *  player, nor one's summon. */
    static int oracleResistance(final Definitions d, final Harness.Stand s, final boolean creature, final ResourceLocation element, final Set<ResourceLocation> held) {
        int r = d.elements().get(element).defaultResistance();
        for (final ResourceLocation st : held) r += d.statuses().get(st).boon().resistances().getOrDefault(element, 0);
        if (!creature) return r;
        for (final ResourceLocation t : s.nature.types()) r += constant(d.types().get(t).resistances().getOrDefault(element, Amount.ZERO)) / 100;
        if (s.nature.species().isPresent()) r += constant(d.species().get(s.nature.species().get()).resistances().getOrDefault(element, Amount.ZERO)) / 100;
        if (s.nature.kind().isPresent()) r = d.kinds().get(s.nature.kind().get()).immunities().getOrDefault(element, r);
        return element.getPath().equals("physical") && r > 99 ? 99 : r;
    }

    /** A creature's break meter, kept apart from the engine's own from what its hits land: a quarter of its health, double on
     *  a weakness, broken for 100 ticks, deaf for 100 more. */
    private static final class Meter {
        long fill;
        long brokenUntil;
        long deafUntil;
        int breaks;
    }

    /**
     * What a landed hit should be after resistance, by the default rule: up (the reference game's, the author's choice of
     * 2026-12-12), written apart from the engine. {@code right} false is the wrong rounding the controls feed in: down.
     */
    static int oracleResisted(final int raw, final int r, final boolean right) {
        final long n = (long) raw * (100 - r);
        return (int) (right ? Math.ceilDiv(n, 100L) : Math.floorDiv(n, 100L));
    }

    // ---- one fight, its records and its checks --------------------------------------------------------------------------

    static final class Run {
        final Harness h;
        final Harness.Stand caster;
        final boolean boosted;
        final List<Battle.HitReport> hits = new ArrayList<>();
        final List<Long> hitTicks = new ArrayList<>();
        final List<Event> events = new ArrayList<>();
        final Map<Long, Integer> actionsPerRoot = new HashMap<>();
        final Map<Long, Battle.Admitted> actions = new HashMap<>();
        final Map<Long, Long> castAt = new HashMap<>();
        final Map<UUID, List<Integer>> held = new HashMap<>();
        final List<String> violations = new ArrayList<>();
        final String name;

        Run(final Definitions d, final long seed, final Loadout l, final boolean boosted, final String name) {
            this.h = new Harness(d, seed);
            this.caster = h.caster();
            this.boosted = boosted;
            this.name = name;
            h.loadout(caster, l);
            if (boosted) h.battle.statuses().apply(caster.id, d.statuses().get(rl("test_boost")), CastRecord.reactive(0, caster.id), 0, OptionalInt.empty());
            h.battle.onHit(r -> { hits.add(r); hitTicks.add(h.tick); resisted(r); });
            h.battle.onEvent(events::add);
            h.battle.onEvent(e -> { if (e.kind() == Model.EventKind.CAST && e.record().paid()) castAt.put(e.record().rootId(), h.tick); });
            h.battle.onEvent(e -> { if (e.kind() == Model.EventKind.SUMMON_MADE) minions.add(e.target().orElseThrow()); });
            h.battle.onEvent(e -> { if (e.kind() == Model.EventKind.BREAK) broken.merge(e.target().orElseThrow(), 1, Integer::sum); });
            h.battle.onEvent(e -> {
                if (e.kind() != Model.EventKind.KILL || e.fields().assist()) return;
                if (minions.contains(e.target().orElseThrow())) spent.add(e.record().rootId());
            });
            h.battle.onAction(a -> {
                if (a.breakEffect()) effect(a);
                else actionsPerRoot.merge(a.action().rootId(), 1, Integer::sum);
                actions.put(a.action().castId(), a);
                ownChain(a);
            });
        }

        private final List<String> againstUp = new ArrayList<>();
        private final List<String> againstDown = new ArrayList<>();

        private final Map<UUID, Meter> meters = new HashMap<>();
        /** Casts that killed a minion of the caster's own. */
        final Set<Long> spent = new java.util.HashSet<>();
        private final Set<UUID> minions = new java.util.HashSet<>();
        private final Map<String, Integer> effects = new HashMap<>();
        /** How often the engine said each creature broke. */
        private final Map<UUID, Integer> broken = new HashMap<>();

        /** The oracle on one hit, at the moment it lands: the statuses the target holds are still those it was judged by; the
         *  break it may have just made is not yet what it was dealt at. */
        private void resisted(final Battle.HitReport r) {
            final Harness.Stand target = h.pens.stands.get(r.target());
            final boolean creature = !target.isPlayer() && target.summon.isEmpty();
            final int whole = oracleResistance(h.defs, target, creature, r.hit().element(), h.battle.statuses().of(r.target()).keySet());
            final Meter m = meters.computeIfAbsent(r.target(), k -> new Meter());
            final boolean broken = creature && h.tick < m.brokenUntil;
            int res = whole;
            if (broken) res = whole < 0 ? whole + whole : (whole - whole % 2) / 2;
            if (!creature) res = Math.min(100, res);
            for (final boolean up : new boolean[] {true, false}) {
                final int expected = oracleResisted(r.raw(), res, up);
                if (expected != r.landed()) (up ? againstUp : againstDown).add(name + ": hit " + r.hit().key() + " landed " + r.landed() + ", the oracle says " + expected);
            }
            if (creature && !broken && h.tick >= m.deafUntil) {
                m.fill += r.landed() * (whole < 0 ? 2L : 1L);
                if (m.fill * 4 >= target.max) {
                    m.fill = 0;
                    m.breaks++;
                    m.brokenUntil = h.tick + 100;
                    m.deafUntil = h.tick + 200;
                }
            }
            if (h.battle.breaks().broken(target.id, h.tick) != (creature && h.tick < m.brokenUntil)) violations.add(name + ": " + target.name + " broken or not, against the oracle's meter");
        }

        /** One effect for each break of each creature: there is one player here. */
        private void effect(final Battle.Admitted a) {
            final UUID on = a.target().orElseThrow();
            if (effects.merge(on + "|" + broken.getOrDefault(on, 0), 1, Integer::sum) > 1) violations.add(name + ": a break effect fired twice on one break");
        }

        /** No curio source twice on the way from a paid cast to an action, followed back through what set each one off. */
        private void ownChain(final Battle.Admitted a) {
            final Set<ResourceLocation> seen = new java.util.HashSet<>();
            for (Battle.Admitted at = a; at != null; at = actions.get(at.event().castId())) {
                if (at.source().isPresent() && !seen.add(at.source().get())) violations.add(name + ": " + at.source().get() + " fired twice in one chain");
            }
        }

        void fight(final int ticks) {
            for (int t = 0; t < ticks; t++) {
                for (int s = 0; s < Loadout.FACES; s++) {
                    if (h.battle.cast(caster, s) == Battle.CastResult.CAST) break;
                }
                h.step();
                for (final Harness.Stand s : h.pens.stands.values()) {
                    if (h.battle.statuses().get(s.id, rl("rooted")).isPresent()) held.computeIfAbsent(s.id, k -> new ArrayList<>()).add((int) h.tick);
                }
                if (t % 50 == 0) charges();
            }
            charges();
        }

        void charges() {
            final Loadout l = h.loadouts.get(caster.id);
            for (int s = 0; s < Loadout.FACES; s++) {
                final Optional<ResolvedSpell> r = h.battle.resolve(caster.id, s);
                if (r.isEmpty()) continue;
                final int max = r.get().whole(StatDef.MAX_CHARGES, 0);
                final int base = h.defs.spells().get(r.get().spell()).stats().get(StatDef.MAX_CHARGES).intValueExact();
                if (max > 18 || max > 2 * base) violations.add(name + ": max charges " + max + " of " + r.get().spell());
                final int cur = h.books.getOrDefault(caster.id, new ChargeBook()).current(r.get().spell(), max);
                if (cur < 0 || cur > max) violations.add(name + ": current charges " + cur + " outside [0, " + max + "]");
            }
        }

        /** Every limit of contract 5.7, and the oracle's answers on the hits: {@code roundUp} false takes the wrong rounding's. */
        List<String> check(final boolean roundUp) {
            violations.removeIf(v -> v.contains("the oracle says"));
            violations.addAll(roundUp ? againstUp : againstDown);
            final Map<Long, Integer> perRootAll = new HashMap<>();
            final Map<Long, Integer> perRootAllEffects = new HashMap<>();
            final Map<String, Integer> perRootTargetLife = new HashMap<>();
            final Map<String, Integer> perRootTargetTick = new HashMap<>();
            final Map<String, Integer> perRootTargetTickEffects = new HashMap<>();
            final Map<Long, Integer> minionPerRoot = new HashMap<>();
            final Map<String, List<Long>> minionTicks = new HashMap<>();
            for (int i = 0; i < hits.size(); i++) {
                final Battle.HitReport r = hits.get(i);
                final boolean minion = r.hit().key().startsWith("minion|");
                final long root = r.hit().record().rootId();
                if (minion) {
                    minionPerRoot.merge(root, r.landed(), Integer::sum);
                    minionTicks.computeIfAbsent(r.hit().key().split("\\|")[1], k -> new ArrayList<>()).add(hitTicks.get(i));
                    continue;
                }
                if (!boosted && r.landed() > ONE_HIT) violations.add(name + ": one hit of " + r.landed() + " > " + ONE_HIT);
                if (!boosted) most("one hit", r.landed());
                if (minions.contains(r.target())) continue;                  // what a spell does to one's own minions is no strength
                perRootTargetLife.merge(root + "|" + r.target(), r.landed(), Integer::sum);
                if (!r.hit().record().periodic() && hitTicks.get(i) - castAt.getOrDefault(root, Long.MIN_VALUE / 2) <= WINDOW) {
                    perRootTargetTickEffects.merge(root + "|" + r.target(), r.landed(), Integer::sum);
                    perRootAllEffects.merge(root, r.landed(), Integer::sum);
                    if (r.hit().record().fromBreak()) continue;
                    perRootTargetTick.merge(root + "|" + r.target(), r.landed(), Integer::sum);
                    perRootAll.merge(root, r.landed(), Integer::sum);
                }
            }
            for (final List<Long> ticks : minionTicks.values()) {
                if (ticks.size() > 20) violations.add(name + ": a minion hit " + ticks.size() + " times > 20");
                for (int i = 1; i < ticks.size(); i++) if (ticks.get(i) - ticks.get(i - 1) < 20) violations.add(name + ": minion hits " + (ticks.get(i) - ticks.get(i - 1)) + " ticks apart");
            }
            if (!boosted) {
                held(perRootTargetTick, "one cast on one target", CAST_ON_ONE, SPENT_ON_ONE);
                held(perRootTargetTickEffects, "one cast on one target with its break effects", CAST_ON_ONE_WITH_EFFECTS, SPENT_ON_ONE);
                held(perRootTargetLife, "one cast over its life on one target", CAST_LIFE, SPENT_LIFE);
                held(perRootAll, "one cast on all targets", CAST_ON_ALL, SPENT_ON_ALL);
                held(perRootAllEffects, "one cast on all targets with its break effects", CAST_ON_ALL_WITH_EFFECTS, SPENT_ON_ALL);
                minionPerRoot.values().forEach(x -> most("minion damage of one cast", x));
                minionPerRoot.forEach((k, v) -> { if (v > MINIONS) violations.add(name + ": minion damage of one cast " + v + " > " + MINIONS); });
            }
            final Map<Long, Integer> freeCasts = new HashMap<>();
            for (final Event e : events) if (e.kind() == Model.EventKind.CAST && !e.record().paid()) freeCasts.merge(e.record().rootId(), 1, Integer::sum);
            held(actionsPerRoot, "free actions from one root", FREE_ACTIONS, SPENT_ACTIONS);
            held(freeCasts, "free casts from one root", FREE_CASTS, SPENT_CASTS);
            // Clarity: never held for more than half a fight, and never again within five seconds of a hold's end.
            held.forEach((who, ticks) -> {
                if (ticks.size() * 2 > h.tick) violations.add(name + ": held " + ticks.size() + " of " + h.tick + " ticks");
                for (int i = 1; i < ticks.size(); i++) {
                    final int gap = ticks.get(i) - ticks.get(i - 1);
                    if (gap > 1 && gap < 101) violations.add(name + ": held again " + gap + " ticks after a hold");
                }
            });
            meters.forEach((who, m) -> { if (m.breaks != broken.getOrDefault(who, 0)) violations.add(name + ": " + broken.getOrDefault(who, 0) + " breaks, the oracle counts " + m.breaks); });
            final Instruments in = h.battle.instruments();
            if (in.budgetDrops() > 0 && spent.isEmpty()) violations.add(name + ": budget drops " + in);
            if (in.maxQueueTicks() > 5) violations.add(name + ": an action waited " + in.maxQueueTicks() + " ticks");
            if (in.nonFiniteCount() > 0) violations.add(name + ": a number that is not finite");
            return violations;
        }

        /** Each cast's number against its limit: the plain one, or, where it killed minions of the caster's own, that line's. */
        private <K> void held(final Map<K, Integer> per, final String what, final int limit, final int spentLimit) {
            per.forEach((k, v) -> {
                final boolean own = spent.contains(k instanceof Long l ? l : Long.valueOf(k.toString().substring(0, k.toString().indexOf('|'))));
                most((own ? "own minions killed: " : "") + what, v);
                if (v > (own ? spentLimit : limit)) violations.add(name + ": " + (own ? "its own minions killed, " : "") + what + ": " + v + " > " + (own ? spentLimit : limit));
            });
        }

        private void most(final String what, final int v) {
            if (v > MOST.getOrDefault(what, new Most(-1, "")).value()) MOST.put(what, new Most(v, name + " " + Staves.parts(h.loadouts.get(caster.id))));
        }

        void checkStats() {
            final Loadout l = h.loadouts.get(caster.id);
            for (int s = 0; s < Loadout.FACES; s++) {
                final Optional<ResolvedSpell> r = h.battle.resolve(caster.id, s);
                if (!l.firstOfItsSpell(s)) {
                    if (r.isPresent()) violations.add(name + ": face " + s + " repeats a spell and still resolved");
                    continue;
                }
                final Map<ResourceLocation, Long> want = oracleStats(h.defs, l, s, boosted);
                for (final var e : want.entrySet()) {
                    final long got = h(r.orElseThrow().exact(e.getKey()).orElseThrow());
                    if (got != e.getValue()) violations.add(name + ": " + l.faces().get(s).spell().get() + " " + e.getKey() + " is " + got + ", the oracle says " + e.getValue());
                }
            }
        }
    }

    /** The most seen of each limited number over the random fights, and by which staff: written out with -PcantripMost. */
    private record Most(int value, String by) { }

    private static final Map<String, Most> MOST = new java.util.TreeMap<>();

    static Loadout randomLoadout(final Random rnd, final long version) {
        final List<Loadout.Face> faces = new ArrayList<>();
        for (int i = 0; i < Loadout.FACES; i++) {
            final String spell = "s" + (1 + rnd.nextInt(6));                            // with replacement: one spell may sit twice
            final int g = rnd.nextInt(7);
            faces.add(Loadout.Face.of(rl(spell), g == 0 ? null : rl("l" + g)));
        }
        final List<String> worn = new ArrayList<>();
        final String[] curios = {"o1", "o2", "o3", "r1", "r2", "r3", "r4"};
        if (rnd.nextInt(5) > 0) for (final String c : curios) for (int k = rnd.nextInt(5); k > 1; k -= 2) worn.add(c);     // some twice
        final int f = rnd.nextInt(3);
        final int w = rnd.nextInt(3);
        final int n = rnd.nextInt(3);
        return Harness.staff(version, f == 0 ? null : "f" + f, w == 0 ? null : "w" + w, n == 0 ? null : "n" + n, faces, worn.toArray(String[]::new));
    }

    static void pen(final Harness h, final String which) {
        // "!": they cannot die, so a full staff's later casts and its long zones are seen too. "~": the minions go from
        // creature to creature and are killed, by what bites them and by their owner's own spells.
        final List<Harness.Stand> there = h.pen(which.substring(0, 2));
        if (which.contains("!")) there.forEach(s -> s.undying = true);
        h.roaming = which.contains("~");
    }

    @Test
    void randomStavesInEveryPen() {
        final List<String> all = new ArrayList<>();
        final String[] pens = {"E1", "E2", "E3", "E4", "E3!", "E4!", "E3~", "E3!~", "E4!~"};
        MOST.clear();
        int breaks = 0;
        int effects = 0;
        int bitten = 0;
        int spent = 0;
        int chains = 0;
        int rooted = 0;
        long hitsChecked = 0;
        int fights = 0;
        for (int seed = 0; seed < LOADOUTS; seed++) {
            final Loadout l = randomLoadout(new Random(seed), 1);
            final boolean boosted = seed % 5 == 0;
            for (final String p : pens) {
                final Run run = new Run(DEFS, seed, l, boosted, "seed " + seed + " " + p + (boosted ? " +50%" : ""));
                pen(run.h, p);
                run.checkStats();
                try {
                    run.fight(TICKS);
                } catch (final RuntimeException e) {
                    throw new AssertionError(run.name + ": " + e, e);
                }
                all.addAll(run.check(true));
                hitsChecked += run.hits.size();
                chains += (int) run.actions.values().stream().filter(a -> a.source().isPresent()).count();
                rooted += run.held.size();
                breaks += run.events.stream().filter(e -> e.kind() == Model.EventKind.BREAK).count();
                effects += run.actions.values().stream().filter(Battle.Admitted::breakEffect).count();
                bitten += run.events.stream().filter(e -> e.kind() == Model.EventKind.SUMMON_LOST && e.fields().reason().equals(Optional.of("killed"))).count();
                spent += run.spent.size();
                fights++;
            }
            if (all.size() > 50) break;
        }
        writeMost(String.format("fights %d, hits %d, breaks %d, break effects %d, minions killed %d, casts that killed their own %d, curio effects %d%n", fights, hitsChecked,
                breaks, effects, bitten, spent, chains));
        // A control on the test itself: a run that compared nothing would pass the same way.
        assertEquals(LOADOUTS * pens.length, fights, "every loadout fought in every pen");
        assertTrue(hitsChecked > 200L * LOADOUTS, "the oracle checked only " + hitsChecked + " hits");
        assertTrue(chains > 5 * LOADOUTS, "only " + chains + " curio effects were seen");
        assertTrue(breaks > 10 * LOADOUTS && effects > 3 * LOADOUTS, "only " + breaks + " breaks and " + effects + " break effects");
        assertTrue(bitten > LOADOUTS && spent > LOADOUTS / 10, "only " + bitten + " minions were killed, and " + spent + " casts killed their own");
        assertTrue(rooted > LOADOUTS / 2, "only " + rooted + " creatures were ever held");
        assertTrue(all.isEmpty(), all.size() + " violation(s), the first:\n" + String.join("\n", all.subList(0, Math.min(25, all.size()))));
    }

    private static void writeMost(final String head) {
        final String to = System.getProperty("cantrip.most", "");
        if (to.isEmpty()) return;
        final StringBuilder s = new StringBuilder(head);
        MOST.forEach((k, m) -> s.append(String.format("%-70s %4d  %s%n", k, m.value(), m.by())));
        try {
            java.nio.file.Files.writeString(java.nio.file.Path.of(to), s.toString());
        } catch (final java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    // ---- negative controls: each must see its guard act ------------------------------------------------------------------

    private static Run loopRun(final Settings settings) {
        final Run run = new Run(DEFS, 1, Harness.staff(1, Harness.faces("loop_spell")), false, "loop");
        run.h.give(run.caster, "t_loop");
        run.h.settings = settings;
        for (int i = 0; i < 30; i++) run.h.enemy("m" + i, 1, 0, null, new Vec3(3 + 2 * i, 0, 0));
        run.h.battle.cast(run.caster, 0);
        run.h.run(60);
        return run;
    }

    @Test
    void aLoopStopsAtTheDepthCapAndTheCeilingCatchesItWhenTheCapIsOff() {
        final Run capped = loopRun(Settings.DEFAULTS);
        assertTrue(capped.h.battle.instruments().drops(Instruments.Drop.DEPTH) >= 1);
        // Each trigger's action is one deeper and its free cast one deeper again: actions at 1 and 3, casts at 2 and 4, the
        // third action (5) dropped.
        assertEquals(List.of(2), capped.actionsPerRoot.values().stream().toList(), "two actions, each casting one deeper, then dropped");
        final Run open = loopRun(new Settings(1000, 1000, 1000, 8, 1000, 600, 100, 60, 20, -100, 8, true));
        assertFalse(open.check(true).isEmpty(), "with the cap off the chain runs on, and the free-action ceiling must catch it");
    }

    @Test
    void twoHurtTriggeredBoonsAnsweringEachOtherStopAtTheCap() {
        final Harness h = new Harness(DEFS);
        final Harness.Stand a = h.caster();
        h.loadout(a, Harness.staff(1, Harness.faces("zap")));
        h.give(a, "t_bounce");
        final Harness.Stand b = h.pens.add(new Harness.Stand("b", true, false, Nature.NONE, 1000, 0, new Vec3(3, 0, 0)));
        b.undying = true;
        a.undying = true;
        h.give(b, "t_bounce");
        final List<Integer> depths = new ArrayList<>();
        h.battle.onAction(x -> depths.add(x.action().depth()));
        h.battle.cast(a, 0);
        h.run(30);
        assertEquals(List.of(1, 2, 3, 4), depths, "each answer one deeper, the fifth dropped");
        assertTrue(h.battle.instruments().drops(Instruments.Drop.DEPTH) >= 1);
    }

    @Test
    void aChainOfMinionDeathsGrowsOneDeeperADeathAndStops() {
        final Harness h = new Harness(DEFS);
        final Harness.Stand c = h.caster();
        h.loadout(c, Harness.staff(1, Harness.faces("s5+l7")));
        final List<Integer> depths = new ArrayList<>();
        final List<CastRecord> cast = new ArrayList<>();
        h.battle.onAction(x -> depths.add(x.action().depth()));
        h.battle.onEvent(e -> { if (e.kind() == Model.EventKind.CAST) cast.add(e.record()); });
        assertEquals(Battle.CastResult.CAST, h.battle.cast(c, 0));
        final List<Harness.Stand> minions = h.pens.stands.values().stream().filter(s -> s.summon.isPresent())
                .sorted(java.util.Comparator.comparingDouble(s -> s.pos.z)).toList();
        assertEquals(8, minions.size());
        minions.get(0).health = 0;
        h.battle.summonLost(minions.get(0).id, Battle.SummonLoss.KILLED, Optional.of(cast.get(0)));
        h.run(20);
        assertEquals(List.of(1, 2, 3, 4), depths);
        assertTrue(h.battle.instruments().drops(Instruments.Drop.DEPTH) >= 1);
    }

    @Test
    void theLimitsCatchACutCountedTwiceAndAHoldWithNoClarity() {
        // Each a data file the writer might get wrong, so the limit is what sees it: a cut three times as deep, and a root whose
        // group leaves almost no clarity.
        final Definitions deep = EngineRulesTest.with("status", "cantrip_test:cut_l", "{\"format\":1,\"stacking\":\"refresh\",\"duration\":100,\"boon\":{\"resistances\":{\"cantrip:lightning\":-75}}}");
        final Run cut = new Run(deep, 1, Harness.staff(1, "f1", null, null, Harness.faces("s3", "s2"), "o1", "r1", "r2"), false, "deep cut");
        pen(cut.h, "E2!");
        cut.fight(TICKS);
        assertTrue(cut.check(true).stream().anyMatch(v -> v.contains("one hit of 53 > 45")), cut.violations.toString());
        final Definitions brief = EngineRulesTest.with("status", "cantrip:clear_of_holds", "{\"format\":1,\"duration\":10,\"controls\":[{\"blocks\":\"cantrip:immobilize\"}]}");
        final Run hold = new Run(brief, 1, Harness.staff(1, Harness.faces("s4+l6")), false, "no clarity");
        pen(hold.h, "E1!");
        hold.fight(150);
        assertTrue(hold.check(true).stream().anyMatch(v -> v.contains("held again")), hold.violations.toString());
        assertTrue(hold.violations.stream().anyMatch(v -> v.contains(" of 150 ticks")), hold.violations.toString());
    }

    @Test
    void aContagiousStatusStopsSpreadingAtTheDepthCap() {
        final Harness h = new Harness(DEFS);
        final Harness.Stand c = h.caster();
        h.loadout(c, Harness.staff(1, Harness.faces("apply_plague")));
        final List<Harness.Stand> crowd = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            final Harness.Stand s = h.enemy("p" + i, 100, 0, null, new Vec3(2 + 2 * i, 0, 0));
            s.undying = true;
            crowd.add(s);
        }
        h.battle.cast(c, 0);
        h.run(30);
        assertTrue(h.battle.instruments().drops(Instruments.Drop.DEPTH) >= 1, "the spread meets the depth cap");
        // every application carries its record; none may be deeper than the cap
        final Set<UUID> reached = new java.util.HashSet<>();
        for (final Harness.Stand s : crowd) {
            h.battle.statuses().get(s.id, rl("plague")).ifPresent(a -> { reached.add(s.id); assertTrue(a.oldest().record().depth() <= 4); });
        }
        assertEquals(5, reached.size(), "the first stand-in at depth 0 and four more, one deeper each, then the cap");
    }

    @Test
    void aStatusWhosePulseAppliesItselfIsRefusedAtLoad() {
        // Named in full, and by a bare name the status piece reads as cantrip:<name>.
        for (final String[] c : new String[][] {{"cantrip_test:contagious", "cantrip_test:contagious"}, {"cantrip:contagious", "contagious"}}) {
            final var files = TestEnv.sliceFiles();
            TestEnv.put(files, "status", c[0], "{\"format\":1,\"stacking\":\"refresh\",\"duration\":200,\"pulse\":{\"every\":10,"
                    + "\"do\":[{\"piece\":\"cantrip:burst\",\"radius\":2.5,\"on_hit\":[{\"piece\":\"cantrip:status\",\"status\":\"" + c[1] + "\"}]}]}}");
            final List<String> refused = dev.acemagex.cantrip.data.DataReader.read(files, TestEnv.env()).definitions().refused();
            assertEquals(1, refused.size(), String.join("\n", refused));
            assertTrue(refused.get(0).contains("applies " + c[0] + " itself"), refused.get(0));
        }
    }

    @Test
    void twoHurtBoonsBouncingThroughANonCantripHurtStopAtTheCap() {
        // B6: b's answer is a Cantrip hit on a; a's answer is a hurt from outside Cantrip (a thorns-like bounce), reported by
        // the game within the link window, so it carries the chain's record one deeper and the chain still meets the cap.
        final Harness h = new Harness(DEFS);
        final Harness.Stand a = h.caster();
        final Harness.Stand b = h.pens.add(new Harness.Stand("b", true, false, Nature.NONE, 1000, 0, new Vec3(3, 0, 0)));
        a.undying = true;
        b.undying = true;
        h.loadout(a, Harness.staff(1, Harness.faces("zap")));
        h.give(b, "t_bounce");
        final List<Integer> depths = new ArrayList<>();
        h.battle.onAction(x -> depths.add(x.action().depth()));
        h.battle.onEvent(e -> {
            // The outside bounce: each Cantrip hit on a is answered by the game hurting b, caused by a.
            if (e.kind() == Model.EventKind.HIT && e.target().equals(Optional.of(a.id))) h.battle.hurt(b, Optional.of(a.id), true, 1);
        });
        h.battle.cast(a, 0);
        h.run(30);
        assertEquals(List.of(1, 3), depths, "b answers at 1; the outside hurt is linked one deeper (2); b answers at 3; the next hurt is 4 and its answer (5) drops");
        assertTrue(h.battle.instruments().drops(Instruments.Drop.DEPTH) >= 1);
    }

    @Test
    void theOracleCatchesAMultiplyingResolverAndARoundDown() {
        // A resolver that multiplies percents: S1 on F1 and W1 is 6 × 1.5 × 1.25 = 11.25, up to 12, where the sum gives ⌈6 × 1.75⌉ = 11.
        final Loadout l = Harness.staff(1, "f1", "w1", null, Harness.faces("s1"));
        final long oracle = oracleStats(DEFS, l, 0, false).get(StatDef.DAMAGE);
        final long multiplied = (long) Math.ceil(6 * 1.5 * 1.25) * 100;
        assertTrue(oracle != multiplied, "the oracle tells a multiplying resolver apart");
        assertEquals(1100, oracle);
        // The wrong rounding: S3's 7 Ice on E2 (Ice 50) is 3.5, which the default rule takes up to 4; down, 3.
        final Run run = new Run(DEFS, 1, Harness.staff(1, Harness.faces("s3")), false, "round");
        run.h.pen("E2");
        run.h.battle.cast(run.caster, 0);
        run.h.run(2);
        assertTrue(run.check(true).isEmpty());
        final Run down = new Run(DEFS, 1, Harness.staff(1, Harness.faces("s3")), false, "down");
        down.h.pen("E2");
        down.h.battle.cast(down.caster, 0);
        down.h.run(2);
        assertFalse(down.check(false).isEmpty(), "rounding down disagrees with the engine");
        // And the engine set to round toward zero: the oracle's default rule then disagrees, so the setting is really read.
        final Run engineDown = new Run(DEFS, 1, Harness.staff(1, Harness.faces("s3")), false, "engine down");
        engineDown.h.settings = Settings.DEFAULTS.withRounding(Rounding.TOWARD_ZERO);
        engineDown.h.pen("E2");
        engineDown.h.battle.cast(engineDown.caster, 0);
        engineDown.h.run(2);
        // check() adds to one list per run, so the check that must come back empty goes first.
        final List<String> downViolations = List.copyOf(engineDown.check(false));
        assertTrue(downViolations.isEmpty(), "an engine set toward zero agrees with rounding down (the same for a hit): " + downViolations);
        assertFalse(engineDown.check(true).isEmpty(), "and lands 3 where the default rule says 4");
    }
}
