package dev.acemagex.cantrip.engine;

import static dev.acemagex.cantrip.engine.Harness.faces;
import static dev.acemagex.cantrip.engine.Harness.rl;
import static dev.acemagex.cantrip.engine.Harness.staff;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.Nature;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** One test for each rule of the author's staff (2026-12-15 and 16; the contract's 2.14, P1 to P13), on the slice and
 *  fixture files read by the real reader. */
class StaffRulesTest {

    private static String spell(final String stats, final String cast) {
        return "{\"format\":1,\"tags\":[],\"damage_types\":[],\"stats\":{\"max_charges\":99,\"recovery\":0" + stats + "},\"recharge\":\"cantrip_test:heavy\",\"cast\":" + cast + "}";
    }

    /** A small burst on the aimed target. */
    private static String at(final String onHit) {
        return spell(",\"range\":20", "{\"piece\":\"cantrip:burst\",\"radius\":0.5,\"on_hit\":[" + onHit + "]}");
    }

    private static String status(final String rest) {
        return "{\"format\":1,\"duration\":" + rest + "}";
    }

    private static String trigger(final String rest) {
        return status("\"permanent\",\"boon\":{\"triggers\":[{" + rest + "}]}");
    }

    private static final String HIT1 = "{\"piece\":\"cantrip:damage\",\"element\":\"cantrip:physical\",\"amount\":1}";
    private static final String WARD_BEARER = "\"do\":[{\"piece\":\"cantrip:self\",\"do\":[{\"piece\":\"cantrip:ward\",\"amount\":1}]}]";

    private static String source(final String item, final String rest) {
        return "{\"format\":1,\"items\":[\"minecraft:" + item + "\"],\"effect\":\"cantrip_test:ping\"," + rest + "}";
    }

    private static final Definitions DEFS = EngineRulesTest.with(
            "spell", "cantrip_test:tap", at(HIT1),
            "spell", "cantrip_test:tap_wide", spell(",\"range\":20,\"radius\":3", "{\"piece\":\"cantrip:burst\",\"on_hit\":[" + HIT1 + "]}"),
            "spell", "cantrip_test:volley", spell(",\"range\":20,\"num_projectiles\":9", "{\"piece\":\"cantrip:bolt\",\"spread\":0,\"on_hit\":[" + HIT1 + "]}"),
            "spell", "cantrip_test:root_hit", at(HIT1 + ",{\"piece\":\"cantrip:status\",\"status\":\"cantrip_test:rooted\"}"),
            "spell", "cantrip_test:hush_hit", at("{\"piece\":\"cantrip:status\",\"status\":\"cantrip_test:hush\"}"),
            "spell", "cantrip_test:stun_hit", at("{\"piece\":\"cantrip:status\",\"status\":\"cantrip_test:stun\"}"),
            "spell", "cantrip_test:chill_hit", at("{\"piece\":\"cantrip:status\",\"status\":\"cantrip_test:chill\"}"),
            "status", "cantrip_test:rep", "{\"format\":1,\"stacking\":\"replace\",\"duration\":100}",
            "status", "cantrip_test:t_hurt", trigger("\"on\":\"hurt\",\"as\":\"target\",\"include_free\":true,\"do\":[{\"piece\":\"cantrip:ward\",\"amount\":1}]"),
            "status", "cantrip_test:hush", status("40,\"controls\":[\"silence\"],\"groups\":[\"cantrip:silence\"]"),
            "status", "cantrip_test:stun", status("40,\"controls\":[\"silence\",\"root\"],\"groups\":[\"cantrip:silence\",\"cantrip:immobilize\"]"),
            // whom a piece reaches
            "spell", "cantrip_test:bless_allies", spell("", "{\"piece\":\"cantrip:burst\",\"range\":0,\"radius\":6,\"who\":\"allies\",\"on_hit\":[{\"piece\":\"cantrip:ward\",\"amount\":1}]}"),
            "spell", "cantrip_test:bless_us", spell("", "{\"piece\":\"cantrip:burst\",\"range\":0,\"radius\":6,\"who\":[\"self\",\"ally\"],\"on_hit\":["
                    + "{\"piece\":\"cantrip:status\",\"status\":\"cantrip_test:rep\"}]}"),
            "spell", "cantrip_test:line_enemies", spell(",\"num_targets\":1", "{\"piece\":\"cantrip:line\",\"range\":20,\"width\":0.5,\"who\":\"enemies\",\"on_hit\":[" + HIT1 + "]}"),
            "spell", "cantrip_test:line_all", spell("", "{\"piece\":\"cantrip:line\",\"range\":20,\"width\":0.5,\"on_hit\":[" + HIT1 + "]}"),
            "spell", "cantrip_test:zone_allies", spell("", "{\"piece\":\"cantrip:zone\",\"range\":20,\"radius\":30,\"duration\":20,\"pulse\":20,\"who\":\"allies\",\"each_pulse\":["
                    + "{\"piece\":\"cantrip:ward\",\"amount\":1}]}"),
            // summons and wards
            "spell", "cantrip_test:titan", spell(",\"num_summons\":3,\"minion_duration\":400", "{\"piece\":\"cantrip:summon\",\"entity\":\"minecraft:iron_golem\",\"max_active\":1}"),
            "spell", "cantrip_test:titan_two", spell(",\"num_summons\":1,\"minion_duration\":400", "{\"piece\":\"cantrip:summon\",\"entity\":\"minecraft:iron_golem\",\"max_active\":1}"),
            "spell", "cantrip_test:shield", spell("", "{\"piece\":\"cantrip:self\",\"do\":[{\"piece\":\"cantrip:ward\",\"amount\":3,\"up_to\":4}]}"),
            // triggers
            "status", "cantrip_test:t_kill_free", trigger("\"on\":\"kill\",\"include_minions\":false," + WARD_BEARER),
            "status", "cantrip_test:t_minion", trigger("\"on\":\"hit\",\"include_minions\":true," + WARD_BEARER),
            "status", "cantrip_test:t_plain", trigger("\"on\":\"hit\"," + WARD_BEARER),
            "status", "cantrip_test:t_cool", trigger("\"on\":\"hit\",\"cooldown\":200," + WARD_BEARER),
            "status", "cantrip_test:t_once", trigger("\"on\":\"hit\",\"include_periodic\":true,\"once_per_cast\":true," + WARD_BEARER),
            "status", "cantrip_test:t_radius", trigger("\"on\":\"hit\",\"match\":{\"has_stat\":\"radius\"}," + WARD_BEARER),
            "status", "cantrip_test:t_held", trigger("\"on\":\"hit\",\"match\":{\"target_status\":[\"cantrip_test:chill\",\"cantrip_test:rooted\"]}," + WARD_BEARER),
            "status", "cantrip_test:t_dismissed", trigger("\"on\":\"summon_lost\",\"as\":\"owner\",\"match\":{\"reason\":\"dismissed\"}," + WARD_BEARER),
            "status", "cantrip_test:t_status", trigger("\"on\":\"status_applied\",\"include_free\":true," + WARD_BEARER),
            "status", "cantrip_test:t_status_end", trigger("\"on\":\"status_ended\",\"include_free\":true," + WARD_BEARER),
            "status", "cantrip_test:t_s4_charges", trigger("\"on\":\"charges\",\"include_free\":true,\"match\":{\"spell\":\"cantrip_test:s4\",\"reason\":\"triggers\"}," + WARD_BEARER),
            "frame", "cantrip_test:f_warm", "{\"format\":1,\"pattern\":\"cantrip_test:p\",\"resistances\":{\"cantrip:fire\":40}}",
            "wood", "cantrip_test:w_warm", "{\"format\":1,\"logs\":[\"minecraft:crimson_stem\"],\"resistances\":{\"cantrip:fire\":35}}",
            "status", "cantrip_test:t_refund", trigger("\"on\":\"cast\",\"do\":[{\"piece\":\"cantrip:restore_charges\",\"amount\":1}]"),
            "status", "cantrip_test:t_fifteen", trigger("\"on\":\"hit_pre\",\"do\":[{\"piece\":\"cantrip:modify_hit\",\"percent\":15}]"),
            // curios: an effect that only reaches the creature itself, with two sources that hear each other
            "named_effect", "cantrip_test:ping", "{\"format\":1,\"deliver\":{\"piece\":\"cantrip:chain\",\"targets\":1},\"results\":\"on_hit\"}",
            "curio_source", "cantrip_test:o_a", source("stick", "\"on\":\"hit\",\"include_free\":true,\"cooldown\":0"),
            "curio_source", "cantrip_test:o_b", source("bone", "\"on\":\"hit\",\"include_free\":true"),
            "curio_source", "cantrip_test:o_wide", source("paper", "\"on\":\"hit\",\"once_per_cast\":true,\"settings\":{\"targets\":4,\"range\":3}"),
            "curio_result", "cantrip_test:r_one", source("book", "\"do\":[" + HIT1 + "]"),
            "curio_result", "cantrip_test:r_two", source("brick", "\"do\":[{\"piece\":\"cantrip:damage\",\"element\":\"cantrip:physical\",\"amount\":2}]"),
            "curio_source", "cantrip_test:o_fast", "{\"format\":1,\"items\":[\"minecraft:clock\"],\"effect\":\"cantrip_test:linger\",\"on\":\"hit\",\"once_per_cast\":true,"
                    + "\"settings\":{\"duration\":40,\"pulse\":10,\"radius\":1}}");

    private static final class F {
        final Harness h = new Harness(DEFS);
        final Harness.Stand caster = h.caster();
        final List<Battle.HitReport> hits = new ArrayList<>();
        final List<Event> events = new ArrayList<>();
        final List<Battle.Admitted> actions = new ArrayList<>();

        F(final Loadout l, final String... statuses) {
            h.loadout(caster, l);
            for (final String s : statuses) h.give(caster, s);
            h.battle.onHit(hits::add);
            h.battle.onEvent(events::add);
            h.battle.onAction(actions::add);
        }

        F(final String... faces) {
            this(staff(1, faces(faces)));
        }

        Harness.Stand dummy(final String name, final Vec3 at) {
            final Harness.Stand d = h.enemy(name, 1000, 0, null, at);
            d.undying = true;
            return d;
        }

        Harness.Stand dummy() {
            return dummy("dummy", new Vec3(5, 0, 0));
        }

        void cast(final int face) {
            assertEquals(Battle.CastResult.CAST, h.battle.cast(caster, face));
        }

        int wards(final Harness.Stand s) {
            return h.battle.statuses().wards(s.id);
        }

        boolean has(final Harness.Stand s, final String status) {
            return h.battle.statuses().get(s.id, rl(status)).isPresent();
        }

        List<String> struck() {
            return hits.stream().map(r -> h.pens.stands.get(r.target()).name).toList();
        }
    }

    // ---- P3: the staff's parts ---------------------------------------------------------------------------------------------

    @Test
    void aStaffAlwaysHasFourFacesAndAnEmptyOneCastsNothing() {
        assertEquals(4, staff(1, faces("s1")).faces().size());
        assertEquals(Battle.CastResult.NO_SPELL, new F("s1").h.battle.cast(new F("s1").caster, 3));
        boolean refused = false;
        try {
            staff(1, faces("s1", "s2", "s3", "s4", "s5"));
        } catch (final IllegalArgumentException e) {
            refused = true;
        }
        assertTrue(refused, "a fifth face is a mistake of the core's, never cut off silently");
    }

    @Test
    void aGlyphWithNoDesignForTheSpellSleeps() {
        final F f = new F("s2+l1", "s1+l1", "s3");
        assertEquals(ResolvedSpell.Design.NOTHING_DESIGNED, f.h.battle.resolve(f.caster.id, 0).orElseThrow().design());
        assertEquals(10, f.h.battle.resolve(f.caster.id, 0).orElseThrow().whole(StatDef.DAMAGE, -1), "and changes nothing");
        assertEquals(ResolvedSpell.Design.DESIGNED, f.h.battle.resolve(f.caster.id, 1).orElseThrow().design());
        assertEquals(ResolvedSpell.Design.NO_GLYPH, f.h.battle.resolve(f.caster.id, 2).orElseThrow().design());
    }

    @Test
    void aGlyphsTagLightsUpTheWoodAndCuriosAndEnchantmentsGiveNoStat() {
        // L2 adds Lightning to S3; W2's Lightning charges then reach it. The plain S3 keeps its five.
        final Loadout whole = staff(1, "f1", "w2", "n1", faces("s3+l2"), "o1", "o2", "o3", "r1", "r2", "r3", "r4");
        final ResolvedSpell lit = new F(whole).h.battle.resolve(Harness.CASTER, 0).orElseThrow();
        assertEquals(7, lit.whole(StatDef.MAX_CHARGES, -1));
        assertEquals(5, new F(staff(1, "f1", "w2", null, faces("s3"))).h.battle.resolve(Harness.CASTER, 0).orElseThrow().whole(StatDef.MAX_CHARGES, -1));
        assertEquals(new F(staff(1, "f1", "w2", null, faces("s3+l2"))).h.battle.resolve(Harness.CASTER, 0).orElseThrow().stats(), lit.stats(),
                "the same staff with no enchantment and no curio has the same stats");
    }

    // ---- P6, P7: the one rounding, and the hit limit for each player -----------------------------------------------------

    @Test
    void aHitIsRoundedOnceThroughTheWholeFunction() {
        // 3 Lightning at -35 with +15%: ⌈4.66⌉ = 5. E4 is at -50: 3 × 1.5 × 1.15 = 5.175, up to 6; rounded twice, ⌈5 × 1.15⌉ = 6 too,
        // so the test is S1's 6 Fire on E3 (-25): 6 × 1.25 × 1.15 = 8.625 → 9, where 8 × 1.15 = 9.2 made 10.
        final F f = new F(staff(1, faces("s1")), "t_fifteen");
        f.h.pen("E3");
        f.cast(0);
        assertEquals(9, f.hits.get(0).landed());
        assertEquals(8, f.hits.get(0).resisted(), "what it would land with no percentage");
    }

    @Test
    void theHitLimitIsCountedForEachPlayer() {
        final F f = new F("volley");
        final Harness.Stand friend = f.h.player("friend", true, new Vec3(0, 0, 3));         // clear of the caster's own line
        f.h.loadout(friend, staff(1, faces("volley")));
        f.dummy();
        f.cast(0);
        f.h.battle.cast(friend, 0);
        assertEquals(List.of("dummy"), f.struck().stream().distinct().toList());
        assertEquals(16, f.hits.size(), "nine each, eight landing for each: nobody's hits are lost to a friend's");
        assertEquals(2, f.h.battle.instruments().drops(Instruments.Drop.TARGET_TICK_CAP));
    }

    @Test
    void aPlayersMinionsAreCountedApartFromTheirOwnersSpells() {
        final F f = new F("volley", "s5");
        final Harness.Stand d = f.dummy();
        f.cast(1);
        final Harness.Stand minion = f.h.pens.stands.values().stream().filter(s -> s.summon.isPresent()).findFirst().orElseThrow();
        f.h.run(10);
        for (int i = 0; i < 9; i++) f.h.battle.minionHit(minion.id, d.id);
        f.cast(0);
        assertEquals(8, f.hits.stream().filter(r -> r.hit().minion().isPresent()).count());
        assertEquals(8, f.hits.stream().filter(r -> r.hit().minion().isEmpty()).count(), "the spell's own eight still land");
    }

    // ---- P5: trigger options -----------------------------------------------------------------------------------------------

    @Test
    void aMinionsAttackIsMarkedAndOnlyATriggerThatAsksHearsIt() {
        for (final String[] c : new String[][] {{"t_plain", "0"}, {"t_minion", "1"}}) {
            final F f = new F(staff(1, faces("s5")), c[0]);
            final Harness.Stand d = f.dummy();
            f.cast(0);
            f.h.battle.minionHit(f.h.pens.stands.values().stream().filter(s -> s.summon.isPresent()).findFirst().orElseThrow().id, d.id);
            assertEquals(Integer.parseInt(c[1]), f.actions.size(), c[0]);
            if (!f.actions.isEmpty()) assertTrue(f.actions.get(0).action().minion(), "and the mark is inherited");
        }
        // A minion's kill counts as its attack does.
        final F f = new F(staff(1, faces("s5")), "t_kill_free");
        final Harness.Stand d = f.h.enemy("weak", 1, 0, null, new Vec3(5, 0, 0));
        f.cast(0);
        f.h.battle.minionHit(f.h.pens.stands.values().stream().filter(s -> s.summon.isPresent()).findFirst().orElseThrow().id, d.id);
        assertFalse(d.alive());
        assertTrue(f.actions.isEmpty());
    }

    @Test
    void oncePerCastHoldsForEverythingTheCastLeavesBehind() {
        final F f = new F(staff(1, faces("s4", "s1+l1")), "t_once");
        f.dummy("near", new Vec3(1.5, 0, 0));
        f.cast(0);
        f.h.run(200);
        assertEquals(8, f.hits.size(), "eight pulses");
        assertEquals(1, f.actions.size(), "one action");
        f.cast(1);
        assertEquals(11, f.hits.size(), "three bolts");
        assertEquals(2, f.actions.size(), "and one for the next cast");
    }

    @Test
    void aRefusedActionCostsNeitherItsCooldownNorItsOnceACast() {
        for (final String t : List.of("t_cool", "t_once")) {
            final F f = new F(staff(1, faces("s1+l1")), t);
            final List<String> told = new ArrayList<>();
            f.h.battle.onDropped((who, why) -> told.add(f.h.pens.stands.get(who).name + " " + why));
            f.dummy("near", new Vec3(1.5, 0, 0));
            f.h.settings = new Settings(4, 48, 0, 8, 64, 600, 100, 60, 20, -100, 8, true);
            f.cast(0);
            assertTrue(f.actions.isEmpty());
            assertEquals(List.of("caster TICK_BUDGET", "caster TICK_BUDGET", "caster TICK_BUDGET"), told, t + ": each bolt asked again, and the player was told each time");
            f.h.settings = Settings.DEFAULTS;
            f.h.run(10);
            f.cast(0);
            assertEquals(1, f.actions.size(), t + ": it fires on the next chance, once");
        }
    }

    @Test
    void aDroppedActionIsToldForEachBudgetAndNeverForACreature() {
        final F f = new F(staff(1, faces("tap")), "t_plain");
        final List<Instruments.Drop> told = new ArrayList<>();
        f.h.battle.onDropped((who, why) -> told.add(why));
        final Harness.Stand d = f.dummy();
        final int[][] budgets = {{0, 48, 24, 64}, {4, 0, 24, 64}, {4, 48, 0, 64}, {4, 48, 24, 0}};
        for (final int[] b : budgets) {
            f.h.settings = new Settings(b[0], b[1], b[2], 8, b[3], 600, 100, 60, 20, -100, 8, true);
            f.cast(0);
        }
        assertEquals(List.of(Instruments.Drop.DEPTH, Instruments.Drop.ROOT_BUDGET, Instruments.Drop.TICK_BUDGET, Instruments.Drop.QUEUE_CAP), told);
        f.h.battle.statuses().apply(d.id, DEFS.statuses().get(rl("t_hurt")), CastRecord.reactive(0, f.caster.id), 0, java.util.OptionalInt.empty());
        f.h.battle.statuses().remove(f.caster.id, rl("t_plain"));
        f.cast(0);
        assertEquals(4, told.size(), "a creature's dropped action is counted, and told to nobody");
        assertEquals(2, f.h.battle.instruments().drops(Instruments.Drop.QUEUE_CAP));
    }

    @Test
    void aFreeCastPastTheDepthCapIsToldThoughItsActionWasLetThrough() {
        // L3 on S2 at a depth cap of 1: the kill's action is at 1 and let through, its free line would be at 2.
        final F f = new F("s2+l3");
        final List<Instruments.Drop> told = new ArrayList<>();
        f.h.battle.onDropped((who, why) -> told.add(why));
        f.h.settings = Settings.DEFAULTS.withMaxDepth(1);
        f.h.enemy("weak", 5, 0, null, new Vec3(5, 0, 0));
        f.cast(0);
        f.h.step();
        assertEquals(1, f.actions.size());
        assertEquals(List.of(Instruments.Drop.DEPTH), told);
    }

    @Test
    void killingYourOwnMinionSetsOffAKillTriggerAsAnyKillDoes() {
        // What the rules say now (areas and lines hit the caster's own, 3.5, and a kill is a kill), put to the author in B-208:
        // S2 + L3 through a minion of one's own makes a second, free line at the creature behind it.
        final F f = new F("s2+l3", "s5");
        final Harness.Stand d = f.dummy();
        f.cast(1);
        f.h.run(10);
        final Harness.Stand minion = f.h.pens.stands.values().stream().filter(s -> s.summon.isPresent()).findFirst().orElseThrow();
        minion.pos = new Vec3(2, 0, 0);
        minion.health = 5;
        f.cast(0);
        f.h.run(2);
        assertFalse(minion.alive());
        assertEquals(List.of(10, 10), f.hits.stream().filter(r -> r.target().equals(d.id)).map(Battle.HitReport::landed).toList());
    }

    @Test
    void aMatchReadsTheTargetsStatusesTheSpellsStatsAndTheReason() {
        F f = new F(staff(1, faces("tap", "tap_wide")), "t_radius");
        f.dummy();
        f.cast(0);
        assertTrue(f.actions.isEmpty(), "a burst whose radius is the piece's own has no radius stat");
        f.cast(1);
        assertEquals(1, f.actions.size());
        f = new F(staff(1, faces("tap", "chill_hit")), "t_held");
        f.dummy();
        f.cast(0);
        assertTrue(f.actions.isEmpty());
        f.cast(1);
        f.cast(0);
        assertEquals(1, f.actions.size(), "one of the two statuses is enough, whoever put it there");
        f = new F(staff(1, faces("titan_two")), "t_dismissed");
        f.cast(0);
        f.h.battle.summonLost(f.h.pens.stands.values().stream().filter(s -> s.summon.isPresent()).findFirst().orElseThrow().id, Battle.SummonLoss.KILLED, Optional.empty());
        assertTrue(f.actions.isEmpty(), "killed is another reason");
        f.cast(0);
        f.cast(0);
        assertEquals(1, f.actions.size(), "the second titan dismissed the first");
    }

    @Test
    void chargesATriggerRestoresBelongToItsChain() {
        final F f = new F(staff(1, faces("tap")), "t_refund");
        f.dummy();
        f.cast(0);
        final long root = f.events.get(0).record().rootId();
        f.h.step();
        final Event back = f.events.stream().filter(e -> e.fields().reason().equals(Optional.of("triggers"))).findFirst().orElseThrow();
        assertEquals(root, back.record().rootId());
        assertEquals(1, back.record().depth());
        assertTrue(back.record().free());
        assertEquals(Optional.of(rl("tap")), back.spell(), "the spell whose charges moved, though the trigger is a status's and has none");
    }

    @Test
    void aChargesTriggerAsksForTheSpellRestoredNotTheOneThatRestoredIt() {
        final F f = new F(staff(1, faces("tap", "s4")), "t_refund", "t_s4_charges");
        f.dummy();
        f.cast(0);                                             // t_refund answers each cast and gives back one charge of whatever is short
        f.h.run(3);
        assertEquals(1, f.actions.size(), "only tap's charge came back: the refund, and nothing for the trigger that asks for S4");
        f.cast(1);
        f.h.run(3);
        assertEquals(3, f.actions.size(), "S4's came back: the refund, and the trigger that asks for S4");
    }

    @Test
    void aCreaturesBlowIsNoMinionsAttackThoughAMinionStruckItLast() {
        final F f = new F(staff(1, faces("s5")), "t_hurt");
        final Harness.Stand d = f.dummy();
        f.cast(0);
        f.h.battle.minionHit(f.h.pens.stands.values().stream().filter(s -> s.summon.isPresent()).findFirst().orElseThrow().id, d.id);
        f.h.battle.hurt(f.caster, Optional.of(d.id), true, 1);
        final Event hurt = f.events.stream().filter(e -> e.kind() == Model.EventKind.HURT && e.target().equals(Optional.of(f.caster.id))).findFirst().orElseThrow();
        assertEquals(1, hurt.record().depth(), "it stays in the chain that struck the creature");
        assertFalse(hurt.record().minion());
        f.h.step();
        assertEquals(1, f.wards(f.caster), "so a summoner's own answer to being hurt still works");
    }

    @Test
    void theFramesAndTheWoodsResistancesAddUp() {
        final F f = new F("s1");
        final Harness.Stand rival = f.h.player("rival", false, new Vec3(5, 0, 0));
        f.h.loadout(rival, staff(1, "f_warm", "w_warm", null, List.of()));
        f.cast(0);
        assertEquals(List.of(2), f.hits.stream().map(Battle.HitReport::landed).toList(), "6 Fire at 40 + 35 is 1.5, up to 2; without the wood 3.6, up to 4");
    }

    // ---- P4: curios ---------------------------------------------------------------------------------------------------------

    @Test
    void aSourceAndAResultOfOneEffectMeetAndNeitherDoesAnythingAlone() {
        for (final String[] worn : new String[][] {{"o_a"}, {"r_one"}, {"o_a", "r1"}}) {
            final F f = new F(staff(1, null, null, null, faces("tap"), worn));
            f.dummy();
            f.cast(0);
            f.h.run(5);
            assertTrue(f.actions.isEmpty(), String.join(" ", worn));
        }
        final F f = new F(staff(1, null, null, null, faces("tap"), "o_a", "r_one"));
        f.dummy();
        f.cast(0);
        f.h.run(5);
        assertEquals(1, f.actions.size());
        assertEquals(2, f.hits.size(), "the tap and the effect's one");
    }

    @Test
    void twoResultsAtOneElementBothLandAndTheSameCurioTwiceCountsOnce() {
        final F f = new F(staff(1, null, null, null, faces("tap"), "o_a", "o_a", "r_two", "r_one", "r_one"));
        f.dummy();
        f.cast(0);
        f.h.run(5);
        assertEquals(1, f.actions.size(), "one source, however often worn, and one action however many results it carries");
        assertEquals(List.of(1, 1, 2), f.hits.stream().map(Battle.HitReport::landed).toList(), "the results in the order of their IDs, neither lost as a repeat");
    }

    @Test
    void aSourcesSettingsChangeTheEffectForItAlone() {
        F f = new F(staff(1, null, null, null, faces("tap"), "o_wide", "r_one"));
        for (int i = 0; i < 6; i++) f.dummy("d" + i, new Vec3(5 + 2 * i, 0, 0));
        f.cast(0);
        f.h.run(2);
        assertEquals(List.of("d0", "d0", "d1", "d2", "d3"), f.struck(), "the tap, then four in a chain where the effect itself reaches one");
        f = new F(staff(1, null, null, null, faces("tap"), "o_fast", "r3"));
        f.dummy();
        f.cast(0);
        f.h.run(100);
        assertEquals(1 + 4, f.hits.size(), "a zone of 40 ticks pulsing every 10: four pulses, where the effect's own is four of 20 in 80");
    }

    @Test
    void oneSourcesChainSetsOffAnothersAndNeitherEverItsOwn() {
        // The author, 2026-12-16: "as long as we keep chaining for being recursive (chain a calls chain b which calls chain a),
        // multi-chaining is a cool possibility."
        final F f = new F(staff(1, null, null, null, faces("tap"), "o_a", "o_b", "r_one"));
        f.dummy();
        f.cast(0);
        f.h.run(10);
        final List<String> made = f.actions.stream().map(a -> a.source().orElseThrow().getPath() + " " + a.action().depth()).sorted().toList();
        assertEquals(List.of("o_a 1", "o_a 2", "o_b 1", "o_b 2"), made, "the tap sets off both, each one's chain sets off the other, and there it ends");
        assertEquals(0, f.h.battle.instruments().drops(Instruments.Drop.DEPTH), "stopped by the sources in the record, not by the depth cap");
        assertTrue(f.h.battle.instruments().drops(Instruments.Drop.OWN_CHAIN) > 0);
    }

    @Test
    void aFriendsCopyOfTheSameSourceIsAnotherSource() {
        // The friend wears the same source, bound to what is struck near them.
        final Definitions defs = EngineRulesTest.with(
                "named_effect", "cantrip_test:ping", "{\"format\":1,\"deliver\":{\"piece\":\"cantrip:chain\",\"targets\":1},\"results\":\"on_hit\"}",
                "curio_source", "cantrip_test:o_near", source("stick", "\"on\":\"hit\",\"as\":\"near\",\"range\":20,\"include_free\":true"),
                "curio_result", "cantrip_test:r_one", source("book", "\"do\":[" + HIT1 + "]"));
        final Harness h = new Harness(defs);
        final Harness.Stand a = h.caster();
        final Harness.Stand b = h.player("friend", true, new Vec3(0, 0, 2));
        h.enemy("dummy", 1000, 0, null, new Vec3(5, 0, 0)).undying = true;
        h.loadout(a, staff(1, null, null, null, faces("s1"), "o_near", "r_one"));
        h.loadout(b, staff(1, null, null, null, List.of(), "o_near", "r_one"));
        final List<String> made = new ArrayList<>();
        h.battle.onAction(x -> made.add(h.pens.stands.get(x.action().caster()).name + " " + x.action().depth()));
        h.battle.cast(a, 0);
        h.run(10);
        assertEquals(List.of("caster 1", "caster 2", "friend 1", "friend 2"), made.stream().sorted().toList());
    }

    @Test
    void o1ChainsFromAChilledCreatureOnceACastAndNotWithinItsCooldown() {
        final F f = new F(staff(1, null, null, null, faces("s3", "s1+l1", "tap"), "o1", "r1", "r2"));
        for (int i = 0; i < 4; i++) f.dummy("d" + i, new Vec3(1.5 + 2 * i, 0, 0));
        f.cast(0);
        assertTrue(f.actions.isEmpty(), "S3's hit comes before its chill");
        f.h.run(10);
        f.hits.clear();
        f.cast(1);
        assertEquals(1, f.actions.size(), "three bolts on a chilled creature, one chain");
        f.h.step();
        assertEquals(List.of("d0", "d0", "d0", "d0", "d1", "d2"), f.struck());
        for (final String d : List.of("d0", "d1", "d2")) assertTrue(f.has(f.h.pens.stands.values().stream().filter(s -> s.name.equals(d)).findFirst().orElseThrow(), "cut_l"), d);
        f.h.run(12);
        f.cast(2);
        assertEquals(1, f.actions.size(), "13 ticks on: still cooling");
        f.h.run(10);
        f.cast(2);
        assertEquals(2, f.actions.size());
    }

    @Test
    void aBreakSetsOffO2WhoseChainMayWakeO1ButNeverItself() {
        // The break meter is the next segment's, so its event is raised here by hand, as that segment will: at a paid hit, and
        // again at each hit of a chain (rule 3 broken on purpose: R1's damage can break a creature, which is what O2 waits for).
        final F f = new F(staff(1, null, null, null, faces("tap", "chill_hit"), "o1", "o2", "r1"));
        for (int i = 0; i < 3; i++) f.dummy("d" + i, new Vec3(5 + 2 * i, 0, 0));
        f.h.pens.stands.values().stream().filter(s -> s.name.equals("d2")).forEach(s -> f.h.give(s, "chill"));
        f.h.battle.onHit(r -> f.h.battle.fire(new Event(Model.EventKind.BREAK, r.hit().record(), Optional.of(f.caster.id), Optional.of(r.target()),
                r.hit().impact(), Optional.empty(), Event.Fields.NONE)));
        f.cast(0);
        f.h.run(10);
        assertEquals(List.of("o2 1", "o1 2"), f.actions.stream().map(a -> a.source().orElseThrow().getPath() + " " + a.action().depth()).toList(),
                "the tap breaks d0: O2's chain reaches the chilled d2 and sets off O1; no break in either sets off O2 again");
    }

    // ---- P8: clarity --------------------------------------------------------------------------------------------------------

    @Test
    void whileATargetIsHeldNothingElseOfTheGroupTakesWhoeverCastsIt() {
        final F f = new F("root_hit", "stun_hit");
        final Harness.Stand friend = f.h.player("friend", true, new Vec3(0, 0, 0.1));
        f.h.loadout(friend, staff(1, faces("root_hit")));
        final Harness.Stand d = f.dummy();
        f.cast(0);
        final long ends = f.h.battle.statuses().get(d.id, rl("rooted")).orElseThrow().oldest().endsAt();
        f.h.run(10);
        f.cast(0);
        f.h.battle.cast(friend, 0);
        f.cast(1);
        assertEquals(3, f.hits.size(), "the rest of each spell lands");
        assertEquals(ends, f.h.battle.statuses().get(d.id, rl("rooted")).orElseThrow().oldest().endsAt(), "the hold keeps its own time");
        assertFalse(f.has(d, "stun"), "a stun is in the group too");
        assertEquals(3, f.h.battle.instruments().drops(Instruments.Drop.CONTROL));
        assertEquals(1, f.events.stream().filter(e -> e.kind() == Model.EventKind.STATUS_APPLIED).count(), "no status_applied for a refused one");
    }

    @Test
    void clarityFollowsAHoldForFiveSecondsAndKeepsOnlyItsOwnGroupOff() {
        final F f = new F("root_hit", "hush_hit");
        final Harness.Stand d = f.dummy();
        f.cast(0);
        f.h.run(39);
        assertTrue(f.has(d, "rooted"));
        f.h.step();
        assertFalse(f.has(d, "rooted"));
        assertTrue(f.has(d, "cantrip:clear_of_holds"));
        f.cast(0);
        assertFalse(f.has(d, "rooted"), "clear of holds");
        f.cast(1);
        assertTrue(f.has(d, "hush"), "a silence is another group");
        f.h.run(99);
        f.cast(0);
        assertFalse(f.has(d, "rooted"), "99 ticks on, still clear");
        f.h.step();
        f.cast(0);
        assertTrue(f.has(d, "rooted"), "100 ticks on, a root takes again");
    }

    @Test
    void aRootCastEveryTickHoldsForTwentyNinePercent() {
        final F f = new F("root_hit");
        final Harness.Stand d = f.dummy();
        int held = 0;
        for (int t = 0; t < 1400; t++) {
            f.h.battle.cast(f.caster, 0);
            if (f.has(d, "rooted")) held++;
            f.h.step();
            if (t % 90 == 0) f.h.battle.restore(f.caster.id, Battle.Avenue.REST, dev.acemagex.cantrip.api.ChargeSelector.ALL, java.util.OptionalInt.empty());
        }
        assertEquals(400, held, "40 of every 140 ticks");
    }

    @Test
    void aHoldTakenOffGivesClarityAndADeathGivesNone() {
        final F f = new F("root_hit", "stun_hit");
        final Harness.Stand d = f.dummy();
        f.cast(1);
        assertTrue(f.h.battle.removeStatus(d.id, rl("stun")));
        assertTrue(f.has(d, "cantrip:clear_of_holds") && f.has(d, "cantrip:clear_of_silence"), "a stun leaves the clarity of both its groups");
        assertFalse(f.h.battle.removeStatus(d.id, rl("cantrip:clear_of_holds")), "clarity itself cannot be cleansed");
        assertTrue(f.has(d, "cantrip:clear_of_holds"));
        final Harness.Stand weak = f.h.enemy("weak", 2, 0, null, new Vec3(3, 0, 0));
        f.cast(0);
        assertTrue(f.has(weak, "rooted"));
        f.cast(0);
        assertFalse(weak.alive());
        assertFalse(f.has(weak, "cantrip:clear_of_holds"));
    }

    @Test
    void clarityFiresNoEventATriggerCouldAnswer() {
        final F f = new F(staff(1, faces("root_hit")), "t_status", "t_status_end");
        f.dummy();
        f.cast(0);
        f.h.run(145);
        assertEquals(List.of("STATUS_APPLIED rooted", "STATUS_ENDED rooted"), f.events.stream().filter(e -> e.fields().status().isPresent())
                .map(e -> e.kind() + " " + e.fields().status().get().getPath()).toList());
        assertEquals(2, f.actions.size());
    }

    @Test
    void clarityIsGivenWhateverTheBudgetsSayAndToAPlayerToo() {
        final F f = new F("root_hit");
        final Harness.Stand rival = f.h.player("rival", false, new Vec3(5, 0, 0));
        f.cast(0);
        f.h.settings = new Settings(0, 0, 0, 8, 0, 600, 100, 60, 20, -100, 8, true);
        f.h.run(40);
        assertTrue(f.has(rival, "cantrip:clear_of_holds"));
    }

    // ---- P9: who a piece reaches ----------------------------------------------------------------------------------------------

    /** A caster with a friend, a pet, a friend's pet and a minion beside them, and a sheep and a wolf that hunts them. */
    private static F company(final String... faces) {
        final F f = new F(faces);
        final Harness.Stand friend = f.h.player("friend", true, new Vec3(0, 0, 1));
        f.h.pens.add(new Harness.Stand("pet", false, true, Nature.NONE, 10, 0, new Vec3(0, 0, -1))).tamedBy = Optional.of(f.caster.id);
        f.h.pens.add(new Harness.Stand("friends_pet", false, true, Nature.NONE, 10, 0, new Vec3(0, 0, -2))).tamedBy = Optional.of(friend.id);
        f.dummy("wolf", new Vec3(3, 0, 0));
        f.h.enemy("sheep", 10, 0, null, new Vec3(4, 0, 0)).hunts = Optional.empty();
        return f;
    }

    private static List<String> warded(final F f) {
        return f.h.pens.stands.values().stream().filter(s -> f.wards(s) > 0).map(s -> s.name).sorted().toList();
    }

    @Test
    void alliesAreEveryPlayerSummonAndPetButNeverTheCasterItself() {
        final F f = company("s5", "bless_allies", "bless_us");
        f.cast(0);
        f.h.run(10);
        f.cast(1);
        assertEquals(List.of("friend", "friends_pet", "minion0", "pet"), warded(f), "\"allies\" leaves the caster out (151 B), and the enemy beside them");
        f.cast(2);
        assertTrue(f.has(f.caster, "rep"), "a file that names self reaches the caster, though a delivery spares it otherwise");
        assertFalse(f.h.pens.stands.values().stream().filter(s -> s.name.equals("wolf")).anyMatch(s -> f.has(s, "rep")));
    }

    @Test
    void alliesFromACreaturesSideAreCreaturesAndItsEnemiesArePlayersWithTheirs() {
        final F f = company("s5");
        f.cast(0);
        final Harness.Stand wolf = f.h.pens.stands.values().stream().filter(s -> s.name.equals("wolf")).findFirst().orElseThrow();
        final List<String> seen = f.h.pens.stands.values().stream().map(s -> s.name + " " + Relations.of(f.h.pens, wolf, s)).sorted().toList();
        assertEquals(List.of("caster ENEMY", "friend ENEMY", "friends_pet ENEMY", "minion0 ENEMY", "pet ENEMY", "sheep ALLY", "wolf SELF"), seen);
        final Harness.Stand minion = f.h.pens.stands.values().stream().filter(s -> s.summon.isPresent()).findFirst().orElseThrow();
        assertEquals(dev.acemagex.cantrip.api.Who.Relation.ALLY, Relations.of(f.h.pens, minion, f.caster), "a summon's allies are its owner's, the owner included");
    }

    @Test
    void aLineCountsOnlyWhomItReachesAndHarmAsksNothing() {
        final F f = new F("line_enemies", "line_all");
        f.h.player("friend", true, new Vec3(2, 0, 0));
        f.dummy("first", new Vec3(4, 0, 0));
        f.dummy("second", new Vec3(6, 0, 0));
        f.cast(0);
        assertEquals(List.of("first"), f.struck(), "one target at most, and the friend in front is not the one");
        f.hits.clear();
        f.cast(1);
        assertEquals(List.of("friend", "first", "second"), f.struck(), "a line that says nothing hits whatever is in its way");
    }

    @Test
    void aZoneReachesOnlyWhomItSays() {
        final F f = company("zone_allies");
        f.cast(0);
        f.h.run(20);
        assertEquals(List.of("friend", "friends_pet", "pet"), warded(f));
    }

    // ---- P10: the chain, and aims that pick for themselves -----------------------------------------------------------------------

    @Test
    void aChainGoesToTheNearestEnemyNotYetReachedWithinItsJump() {
        final F f = new F(staff(1, null, null, null, faces("chill_hit", "tap"), "o1", "r1"));
        f.dummy("a", new Vec3(2, 0, 0));
        f.dummy("far", new Vec3(2, 0, 12));
        f.dummy("c", new Vec3(9, 0, 0));
        f.dummy("b", new Vec3(5, 0, 0));
        f.cast(0);
        f.cast(1);
        f.h.step();
        assertEquals(List.of("a", "a", "b", "c"), f.struck(), "a to b (3), b to c (4); from a, c is past the jump of 5");
    }

    @Test
    void aChainPassesOverPeaceAlliesAndTheSpared() {
        final F f = new F(staff(1, null, null, null, faces("chill_hit", "tap"), "o1", "r1"));
        f.dummy("a", new Vec3(2, 0, 0));
        f.h.enemy("sheep", 10, 0, null, new Vec3(3, 0, 0)).hunts = Optional.empty();
        f.h.player("friend", true, new Vec3(2, 0, 1));
        f.h.enemy("merchant", 10, 0, null, new Vec3(2, 0, -1)).spared = true;                // two of them: reached, they would use up the chain's three
        f.h.enemy("guard", 10, 0, null, new Vec3(3, 0, -1)).spared = true;
        f.dummy("b", new Vec3(6, 0, 0));
        f.cast(0);
        f.cast(1);
        f.h.step();
        assertEquals(List.of("a", "a", "b"), f.struck());
    }

    @Test
    void aCreatureStruckInTheLastThreeSecondsIsNoLongerAtPeaceAndOneThatHuntsAPetIsNot() {
        for (final String why : List.of("struck", "struck long ago", "hunts the pet", "hunts a friend")) {
            final F f = new F(staff(1, null, null, null, faces("chill_hit", "tap"), "o1", "r1"));
            final Harness.Stand sheep = f.h.enemy("sheep", 100, 0, null, new Vec3(1, 0, 0));
            sheep.hunts = Optional.empty();
            final Harness.Stand pet = f.h.pens.add(new Harness.Stand("pet", false, true, Nature.NONE, 10, 0, new Vec3(0, 0, -3)));
            pet.tamedBy = Optional.of(f.caster.id);
            final Harness.Stand friend = f.h.player("friend", true, new Vec3(0, 0, 3));
            if (why.startsWith("struck")) f.cast(1);
            if (why.equals("hunts the pet")) sheep.hunts = Optional.of(pet.id);
            if (why.equals("hunts a friend")) sheep.hunts = Optional.of(friend.id);
            f.h.run(why.equals("struck") ? 59 : 61);                 // the chain leaves a tick after the hit, and looks then
            f.hits.clear();
            sheep.pos = new Vec3(5, 0, 0);
            f.dummy("a", new Vec3(3, 0, 0));
            f.cast(0);
            f.cast(1);
            f.h.step();
            final boolean reached = why.equals("struck") || why.equals("hunts the pet");
            assertEquals(reached ? List.of("a", "a", "sheep") : List.of("a", "a"), f.struck(), why);
        }
    }

    // ---- P11: up_to and max_active ------------------------------------------------------------------------------------------------

    @Test
    void wardsFillUpToANumberAndDoNotAddOn() {
        final F f = new F("shield");
        f.cast(0);
        assertEquals(3, f.wards(f.caster));
        f.cast(0);
        assertEquals(4, f.wards(f.caster));
        f.cast(0);
        assertEquals(4, f.wards(f.caster));
        f.h.battle.statuses().addWards(f.caster.id, 2, java.util.OptionalInt.empty());
        f.cast(0);
        assertEquals(6, f.wards(f.caster), "one already past it is never cut down");
    }

    @Test
    void aSummonOfWhichThereMayBeOneReplacesTheOneStandingWhicheverSpellMadeIt() {
        final F f = new F("titan", "titan_two", "s5");
        f.cast(0);
        assertEquals(1, f.events.stream().filter(e -> e.kind() == Model.EventKind.SUMMON_MADE).count(), "three at once would be two wasted");
        final UUID first = f.h.pens.stands.values().stream().filter(s -> s.summon.isPresent()).findFirst().orElseThrow().id;
        f.cast(2);
        f.h.run(10);
        f.cast(1);
        assertFalse(f.h.pens.stands.containsKey(first));
        assertEquals(2, f.h.pens.stands.values().stream().filter(s -> s.summon.isPresent()).count(), "the wolf of S5 is another creature and stays");
        assertEquals(List.of("dismissed"), f.events.stream().filter(e -> e.kind() == Model.EventKind.SUMMON_LOST).map(e -> e.fields().reason().orElse("?")).toList());
    }

    @Test
    void replacingWorksAtTheSummonCap() {
        final F f = new F("titan", "s5");
        f.h.settings = new Settings(4, 48, 24, 8, 64, 600, 100, 60, 20, -100, 2, true);
        f.cast(0);
        f.cast(1);
        f.h.run(10);
        f.cast(0);
        assertEquals(1, f.events.stream().filter(e -> e.kind() == Model.EventKind.SUMMON_LOST).count(), "two of two stand, and the new titan still takes the old one's place");
        f.cast(1);
        assertEquals(1, f.h.battle.instruments().drops(Instruments.Drop.SUMMON_CAP), "a control: the cap still stops a third");
    }
}
