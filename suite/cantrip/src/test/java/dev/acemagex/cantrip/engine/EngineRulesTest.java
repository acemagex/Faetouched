package dev.acemagex.cantrip.engine;

import static dev.acemagex.cantrip.engine.Harness.rl;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.data.DataReader;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.Nature;
import dev.acemagex.cantrip.data.Defs;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** One test per rule of the contract's section 2 (sketch 11), on the slice and a few fixture files read by the real reader. */
class EngineRulesTest {

    /** The slice and these fixtures (kind, id, json), read; nothing may be refused. */
    static Definitions with(final String... kindIdJson) {
        final var files = TestEnv.sliceFiles();
        for (int i = 0; i < kindIdJson.length; i += 3) TestEnv.put(files, kindIdJson[i], kindIdJson[i + 1], kindIdJson[i + 2]);
        final DataReader.Result r = DataReader.read(files, TestEnv.env());
        assertTrue(r.definitions().refused().isEmpty(), String.join("\n", r.definitions().refused()));
        return r.definitions();
    }

    /** A spell that lays one status (or wards) on the aimed target by a small burst, free of recovery and cooldown. */
    private static String applying(final String onHit) {
        return "{\"format\":1,\"tags\":[],\"damage_types\":[],\"stats\":{\"range\":20,\"max_charges\":99,\"recovery\":0},"
                + "\"recharge\":\"cantrip_test:heavy\",\"cast\":{\"piece\":\"cantrip:burst\",\"radius\":0.5,\"on_hit\":[" + onHit + "]}}";
    }

    /** A wide burst that casts "poke" for free from each it hits. */
    private static String freeCast(final String settings) {
        return applying("{\"piece\":\"cantrip:cast\",\"spell\":\"cantrip_test:poke\"," + settings + "}").replace("\"radius\":0.5", "\"radius\":3");
    }

    private static final Definitions DEFS = with(
            "status", "cantrip_test:blunt", "{\"format\":1,\"stacking\":\"refresh\",\"duration\":100,\"boon\":{\"triggers\":[{\"on\":\"hit_pre\",\"as\":\"target\","
                    + "\"include_free\":true,\"do\":[{\"piece\":\"cantrip:modify_hit\",\"percent\":-100}]}]}}",
            "status", "cantrip_test:veto", "{\"format\":1,\"stacking\":\"refresh\",\"duration\":100,\"boon\":{\"triggers\":[{\"on\":\"hit_pre\",\"as\":\"target\","
                    + "\"include_free\":true,\"do\":[{\"piece\":\"cantrip:modify_hit\",\"cancel\":true}]}]}}",
            "spell", "cantrip_test:apply_veto", applying("{\"piece\":\"cantrip:status\",\"status\":\"cantrip_test:veto\"}"),
            "status", "cantrip_test:mark", "{\"format\":1,\"stacking\":\"refresh\",\"duration\":100,\"boon\":{\"redirect\":{\"status\":\"cantrip_test:mark\"}}}",
            "status", "cantrip_test:shown", "{\"format\":1,\"stacking\":\"stack\",\"max_stacks\":3,\"duration\":20,\"show\":{\"on_start\":[],\"on_change\":[],\"on_end\":[]}}",
            "spell", "cantrip_test:apply_blunt", applying("{\"piece\":\"cantrip:status\",\"status\":\"cantrip_test:blunt\"}"),
            "spell", "cantrip_test:apply_mark", applying("{\"piece\":\"cantrip:status\",\"status\":\"cantrip_test:mark\"}"),
            "spell", "cantrip_test:apply_shown", applying("{\"piece\":\"cantrip:status\",\"status\":\"cantrip_test:shown\"}"),
            "spell", "cantrip_test:apply_ward", applying("{\"piece\":\"cantrip:ward\",\"amount\":1}"),
            "tag", "cantrip_test:y_heal", "{\"format\":1,\"kind\":\"creature_type\"}",
            "type", "cantrip_test:y_heal", "{\"format\":1,\"entities\":[\"minecraft:blaze\"],\"resistances\":{\"cantrip:fire\":150}}",
            "frame", "cantrip_test:f_fireproof", "{\"format\":1,\"pattern\":\"cantrip_test:p\",\"resistances\":{\"cantrip:fire\":150}}",
            "wood", "cantrip_test:w_fireproof", "{\"format\":1,\"logs\":[\"minecraft:crimson_stem\"],\"resistances\":{\"cantrip:fire\":50}}",
            // The prefixed event name, as the contract writes it; t_struck uses the bare one.
            "status", "cantrip_test:t_hurt", "{\"format\":1,\"duration\":\"permanent\",\"boon\":{\"triggers\":[{\"on\":\"cantrip:hurt\",\"as\":\"target\","
                    + "\"include_free\":true,\"do\":[{\"piece\":\"cantrip:ward\",\"amount\":1}]}]}}",
            "status", "cantrip_test:t_struck", "{\"format\":1,\"duration\":\"permanent\",\"boon\":{\"triggers\":[{\"on\":\"hurt\",\"as\":\"target\","
                    + "\"match\":{\"source_living\":true},\"cooldown\":200,\"include_free\":true,\"do\":[{\"piece\":\"cantrip:ward\",\"amount\":1}]}]}}",
            "status", "cantrip_test:t_fresh", "{\"format\":1,\"duration\":\"permanent\",\"boon\":{\"triggers\":[{\"on\":\"status_applied\","
                    + "\"match\":{\"status\":\"cantrip_test:chill\",\"fresh\":true},\"do\":[{\"piece\":\"cantrip:damage\",\"element\":\"cantrip:lightning\",\"amount\":4}]}]}}",
            "status", "cantrip_test:t_charges", "{\"format\":1,\"duration\":\"permanent\",\"boon\":{\"bonuses\":[{\"scope\":\"global\",\"stat\":\"max_charges\",\"flat\":2}]}}",
            "status", "cantrip_test:t_near", "{\"format\":1,\"duration\":\"permanent\",\"boon\":{\"triggers\":[{\"on\":\"hit\",\"as\":\"near\","
                    + "\"range\":6,\"do\":[{\"piece\":\"cantrip:ward\",\"amount\":1}]}]}}",
            "status", "cantrip_test:fireproof", "{\"format\":1,\"duration\":\"permanent\",\"boon\":{\"resistances\":{\"cantrip:fire\":150}}}",
            "status", "cantrip_test:rep", "{\"format\":1,\"stacking\":\"replace\",\"duration\":100}",
            "spell", "cantrip_test:apply_rep", applying("{\"piece\":\"cantrip:status\",\"status\":\"cantrip_test:rep\"}"),
            "status", "cantrip_test:fire_weak", "{\"format\":1,\"stacking\":\"refresh\",\"duration\":200,\"boon\":{\"resistances\":{\"cantrip:fire\":-25}}}",
            "spell", "cantrip_test:apply_fire_weak", applying("{\"piece\":\"cantrip:status\",\"status\":\"cantrip_test:fire_weak\"}"),
            "status", "cantrip_test:fire_weak_stacking", "{\"format\":1,\"stacking\":\"stack\",\"max_stacks\":3,\"duration\":200,\"boon\":{\"resistances\":{\"cantrip:fire\":-25}}}",
            "spell", "cantrip_test:apply_fire_weak_stacking", applying("{\"piece\":\"cantrip:status\",\"status\":\"cantrip_test:fire_weak_stacking\"}"),
            "tag", "cantrip_test:y_tough", "{\"format\":1,\"kind\":\"creature_type\"}",
            "type", "cantrip_test:y_tough", "{\"format\":1,\"entities\":[\"minecraft:husk\"],\"resistances\":{\"cantrip:physical\":1}}",
            "spell", "cantrip_test:poke", applying("{\"piece\":\"cantrip:damage\",\"element\":\"cantrip:physical\",\"amount\":1}"),
            "spell", "cantrip_test:mend", applying("{\"piece\":\"cantrip:heal\",\"amount\":2.5}"),
            "status", "cantrip_test:rep_shown", "{\"format\":1,\"stacking\":\"replace\",\"duration\":100,\"show\":{\"on_start\":[],\"on_change\":[],\"on_end\":[]}}",
            "spell", "cantrip_test:apply_rep_shown", applying("{\"piece\":\"cantrip:status\",\"status\":\"cantrip_test:rep_shown\"}"),
            "spell", "cantrip_test:self_rep", "{\"format\":1,\"tags\":[],\"damage_types\":[],\"stats\":{\"max_charges\":99,\"recovery\":0},"
                    + "\"recharge\":\"cantrip_test:heavy\",\"cast\":{\"piece\":\"cantrip:self\",\"do\":[{\"piece\":\"cantrip:status\",\"status\":\"cantrip_test:rep\"}]}}",
            "spell", "cantrip_test:burst_self", "{\"format\":1,\"tags\":[],\"damage_types\":[],\"stats\":{\"range\":20,\"max_charges\":99,\"recovery\":0},"
                    + "\"recharge\":\"cantrip_test:heavy\",\"cast\":{\"piece\":\"cantrip:burst\",\"radius\":3,\"on_hit\":[{\"piece\":\"cantrip:self\","
                    + "\"do\":[{\"piece\":\"cantrip:status\",\"status\":\"cantrip_test:rep\"}]}]}}",
            "spell", "cantrip_test:selfcast", applying("{\"piece\":\"cantrip:cast\",\"spell\":\"cantrip_test:selfcast\",\"from\":\"target\"}"),
            "spell", "cantrip_test:again", freeCast("\"range\":12"),
            "spell", "cantrip_test:shot", "{\"format\":1,\"tags\":[],\"damage_types\":[],\"stats\":{\"range\":20,\"max_charges\":99},\"recharge\":\"cantrip_test:heavy\","
                    + "\"cast\":{\"piece\":\"cantrip:bolt\",\"on_hit\":[{\"piece\":\"cantrip:damage\",\"element\":\"cantrip:physical\",\"amount\":7}]}}",
            "spell", "cantrip_test:ray", "{\"format\":1,\"tags\":[],\"damage_types\":[],\"stats\":{\"range\":20,\"max_charges\":99},\"recharge\":\"cantrip_test:heavy\","
                    + "\"cast\":{\"piece\":\"cantrip:line\",\"on_hit\":[{\"piece\":\"cantrip:damage\",\"element\":\"cantrip:physical\",\"amount\":7}]}}",
            "spell", "cantrip_test:again_shot", freeCast("\"range\":12").replace(":poke", ":shot"),
            "spell", "cantrip_test:again_ray", freeCast("\"range\":12").replace(":poke", ":ray"),
            "spell", "cantrip_test:again_shot_there", freeCast("\"aim\":\"at_target\",\"from\":\"target\"").replace(":poke", ":shot"),
            "spell", "cantrip_test:again_point", freeCast("\"from\":\"point\""),
            "spell", "cantrip_test:again_caster", freeCast("\"from\":\"caster\""),
            "spell", "cantrip_test:again_same", freeCast("\"aim\":\"at_target\",\"range\":1"),
            "spell", "cantrip_test:again_there", freeCast("\"aim\":\"at_target\",\"from\":\"target\""),
            "spell", "cantrip_test:again_self", "{\"format\":1,\"tags\":[],\"damage_types\":[],\"stats\":{\"max_charges\":99,\"recovery\":0},\"recharge\":\"cantrip_test:heavy\","
                    + "\"cast\":{\"piece\":\"cantrip:self\",\"do\":[{\"piece\":\"cantrip:cast\",\"spell\":\"cantrip_test:poke\",\"aim\":\"at_target\"}]}}",
            "spell", "cantrip_test:spread_blunt", "{\"format\":1,\"tags\":[],\"damage_types\":[],\"stats\":{\"range\":20,\"max_charges\":99,\"recovery\":0},"
                    + "\"recharge\":\"cantrip_test:heavy\",\"cast\":{\"piece\":\"cantrip:burst\",\"radius\":3,\"on_hit\":["
                    + "{\"piece\":\"cantrip:status\",\"status\":\"cantrip_test:blunt\"}]}}",
            "spell", "cantrip_test:hop", "{\"format\":1,\"tags\":[],\"damage_types\":[],\"stats\":{\"max_charges\":99,\"recovery\":0},"
                    + "\"recharge\":\"cantrip_test:heavy\",\"cast\":{\"piece\":\"cantrip:blink\",\"range\":4}}");

    private static final class F {
        final Harness h = new Harness(DEFS);
        final Harness.Stand caster = h.caster();
        final List<Battle.HitReport> hits = new ArrayList<>();
        final List<Event> events = new ArrayList<>();
        final List<CastRecord> actions = new ArrayList<>();
        long version = 1;
        int dummies;

        /** A staff of these spells and glyphs, its bearer holding these fixture statuses for good. */
        F(final List<String> spells, final List<String> glyphs, final String... statuses) {
            final List<Loadout.Face> faces = new ArrayList<>();
            for (int i = 0; i < spells.size(); i++) faces.add(Loadout.Face.of(rl(spells.get(i)), glyphs.size() > i && glyphs.get(i) != null ? rl(glyphs.get(i)) : null));
            h.loadout(caster, Harness.staff(version++, faces));
            for (final String s : statuses) h.give(caster, s);
            h.battle.onHit(hits::add);
            h.battle.onEvent(events::add);
            h.battle.onAction(a -> actions.add(a.action()));
        }

        /** One that takes every blow. A stand is known by its name, so a second one gets a name of its own. */
        Harness.Stand dummy(final String kind, final Vec3 at) {
            final Harness.Stand d = h.enemy(dummies++ == 0 ? "dummy" : "dummy " + dummies, 1000, 0, kind, at);
            d.undying = true;
            return d;
        }

        long count(final Model.EventKind k) {
            return events.stream().filter(e -> e.kind() == k).count();
        }
    }

    private static List<String> none() {
        return List.of();
    }

    // ---- the damage function ---------------------------------------------------------------------------------------------

    @Test
    void aZoneHitsOncePerPulse() {
        final F f = new F(List.of("s4"), none());
        f.dummy("zombie", new Vec3(5, 0, 0));
        f.h.battle.cast(f.caster, 0);
        f.h.run(200);
        assertEquals(8, f.hits.size(), "160 ticks of 20-tick pulses");
    }

    @Test
    void aTargetTakesAtMostTheCapOfHitsATick() {
        final F f = new F(List.of("s1"), List.of("l1"));
        f.h.settings = new Settings(4, 48, 24, 2, 64, 600, 100, 60, 20, -100, 8, true);
        f.dummy(null, new Vec3(1.5, 0, 0));
        f.h.battle.cast(f.caster, 0);
        assertEquals(2, f.hits.size());
        assertEquals(1, f.h.battle.instruments().drops(Instruments.Drop.TARGET_TICK_CAP));
    }

    @Test
    void aRedirectRestartsAtItsNewTargetAndSparesTheCaster() {
        final F f = new F(List.of("s1", "apply_mark"), none());
        f.dummy(null, new Vec3(5, 0, 0));
        assertEquals(Battle.CastResult.CAST, f.h.battle.cast(f.caster, 1));
        f.h.step();
        assertEquals(Battle.CastResult.CAST, f.h.battle.cast(f.caster, 0));
        assertTrue(f.hits.isEmpty(), "the mark's applier is the caster, spared");
        assertTrue(f.h.battle.instruments().drops(Instruments.Drop.SPARED) >= 1);
    }

    @Test
    void zeroAfterHitPreSpendsNoWard() {
        final F f = new F(List.of("s1", "apply_blunt", "apply_ward"), none());
        final Harness.Stand d = f.dummy(null, new Vec3(5, 0, 0));
        f.h.battle.cast(f.caster, 1);
        f.h.battle.cast(f.caster, 2);
        f.h.battle.cast(f.caster, 0);
        assertTrue(f.hits.isEmpty());
        assertEquals(1, f.h.battle.statuses().wards(d.id));
        assertEquals(List.of("hit_pre"), f.events.stream().filter(e -> e.kind() == Model.EventKind.RESISTED)
                .map(e -> e.fields().reason().orElse("?")).toList(), "a hit_pre zero fires resisted, not silence");
    }

    @Test
    void hitsRoundUpAndHealsTowardZeroByDefault() {
        final Rounding z = Rounding.TOWARD_ZERO;
        final Rounding up = Rounding.UP;
        assertEquals(up, Settings.DEFAULTS.rounding(), "the reference game's rule is the default (the author, 2026-12-12)");
        assertEquals(2, DamageFunction.lands(3, 50, 0, up), "3 at 50% is 1.5: up, 2");
        assertEquals(1, DamageFunction.lands(3, 50, 0, z), "the optional mode: 1");
        assertEquals(0, DamageFunction.lands(1, 1, 0, z), "a 1 against any resistance above 0 lands nothing");
        assertEquals(1, DamageFunction.lands(1, 1, 0, up));
        assertEquals(1, DamageFunction.heals(3, 150), "3 at 150% heals 1: a heal rounds toward zero (a floor would heal 2)");
        assertEquals(3, DamageFunction.heals(7, 150), "7 at 150% heals 3");
        assertEquals(0, DamageFunction.heals(3, 125), "3 at 125% heals nothing");
        assertEquals(5, DamageFunction.heals(10, 150));
        assertEquals(0, DamageFunction.heals(10, 100), "immune, not healed");
        assertEquals(0, DamageFunction.lands(10, 150, 50, up), "and past 100 nothing lands, whatever the percents");
        assertEquals(0, DamageFunction.lands(1, 0, -1, z), "any negative percent on a 1");
        assertEquals(4, DamageFunction.lands(5, 0, -10, z));
        assertEquals(1, DamageFunction.lands(1, 0, 25, z));
        assertEquals(2, DamageFunction.lands(1, 0, 25, up));
        assertEquals(0, DamageFunction.lands(5, 0, -150, up), "never below 0");
    }

    @Test
    void underRoundingTowardZeroAHitTooSmallToGetThroughFiresResisted() {
        final F f = new F(List.of("poke"), none());
        f.dummy("husk", new Vec3(5, 0, 0));
        f.h.battle.cast(f.caster, 0);
        assertEquals(List.of(1), f.hits.stream().map(Battle.HitReport::resisted).toList(), "a control: by default 0.99 rounds up to 1");
        f.hits.clear();
        f.events.clear();
        f.h.settings = Settings.DEFAULTS.withRounding(Rounding.TOWARD_ZERO);
        f.h.run(10);
        f.h.battle.cast(f.caster, 0);
        assertTrue(f.hits.isEmpty(), "toward zero, 1 Physical at 1% is 0.99: nothing lands");
        assertEquals(List.of("resistance"), f.events.stream().filter(e -> e.kind() == Model.EventKind.RESISTED)
                .map(e -> e.fields().reason().orElse("?")).toList());
    }

    @Test
    void aHealPieceHealsWholePointsByTheRule() {
        final F f = new F(List.of("mend"), none());
        final Harness.Stand d = f.h.enemy("hurt", 20, 0, null, new Vec3(5, 0, 0));
        d.health = 10;
        f.h.battle.cast(f.caster, 0);
        assertEquals(13, d.health, 1e-6, "a written 2.5 heals 3, up as a stat is");
        f.h.settings = Settings.DEFAULTS.withRounding(Rounding.TOWARD_ZERO);
        f.h.run(10);
        f.h.battle.cast(f.caster, 0);
        assertEquals(15, d.health, 1e-6, "toward zero it heals 2");
    }

    @Test
    void aCancelledHitFiresResistedWithItsReason() {
        final F f = new F(List.of("s1", "apply_veto", "apply_ward"), none());
        final Harness.Stand d = f.dummy(null, new Vec3(5, 0, 0));
        f.h.battle.cast(f.caster, 1);
        f.h.battle.cast(f.caster, 2);
        f.h.battle.cast(f.caster, 0);
        assertTrue(f.hits.isEmpty());
        assertEquals(1, f.h.battle.statuses().wards(d.id), "a cancel spends no ward");
        assertEquals(List.of("cancelled"), f.events.stream().filter(e -> e.kind() == Model.EventKind.RESISTED)
                .map(e -> e.fields().reason().orElse("?")).toList());
    }

    @Test
    void aWardStopsOneWholeHit() {
        final F f = new F(List.of("s1", "apply_ward"), none());
        final Harness.Stand d = f.dummy(null, new Vec3(5, 0, 0));
        f.h.battle.cast(f.caster, 1);
        f.h.battle.cast(f.caster, 0);
        assertTrue(f.hits.isEmpty());
        assertEquals(0, f.h.battle.statuses().wards(d.id));
        assertEquals(1, f.count(Model.EventKind.WARD_LOST));
        f.h.run(10);
        f.h.battle.cast(f.caster, 0);
        assertEquals(1, f.hits.size());
    }

    @Test
    void aResistancePast100HealsByTheSameFormulaAndSpendsNoWard() {
        final F f = new F(List.of("s1", "apply_ward"), none());
        final Harness.Stand d = f.h.enemy("healer", 20, 0, "blaze", new Vec3(5, 0, 0));
        d.health = 10;
        f.h.battle.cast(f.caster, 1);
        f.h.run(10);
        f.h.battle.cast(f.caster, 0);
        assertTrue(f.hits.isEmpty(), "a heal is not a hit");
        assertEquals(13, d.health, 1e-6, "6 Fire at 150%: ⌈6 × −50 / 100⌉ = −3, a heal of 3");
        assertEquals(1, f.count(Model.EventKind.HEALED));
        assertEquals(1, f.h.battle.statuses().wards(d.id), "no ward spent on a heal");
    }

    @Test
    void aPlayerIsHeldAtImmunityByDefault() {
        final F f = new F(List.of("s1"), none());
        final Harness.Stand p = f.h.pens.add(new Harness.Stand("rival", true, false, Nature.NONE, 20, 0, new Vec3(5, 0, 0)));
        f.h.loadout(p, Harness.staff(1, "f_fireproof", "w_fireproof", null, List.of()));
        assertEquals(100, f.h.battle.ownResistance(p, rl("cantrip:fire")), "and is shown at 100");
        f.h.loadout(p, Harness.staff(2, null, "w_fireproof", null, List.of()));
        assertEquals(50, f.h.battle.ownResistance(p, rl("cantrip:fire")), "what the staff gives, whatever they gave before");
        f.h.loadout(p, Harness.staff(3, "f_fireproof", "w_fireproof", null, List.of()));
        p.health = 10;
        f.h.battle.cast(f.caster, 0);
        assertEquals(10, p.health, 1e-6, "200% on a player counts as 100: immune, not healed");
        assertEquals(1, f.count(Model.EventKind.RESISTED));
    }

    @Test
    void onlyAPlayersTotalIsCapped() {
        final F f = new F(List.of("s1", "apply_fire_weak"), none());
        final Harness.Stand p = f.h.pens.add(new Harness.Stand("rival", true, false, Nature.NONE, 20, 0, new Vec3(5, 0, 0)));
        f.h.loadout(p, Harness.staff(1, "f_fireproof", "w_fireproof", null, List.of()));
        p.health = 10;
        f.h.battle.cast(f.caster, 0);
        assertEquals(10, p.health, 1e-6, "a control: 200 from the frame and the wood is held at 100, immune");
        f.h.run(10);                                                              // past s1's recovery
        assertEquals(Battle.CastResult.CAST, f.h.battle.cast(f.caster, 1));
        assertTrue(f.h.battle.statuses().get(p.id, rl("fire_weak")).isPresent(), "the weakness landed");
        f.h.run(60);
        assertEquals(Battle.CastResult.CAST, f.h.battle.cast(f.caster, 0));
        assertEquals(10, p.health, 1e-6, "only the total is capped (the author, 2026-12-12): 200 − 25 = 175, held at 100, immune; cutting the staff's part first would let 2 land");
        assertEquals(2, f.events.stream().filter(e -> e.kind() == Model.EventKind.RESISTED && e.target().equals(Optional.of(p.id))).count(),
                "both Fire casts reached the rival and were resisted, not missed");
    }

    @Test
    void aStackingWeaknessCountsOnceWhateverItsStacks() {
        final F f = new F(List.of("s1", "apply_fire_weak_stacking"), none());
        final Harness.Stand d = f.dummy(null, new Vec3(5, 0, 0));
        assertEquals(Battle.CastResult.CAST, f.h.battle.cast(f.caster, 1));
        f.h.run(10);
        assertEquals(Battle.CastResult.CAST, f.h.battle.cast(f.caster, 1));
        assertEquals(2, f.h.battle.statuses().get(d.id, rl("fire_weak_stacking")).orElseThrow().stacks().size(), "a control: two stacks held");
        f.h.run(10);
        f.hits.clear();
        assertEquals(Battle.CastResult.CAST, f.h.battle.cast(f.caster, 0));
        assertEquals(List.of(8), f.hits.stream().map(Battle.HitReport::resisted).toList(),
                "−25 once: ⌈6 × 125 / 100⌉ = 8; −50 for two stacks would be 9");
    }

    @Test
    void aPlayersSummonIsHeldLikeItsOwner() {
        final F f = new F(List.of("s1"), none());
        final Harness.Stand d = f.h.enemy("minion", 20, 0, null, new Vec3(5, 0, 0));
        f.h.give(d, "fireproof");
        d.summon = Optional.of(new Combatant.SummonRecord(f.caster.id, CastRecord.paid(99, f.caster.id, CastRecord.About.NOTHING, 0),
                rl("physical"), 1, 10_000));
        d.health = 10;
        f.h.battle.cast(f.caster, 0);
        assertEquals(10, d.health, 1e-6, "Fire 150% held at 100 for a player's summon: immune, not healed (a creature is)");
        assertEquals(1, f.count(Model.EventKind.RESISTED));
        assertEquals(0, f.count(Model.EventKind.HEALED));
    }

    @Test
    void summonsVanishWhenTheirOwnerIsGone() {
        final F f = new F(List.of("s5"), List.of("l1"));
        f.h.battle.cast(f.caster, 0);
        assertEquals(2, f.count(Model.EventKind.SUMMON_MADE));
        f.h.battle.ownerGone(f.caster.id);
        assertEquals(2, f.count(Model.EventKind.SUMMON_LOST));
        assertTrue(f.h.pens.stands.values().stream().noneMatch(s -> s.summon.isPresent()));
    }

    // ---- stats ----------------------------------------------------------------------------------------------------------

    @Test
    void aSpellOnTwoFacesCastsOnlyTheFirst() {
        final F f = new F(List.of("s1", "s1"), none());
        assertEquals(Battle.CastResult.NO_SPELL, f.h.battle.cast(f.caster, 1));
    }

    @Test
    void percentAppliesToTheBaseBeforeFlat() {
        assertEquals(new java.math.BigDecimal("4"), StatResolver.value(StatDef.get(StatDef.DAMAGE).orElseThrow(),
                new java.math.BigDecimal("6"), new java.math.BigDecimal("-20"), new java.math.BigDecimal("-1")), "6 × 0.8 = 4.8, − 1 = 3.8, up to 4");
        assertEquals(new java.math.BigDecimal("-1.50"), StatResolver.value(StatDef.get(StatDef.KNOCKBACK).orElseThrow(),
                new java.math.BigDecimal("-1.5"), java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO), "knockback has no floor");
    }

    // ---- charges ----------------------------------------------------------------------------------------------------------

    @Test
    void aRaisedMaximumTakenOffAndPutBackAtNoChargesMakesNothing() {
        final F f = new F(List.of("s5"), none(), "t_charges");
        for (int i = 0; i < 5; i++) {
            assertEquals(Battle.CastResult.CAST, f.h.battle.cast(f.caster, 0));
            f.h.run(10);
        }
        final ResourceLocation s5 = rl("s5");
        for (int i = 0; i < 10; i++) {
            assertTrue(f.h.battle.removeStatus(f.caster.id, rl("t_charges")));
            assertEquals(0, f.h.books.get(f.caster.id).current(s5, f.h.battle.resolve(f.caster.id, 0).orElseThrow().whole(StatDef.MAX_CHARGES, 0)));
            f.h.give(f.caster, "t_charges");
            assertEquals(0, f.h.books.get(f.caster.id).current(s5, f.h.battle.resolve(f.caster.id, 0).orElseThrow().whole(StatDef.MAX_CHARGES, 0)));
        }
    }

    @Test
    void aSpendAtFullAfterIdleComesBackAfterThePeriod() {
        final F f = new F(List.of("s1"), none());
        f.h.run(1000);
        f.h.battle.cast(f.caster, 0);
        final ChargeBook b = f.h.books.get(f.caster.id);
        assertEquals(11, b.current(rl("s1"), 12));
        f.h.run(39);
        assertEquals(11, b.current(rl("s1"), 12));
        f.h.run(1);
        assertEquals(12, b.current(rl("s1"), 12));
    }

    @Test
    void aStaffHandedOverKeepsWhatItsWaitsHadLeft() {
        final ChargeBook b = new ChargeBook();
        final ResourceLocation s = rl("s1");
        b.spend(s, 10, Optional.of(new Defs.TimeAvenue(40, 1, false)), false, 1000);
        b.handOver(1005, 50);
        assertEquals(new ChargeBook.SpellState(1, 85, 55), b.state(s), "35 ticks left of the recharge, 5 of the cooldown, on the new clock");
        assertEquals(Optional.of(ChargeBook.Refusal.COOLDOWN), b.check(s, 12, 54));
        b.tick(s, 12, Optional.of(new Defs.TimeAvenue(40, 1, false)), false, 84);
        assertEquals(11, b.current(s, 12));
        b.tick(s, 12, Optional.of(new Defs.TimeAvenue(40, 1, false)), false, 85);
        assertEquals(12, b.current(s, 12));
    }

    @Test
    void aWaitThatHadRunOutStaysRunOutWhateverTheNewClockReads() {
        for (final long toNow : new long[] {3, 1100, 500_000}) {                            // low, the same as the giver's, high
            final ChargeBook b = new ChargeBook();
            final ResourceLocation s = rl("s1");
            b.spend(s, 10, Optional.of(new Defs.TimeAvenue(40, 1, false)), false, 1000);   // next recharge 1040, ready 1010
            b.handOver(1100, toNow);                                                         // left the giver 60 ticks overdue
            assertEquals(new ChargeBook.SpellState(1, toNow, toNow), b.state(s), "due at once on the new clock, never below it (the -1 mark)");
            b.tick(s, 12, Optional.of(new Defs.TimeAvenue(40, 1, false)), false, toNow);
            assertEquals(12, b.current(s, 12), "paid on the first tick, for a low clock and a high one alike");
        }
    }

    @Test
    void noTimeRechargeInCombat() {
        final F f = new F(List.of("s1"), none());
        f.dummy(null, new Vec3(5, 0, 0));
        f.h.battle.cast(f.caster, 0);
        final ChargeBook b = f.h.books.get(f.caster.id);
        f.h.run(130);
        assertEquals(11, b.current(rl("s1"), 12), "in combat until 100, then 40 more");
        f.h.run(15);
        assertEquals(12, b.current(rl("s1"), 12));
    }

    // ---- statuses ---------------------------------------------------------------------------------------------------------

    private static Defs.Status status(final Model.Stacking s, final int max, final OptionalInt duration) {
        return new Defs.Status(rl("x"), s, max, duration, Model.Boon.EMPTY, Optional.empty(), List.of(), Model.Controls.NONE, java.util.Set.of(), Model.Show.NONE);
    }

    private static CastRecord rec(final long id) {
        return CastRecord.paid(id, new UUID(0, id), CastRecord.About.NOTHING, 0);
    }

    @Test
    void theFourStackingModesAndFresh() {
        final UUID who = new UUID(9, 9);
        Statuses st = new Statuses();
        assertTrue(st.apply(who, status(Model.Stacking.REFRESH, 1, OptionalInt.of(100)), rec(1), 0, OptionalInt.of(100)).fresh());
        assertFalse(st.apply(who, status(Model.Stacking.REFRESH, 1, OptionalInt.of(100)), rec(2), 50, OptionalInt.of(100)).fresh());
        assertEquals(150, st.get(who, rl("x")).orElseThrow().oldest().endsAt(), "refresh keeps the longer time, with the newer record");
        assertEquals(2, st.get(who, rl("x")).orElseThrow().oldest().record().castId());
        st = new Statuses();
        st.apply(who, status(Model.Stacking.EXTEND, 1, OptionalInt.of(100)), rec(1), 0, OptionalInt.of(100));
        st.apply(who, status(Model.Stacking.EXTEND, 1, OptionalInt.of(100)), rec(2), 10, OptionalInt.of(100));
        assertEquals(200, st.get(who, rl("x")).orElseThrow().oldest().endsAt(), "extend adds the time");
        st = new Statuses();
        for (int i = 1; i <= 4; i++) st.apply(who, status(Model.Stacking.STACK, 3, OptionalInt.of(100)), rec(i), i, OptionalInt.of(100));
        assertEquals(3, st.get(who, rl("x")).orElseThrow().stacks().size(), "at the cap the oldest goes");
        assertEquals(2, st.get(who, rl("x")).orElseThrow().oldest().record().castId());
        st = new Statuses();
        st.apply(who, status(Model.Stacking.REPLACE, 1, OptionalInt.of(100)), rec(1), 0, OptionalInt.of(100));
        st.apply(who, status(Model.Stacking.REPLACE, 1, OptionalInt.of(100)), rec(2), 0, OptionalInt.of(10));
        assertEquals(10, st.get(who, rl("x")).orElseThrow().oldest().endsAt(), "replace replaces whole");
        st = new Statuses();
        st.apply(who, status(Model.Stacking.REPLACE, 1, OptionalInt.empty()), rec(1), 0, OptionalInt.empty());
        assertFalse(st.apply(who, status(Model.Stacking.REPLACE, 1, OptionalInt.of(10)), rec(2), 0, OptionalInt.of(10)).changed(),
                "a permanent status is never overwritten by a timed one");
    }

    @Test
    void perStackPulsesAreOneHitOfN() {
        final F f = new F(List.of("s1"), List.of("l5"));
        f.dummy(null, new Vec3(5, 0, 0));
        for (int i = 0; i < 3; i++) {
            f.h.battle.cast(f.caster, 0);
            f.h.run(10);
        }
        f.hits.clear();
        f.h.run(10);
        final List<Integer> pulses = f.hits.stream().filter(r -> r.hit().record().periodic()).map(Battle.HitReport::raw).toList();
        assertEquals(List.of(3), pulses, "three stacks: one hit of 3");
    }

    @Test
    void showRunsAtStartChangeAndEndOnly() {
        final F f = new F(List.of("apply_shown"), none());
        f.dummy(null, new Vec3(5, 0, 0));
        f.h.battle.cast(f.caster, 0);
        f.h.step();
        f.h.battle.cast(f.caster, 0);
        f.h.run(30);
        assertEquals(4, f.h.host.outcomes.size(), "start, change (2), change (to 1), end");
    }

    // ---- events, depth, budgets -----------------------------------------------------------------------------------------

    @Test
    void aSummonsLossCarriesTwoRecordsAndReachesItsOwner() {
        final F f = new F(List.of("s5"), List.of("l3"));
        f.h.battle.cast(f.caster, 0);
        f.h.run(402);
        final Event lost = f.events.stream().filter(e -> e.kind() == Model.EventKind.SUMMON_LOST).findFirst().orElseThrow();
        assertTrue(lost.summonRecord().isPresent());
        assertEquals(Optional.of("expired"), lost.fields().reason());
        assertTrue(f.actions.isEmpty(), "L3 on S5 waits for a minion killed (reason), not one that ran out its time");
        f.h.battle.cast(f.caster, 0);
        final Harness.Stand m = f.h.pens.stands.values().stream().filter(s -> s.summon.isPresent()).findFirst().orElseThrow();
        f.h.battle.summonLost(m.id, Battle.SummonLoss.KILLED, Optional.empty());
        assertEquals(1, f.actions.size(), "killed: L3's burst, admitted for the owner");
        assertEquals(1, f.actions.get(0).depth());
    }

    @Test
    void aHurtFromOutsideStartsAReactiveRootUnlessItsCauseWasStruckLately() {
        final F f = new F(List.of("s1"), none());
        final Harness.Stand d = f.dummy(null, new Vec3(5, 0, 0));
        f.h.battle.hurt(f.caster, Optional.empty(), true, 1);
        Event hurt = last(f, Model.EventKind.HURT);
        assertTrue(hurt.record().reactive());
        assertEquals(0, hurt.record().depth());
        f.h.battle.cast(f.caster, 0);
        final long root = last(f, Model.EventKind.CAST).record().rootId();
        f.h.run(5);
        f.h.battle.hurt(f.caster, Optional.of(d.id), true, 1);
        hurt = last(f, Model.EventKind.HURT);
        assertEquals(root, hurt.record().rootId(), "within the link window: the chain's record");
        assertEquals(1, hurt.record().depth());
        f.h.run(30);
        f.h.battle.hurt(f.caster, Optional.of(d.id), true, 1);
        assertTrue(last(f, Model.EventKind.HURT).record().reactive(), "past it: a root of its own");
    }

    private static Event last(final F f, final Model.EventKind k) {
        Event out = null;
        for (final Event e : f.events) if (e.kind() == k) out = e;
        return out;
    }

    @Test
    void aStatusAPulseAppliesIsPeriodicSoAPlainTriggerIgnoresIt() {
        final F f = new F(List.of("s4"), List.of("l5"), "t_fresh");
        f.h.pen("E1");
        f.h.battle.cast(f.caster, 0);
        f.h.run(200);
        assertTrue(f.count(Model.EventKind.STATUS_APPLIED) > 0);
        assertTrue(f.actions.isEmpty());
    }

    @Test
    void pulsesSpendNoBudget() {
        final F f = new F(List.of("s4"), none());
        f.h.settings = new Settings(4, 0, 0, 8, 0, 600, 100, 60, 20, -100, 8, true);
        f.dummy("zombie", new Vec3(5, 0, 0));
        f.h.battle.cast(f.caster, 0);
        f.h.run(200);
        assertEquals(8, f.hits.size());
        assertEquals(0, f.h.battle.instruments().budgetDrops());
    }

    @Test
    void anActionRunsTheNextTickAndAFreeCastSkipsTheCooldown() {
        final F f = new F(List.of("s2"), List.of("l3"));
        for (final Harness.Stand s : f.h.pen("E3")) s.health = 5;
        assertEquals(Battle.CastResult.CAST, f.h.battle.cast(f.caster, 0));
        assertFalse(f.actions.isEmpty(), "the kill set L3 off");
        assertEquals(1, f.count(Model.EventKind.CAST), "not run in the tick it was set off");
        f.h.step();
        assertTrue(f.count(Model.EventKind.CAST) > 1, "the free S2 ran, though S2 is cooling down");
        f.h.run(10);
        assertEquals(Battle.CastResult.COOLDOWN, f.h.battle.cast(f.caster, 0), "past the recovery, S2's own cooldown still holds");
    }

    @Test
    void queuesArePerCaster() {
        final F f = new F(List.of("s1"), none(), "t_hurt");
        f.h.settings = new Settings(4, 48, 24, 8, 1, 600, 100, 60, 20, -100, 8, true);
        final Harness.Stand other = f.h.pens.add(new Harness.Stand("other", true, true, Nature.NONE, 20, 0, new Vec3(0, 0, 3)));
        f.h.loadout(other, Harness.staff(1, Harness.faces("s1")));
        f.h.give(other, "t_hurt");
        f.h.battle.hurt(f.caster, Optional.empty(), true, 1);
        f.h.battle.hurt(f.caster, Optional.empty(), true, 1);
        f.h.battle.hurt(other, Optional.empty(), true, 1);
        f.h.step();
        assertEquals(1, f.h.battle.instruments().drops(Instruments.Drop.QUEUE_CAP), "the caster's second action overflows its own queue of 1");
        assertEquals(1, f.h.battle.statuses().wards(f.caster.id));
        assertEquals(1, f.h.battle.statuses().wards(other.id), "the other player's queue is its own: nothing of it dropped");
    }

    /** The free cast one spell makes: a burst aimed at the near dummy that hits it and one beside it, two away, and a third far off. */
    private static List<Event> freeCasts(final String spell) {
        final F f = new F(List.of(spell), none());
        f.dummy(null, new Vec3(5, 0, 0));
        f.dummy(null, new Vec3(5, 0, 2));
        f.dummy(null, new Vec3(14, 0, 0));
        f.h.battle.cast(f.caster, 0);
        f.h.step();
        return f.events.stream().filter(e -> e.kind() == Model.EventKind.CAST && !e.record().paid()).toList();
    }

    private static List<Vec3> places(final List<Event> casts) {
        return casts.stream().map(e -> e.position().orElseThrow()).toList();
    }

    @Test
    void aFreeCastComesFromWhereItSays() {
        final Vec3 near = new Vec3(5, 0, 0);
        final Vec3 beside = new Vec3(5, 0, 2);
        assertEquals(List.of(near, beside), places(freeCasts("again")), "from each it hit, unless it says otherwise");
        assertEquals(List.of(near, near), places(freeCasts("again_point")), "the burst's middle");
        assertEquals(List.of(Vec3.ZERO, Vec3.ZERO), places(freeCasts("again_caster")), "the caster stands at zero");
    }

    @Test
    void aFreeCastAtItsTargetIsAimedAtJustThatOne() {
        final List<Event> others = freeCasts("again");
        final List<Event> same = freeCasts("again_same");
        assertEquals(List.of(Vec3.ZERO, Vec3.ZERO), places(same), "from the caster, unless it says otherwise");
        assertEquals(2, same.stream().map(e -> e.target().orElseThrow()).distinct().count(), "each at the one it came of, though its range is 1");
        assertEquals(List.of(new Vec3(5, 0, 0), new Vec3(5, 0, 2)), places(freeCasts("again_there")));
        // The other rules look for somebody else: here each finds the other of the two.
        final F f = new F(List.of("again", "again_same", "again_self"), none());
        final Harness.Stand near = f.dummy(null, new Vec3(5, 0, 0));
        f.h.battle.cast(f.caster, 0);
        f.h.battle.cast(f.caster, 1);
        f.h.battle.cast(f.caster, 2);
        final List<Optional<java.util.UUID>> aimed = f.events.stream().filter(e -> e.kind() == Model.EventKind.CAST && !e.record().paid()).map(Event::target).toList();
        assertEquals(List.of(Optional.empty(), Optional.of(near.id), Optional.empty()), aimed, "nobody else is there; the one it hit; never its own caster");
        assertEquals(2, others.size());
    }

    /** Its bolt or line starts where the one it came of stands, and is meant for somebody else. */
    @Test
    void aFreeCastFromACreatureStrikesTheOneItIsAimedAt() {
        for (final String spell : List.of("again_shot", "again_ray")) {
            final F f = new F(List.of(spell), none());
            f.dummy(null, new Vec3(5, 0, 0));
            final Harness.Stand far = f.dummy(null, new Vec3(12, 0, 0));
            f.h.battle.cast(f.caster, 0);
            f.h.step();
            assertEquals(List.of(far.id), f.hits.stream().filter(h -> h.raw() == 7).map(Battle.HitReport::target).toList(), spell);
        }
    }

    @Test
    void aSpellThatCastsItselfStopsAtTheDepthCap() {
        final F f = new F(List.of("selfcast"), none());
        f.dummy(null, new Vec3(5, 0, 0));
        f.dummy(null, new Vec3(7, 0, 0));
        f.h.battle.cast(f.caster, 0);
        f.h.run(20);
        assertEquals(List.of(0, 1, 2, 3, 4), f.events.stream().filter(e -> e.kind() == Model.EventKind.CAST).map(e -> e.record().depth()).toList(),
                "each free cast one deeper than the cast that made it");
        assertTrue(f.h.battle.instruments().drops(Instruments.Drop.DEPTH) >= 1);
    }

    @Test
    void aStatusPulsesThroughItsLastTick() {
        final F f = new F(List.of("s1"), List.of("l5"));
        f.dummy(null, new Vec3(5, 0, 0));
        f.h.battle.cast(f.caster, 0);
        f.h.run(100);
        assertEquals(3, f.hits.stream().filter(r -> r.hit().record().periodic()).count(), "60 ticks of 20-tick pulses: at 20, 40 and 60");
    }

    @Test
    void aStatusADeliveryCarriesSparesTheCaster() {
        final F f = new F(List.of("spread_blunt"), none());
        final Harness.Stand d = f.dummy(null, new Vec3(1, 0, 0));
        f.h.battle.cast(f.caster, 0);
        assertTrue(f.h.battle.statuses().get(d.id, rl("blunt")).isPresent());
        assertTrue(f.h.battle.statuses().get(f.caster.id, rl("blunt")).isEmpty(), "the burst reached the caster, who is spared");
        assertTrue(f.h.battle.instruments().drops(Instruments.Drop.SPARED) >= 1);
    }

    @Test
    void aStatusEndsWithItsReasonOnReplaceAndOnDeath() {
        final F f = new F(List.of("apply_rep", "s1"), none());
        final Harness.Stand d = f.h.enemy("victim", 5, 0, null, new Vec3(5, 0, 0));
        f.h.battle.cast(f.caster, 0);
        f.h.step();
        f.h.battle.cast(f.caster, 0);
        f.h.step();
        f.h.battle.cast(f.caster, 1);
        assertFalse(d.alive());
        assertEquals(List.of("replaced", "death"), f.events.stream().filter(e -> e.kind() == Model.EventKind.STATUS_ENDED)
                .map(e -> e.fields().reason().orElse("?")).toList());
    }

    @Test
    void aReplaceRunsTheEndShowThenTheStartShowAgain() {
        final F f = new F(List.of("apply_rep_shown"), none());
        f.dummy(null, new Vec3(5, 0, 0));
        f.h.battle.cast(f.caster, 0);
        f.h.step();
        f.h.battle.cast(f.caster, 0);
        assertEquals(3, f.h.host.outcomes.size(), "start, then on the replace: end, start; never left on with its end applied");
    }

    @Test
    void aSelfBuffIsNoAssistInTheBuffersOwnDeath() {
        final F f = new F(List.of("self_rep", "apply_rep"), none());
        final Harness.Stand d = f.dummy(null, new Vec3(5, 0, 0));
        f.h.battle.cast(f.caster, 0);
        assertTrue(f.h.battle.statuses().get(f.caster.id, rl("rep")).isPresent());
        assertFalse(f.h.battle.touched(f.caster.id, f.caster.id), "a player's buff on themselves is no touch, so never an assist in their own death");
        f.h.step();
        f.h.battle.cast(f.caster, 1);
        assertTrue(f.h.battle.touched(d.id, f.caster.id), "a control: a status on another is a touch");
    }

    @Test
    void selfInsideABurstIsChosenNotDelivered() {
        final F f = new F(List.of("burst_self"), none());
        f.dummy(null, new Vec3(1, 0, 0));
        f.h.battle.cast(f.caster, 0);
        assertTrue(f.h.battle.statuses().get(f.caster.id, rl("rep")).isPresent(), "the caster's own status through self is not spared");
        assertEquals(0, f.h.battle.instruments().drops(Instruments.Drop.SPARED));
    }

    @Test
    void movedIsWhereTheCasterLeftFrom() {
        final F f = new F(List.of("hop"), none());
        f.h.battle.cast(f.caster, 0);
        final Event moved = last(f, Model.EventKind.MOVED);
        assertEquals(Vec3.ZERO, moved.position().orElseThrow());
        assertEquals(new Vec3(-4, 0, 0), f.caster.pos, "the harness moves the caster back along x");
    }

    @Test
    void aNearTriggerReachesABearerInRangeOnly() {
        final F f = new F(List.of("s1"), none());
        f.dummy(null, new Vec3(5, 0, 0));
        final Harness.Stand close = f.h.pens.add(new Harness.Stand("close", true, true, Nature.NONE, 20, 0, new Vec3(5, 0, 4)));
        final Harness.Stand far = f.h.pens.add(new Harness.Stand("far", true, true, Nature.NONE, 20, 0, new Vec3(5, 0, 10)));
        f.h.give(close, "t_near");
        f.h.give(far, "t_near");
        final Harness.Stand struck = f.h.pens.stands.values().stream().filter(s -> s.name.equals("dummy")).findFirst().orElseThrow();
        f.h.battle.cast(f.caster, 0);
        f.h.step();
        assertEquals(List.of(close.id), f.actions.stream().map(CastRecord::caster).toList(), "only the bearer within 6 of the hit acts");
        assertEquals(1, f.h.battle.statuses().wards(struck.id), "the action's target is the event's: the ward goes on the struck dummy");
    }

    @Test
    void aHurtFromAMobIsAFreeEventATriggerCanAskFor() {
        final F f = new F(List.of("s1"), none(), "t_struck");
        final Harness.Stand mob = f.dummy(null, new Vec3(5, 0, 0));
        f.h.battle.hurt(f.caster, Optional.of(mob.id), true, 1);
        f.h.step();
        assertEquals(1, f.h.battle.statuses().wards(f.caster.id), "a hurt from outside is a reactive root: the trigger includes free events");
    }

    @Test
    void chargesEventsOnSpendAndRecharge() {
        final F f = new F(List.of("s1"), none());
        f.h.run(1000);
        f.h.battle.cast(f.caster, 0);
        f.h.run(40);
        final List<Event> ch = f.events.stream().filter(e -> e.kind() == Model.EventKind.CHARGES).toList();
        assertEquals(List.of("spent", "recharge"), ch.stream().map(e -> e.fields().reason().orElse("?")).toList());
        assertEquals(List.of(11, 12), ch.stream().map(e -> e.fields().stacks()).toList());
        assertTrue(ch.get(0).record().paid(), "a spend is under the paid cast's record");
        assertTrue(ch.get(1).record().reactive(), "a recharge is a root of its own");
    }

    @Test
    void theBookkeepingDoesNotGrowWithoutEnd() {
        final F f = new F(List.of("s1"), List.of("l5"));
        f.dummy(null, new Vec3(5, 0, 0));
        f.h.battle.cast(f.caster, 0);
        f.h.run(5);
        assertTrue(f.h.battle.trackedKeys() > 0, "a control: the cast left keys behind");
        f.h.run(3000);
        assertEquals(2, f.h.battle.trackedKeys(), "the caster's resolved spell stays cached, and a meter keeps its fill");
        f.h.battle.gone(f.h.pens.enemies().get(0).id);
        assertEquals(1, f.h.battle.trackedKeys());
    }

    @Test
    void aRootLivesWhileItsCarrierDoes() {
        final F f = new F(List.of("s1"), List.of("l5"));
        f.h.settings = new Settings(4, 48, 24, 8, 64, 5, 100, 60, 20, -100, 8, true);
        f.dummy(null, new Vec3(5, 0, 0));
        f.h.battle.cast(f.caster, 0);
        final long root = last(f, Model.EventKind.CAST).record().rootId();
        f.h.run(40);
        assertNotEquals(-1, f.h.battle.rootCount(root), "burning (60 ticks) still carries it");
        f.h.run(60);
        assertEquals(-1, f.h.battle.rootCount(root));
    }
}
