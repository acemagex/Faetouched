package dev.acemagex.cantrip.engine;

import static dev.acemagex.cantrip.engine.Harness.c;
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
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** One test for each rule of the author's enemies (2026-12-14 and 16; the contract's 2.11 to 2.14, E1 to E14), on the slice
 *  and fixture files read by the real reader. */
class EnemyRulesTest {

    private static String q(final String json) {
        return json.replace('\'', '"');
    }

    /** A small burst on the aimed creature, with no recovery to wait for. */
    private static String at(final String onHit) {
        return q("{'format':1,'tags':[],'stats':{'range':30,'max_charges':999,'recovery':0},'recharge':'cantrip_test:heavy',"
                + "'cast':{'piece':'burst','radius':0.5,'on_hit':[" + onHit + "]}}");
    }

    private static String hit(final String element, final int amount) {
        return at("{'piece':'damage','element':'cantrip:" + element + "','amount':" + amount + "}");
    }

    private static String trigger(final String rest) {
        return q("{'format':1,'duration':'permanent','boon':{'triggers':[{" + rest + "}]}}");
    }

    private static String tag(final String kind) {
        return q("{'format':1,'kind':'" + kind + "'}");
    }

    private static final String WARD_BEARER = "'do':[{'piece':'self','do':[{'piece':'ward','amount':1}]}]";

    private static final Definitions DEFS = EngineRulesTest.with(
            "spell", "cantrip_test:f10", hit("fire", 10),
            "spell", "cantrip_test:p10", hit("physical", 10),
            "spell", "cantrip_test:i10", hit("ice", 10),
            "spell", "cantrip_test:d10", hit("dark", 10),
            "spell", "cantrip_test:wide", q("{'format':1,'tags':[],'stats':{'range':30,'max_charges':999,'recovery':0},'recharge':'cantrip_test:heavy',"
                    + "'cast':{'piece':'burst','radius':6,'on_hit':[{'piece':'damage','element':'cantrip:physical','amount':10}]}}"),
            "spell", "cantrip_test:ward_it", at("{'piece':'ward','amount':2}"),
            "spell", "cantrip_test:mend", at("{'piece':'heal','amount':5}"),
            "spell", "cantrip_test:root_it", at("{'piece':'status','status':'cantrip_test:rooted'}"),
            "spell", "cantrip_test:strip", at("{'piece':'remove_status','status':'cantrip_test:coat'},{'piece':'remove_status','status':'cantrip:clear_of_holds'}"),
            "status", "cantrip_test:fire_cut", q("{'format':1,'duration':400,'boon':{'resistances':{'cantrip:fire':-300}}}"),
            // Kinds, Types and Species
            "tag", "cantrip_test:ka", tag("creature_kind"), "tag", "cantrip_test:kb", tag("creature_kind"), "tag", "cantrip_test:ghost", tag("creature_kind"),
            "tag", "cantrip_test:ta", tag("creature_type"), "tag", "cantrip_test:tb", tag("creature_type"), "tag", "cantrip_test:coated", tag("creature_type"),
            "tag", "cantrip_test:mourner", tag("species"), "tag", "cantrip_test:boss", tag("species"), "tag", "cantrip_test:twin", tag("species"),
            "tag", "cantrip_test:popper", tag("species"),
            "kind", "cantrip_test:ka", q("{'format':1,'entities':['minecraft:husk','minecraft:stray'],'priority':1,'immunities':{'cantrip:fire':100,'cantrip:ice':150}}"),
            "kind", "cantrip_test:kb", q("{'format':1,'entities':['minecraft:husk','#minecraft:skeletons'],'priority':2,'immunities':{'cantrip:fire':20}}"),
            "kind", "cantrip_test:ghost", q("{'format':1,'entities':['minecraft:phantom'],'immunities':{'cantrip:physical':100},"
                    + "'triggers':[{'on':'hit_pre','as':'target','include_free':true,'match':{'element':'cantrip:dark'},'do':[{'piece':'modify_hit','percent':50}]}]}"),
            "type", "cantrip_test:ta", q("{'format':1,'entities':['minecraft:husk','minecraft:stray','minecraft:drowned'],'resistances':{'cantrip:dark':30,'cantrip:physical':80}}"),
            "type", "cantrip_test:tb", q("{'format':1,'entities':['minecraft:stray','minecraft:drowned'],'resistances':{'cantrip:dark':-50,'cantrip:physical':80}}"),
            // The contract's own example: a coat an Ice hit turns into an opening, and that puts itself back.
            "status", "cantrip_test:coat", q("{'format':1,'duration':'permanent','boon':{'resistances':{'cantrip:fire':100,'cantrip:physical':75}}}"),
            "status", "cantrip_test:opening", q("{'format':1,'duration':160,'boon':{'resistances':{'cantrip:physical':-50}}}"),
            "type", "cantrip_test:coated", q("{'format':1,'entities':['minecraft:witch'],'statuses':['cantrip_test:coat'],'triggers':["
                    + "{'on':'cantrip:hit','as':'target','match':{'element':'cantrip:ice','target_status':'cantrip_test:coat'},'include_periodic':true,'include_minions':true,'cooldown':80,"
                    + "'do':[{'piece':'remove_status','status':'cantrip_test:coat'},{'piece':'status','status':'cantrip_test:opening'}]},"
                    + "{'on':'cantrip:status_ended','as':'target','match':{'status':'cantrip_test:opening'},'include_free':true,'include_periodic':true,'include_minions':true,"
                    + "'do':[{'piece':'status','status':'cantrip_test:coat'}]}]}"),
            // Thirty of these answer each other's deaths.
            "species", "cantrip_test:mourner", q("{'format':1,'entities':['minecraft:vex'],'kind':'cantrip_test:k1','triggers':[{'on':'died','as':'near','range':40,"
                    + "'match':{'relation':'ally'},'include_free':true,'include_periodic':true,'include_minions':true,"
                    + "'do':[{'piece':'burst','radius':1.2,'who':['self','ally'],'on_hit':[{'piece':'damage','element':'cantrip:physical','amount':50,'hits_caster':true}]}]}]}"),
            "species", "cantrip_test:boss", q("{'format':1,'entities':['minecraft:warden'],'kind':'cantrip_test:k1','types':['cantrip_test:ta'],'resistances':{'cantrip:dark':7},"
                    + "'break':{'share':10,'window':40,'lockout':20},'clarity':{'cantrip:immobilize':200}}"),
            "species", "cantrip_test:twin", q("{'format':1,'entities':['minecraft:cave_spider'],'kind':'cantrip_test:k1','triggers':[{'on':'warded','as':'near','range':20,"
                    + "'match':{'same_species':true,'relation':'ally'},'include_free':true," + WARD_BEARER + "}]}"),
            "species", "cantrip_test:popper", q("{'format':1,'entities':['minecraft:creeper'],'kind':'cantrip_test:k1','triggers':[{'on':'died','as':'target','include_free':true,"
                    + "'do':[{'piece':'burst','radius':3,'who':'enemies','on_hit':[{'piece':'damage','element':'cantrip:fire','amount':4}]}]}]}"),
            "spell", "cantrip_test:i100", hit("ice", 100),
            "tag", "cantrip_test:kc", tag("creature_kind"), "tag", "cantrip_test:kd", tag("creature_kind"), "tag", "cantrip_test:tc", tag("creature_type"), "tag", "cantrip_test:td", tag("creature_type"),
            "tag", "cantrip_test:te", tag("creature_type"), "tag", "cantrip_test:tf", tag("creature_type"),
            "kind", "cantrip_test:kc", q("{'format':1,'entities':['minecraft:bogged'],'priority':3,'triggers':[{'on':'moved','as':'near','range':17," + WARD_BEARER + "}]}"),
            "kind", "cantrip_test:kd", q("{'format':1,'entities':['minecraft:bogged'],'priority':3}"),
            "type", "cantrip_test:tc", q("{'format':1,'entities':['minecraft:slime'],'resistances':{'cantrip:ice':{'type':'heddle:constant','value':-12.7}}}"),
            "type", "cantrip_test:td", q("{'format':1,'entities':['minecraft:pillager'],'triggers':[{'on':'hit_pre','as':'caster','do':[{'piece':'modify_hit','percent':50}]}]}"),
            "type", "cantrip_test:te", q("{'format':1,'triggers':[{'on':'resisted','as':'near','range':18," + WARD_BEARER + "}]}"),
            "type", "cantrip_test:tf", q("{'format':1,'entities':['minecraft:llama'],'statuses':['cantrip_test:t_curse']}"),
            "status", "cantrip_test:t_enemy_casts", trigger("'on':'cast','as':'near','range':30,'match':{'relation':'enemy'},'include_free':true," + WARD_BEARER),
            // a player's triggers
            "status", "cantrip_test:t_kill", trigger("'on':'kill','include_free':true,'include_minions':true," + WARD_BEARER),
            "status", "cantrip_test:t_kill_enemy", trigger("'on':'kill','match':{'relation':'enemy'},'include_free':true,'include_minions':true," + WARD_BEARER),
            "status", "cantrip_test:t_kill_ally", trigger("'on':'kill','match':{'relation':'ally'},'include_free':true,'include_minions':true," + WARD_BEARER),
            "status", "cantrip_test:t_died", trigger("'on':'died','as':'near','range':30,'include_free':true," + WARD_BEARER),
            "status", "cantrip_test:t_died_enemy", trigger("'on':'died','as':'near','range':30,'match':{'relation':'enemy'},'include_free':true," + WARD_BEARER),
            "status", "cantrip_test:t_died_ally", trigger("'on':'died','as':'near','range':30,'match':{'relation':'ally'},'include_free':true," + WARD_BEARER),
            "status", "cantrip_test:t_lost", trigger("'on':'summon_lost','as':'owner','include_free':true," + WARD_BEARER),
            "status", "cantrip_test:t_lost_enemy", trigger("'on':'summon_lost','as':'owner','match':{'relation':'enemy'},'include_free':true," + WARD_BEARER),
            "status", "cantrip_test:t_lost_ally", trigger("'on':'summon_lost','as':'owner','match':{'relation':'ally'},'include_free':true," + WARD_BEARER),
            "status", "cantrip_test:t_lost_self", trigger("'on':'summon_lost','as':'owner','match':{'relation':'self'},'include_free':true," + WARD_BEARER),
            "status", "cantrip_test:t_near_lost_enemy", trigger("'on':'summon_lost','as':'near','range':30,'match':{'relation':'enemy'},'include_free':true," + WARD_BEARER),
            "status", "cantrip_test:t_near_lost_ally", trigger("'on':'summon_lost','as':'near','range':30,'match':{'relation':'ally'},'include_free':true," + WARD_BEARER),
            "status", "cantrip_test:t_hit_broken", trigger("'on':'hit','match':{'broken':true}," + WARD_BEARER),
            "status", "cantrip_test:t_hit_whole", trigger("'on':'hit','match':{'broken':false}," + WARD_BEARER),
            "status", "cantrip_test:t_died_broken", trigger("'on':'died','match':{'broken':true}," + WARD_BEARER),
            "status", "cantrip_test:t_healed", trigger("'on':'healed','as':'near','range':30,'match':{'reason':'game'},'include_free':true," + WARD_BEARER),
            "status", "cantrip_test:t_curse", trigger("'on':'hit','as':'target','include_free':true,'do':[{'piece':'ward','amount':1}]"),
            "enchantment", "cantrip_test:n_marks", q("{'format':1,'break_effect':[{'piece':'damage','element':'cantrip:arcane','amount':1}]}"),
            "enchantment", "cantrip_test:n_summons", q("{'format':1,'break_effect':[{'piece':'cast','spell':'cantrip_test:wide'}]}"));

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

        /** An enemy of an entity type, five blocks off unless told; it cannot die. */
        Harness.Stand dummy(final String entity, final float health) {
            final Harness.Stand d = mortal(entity, health);
            d.undying = true;
            return d;
        }

        Harness.Stand mortal(final String entity, final float health) {
            return h.enemy(entity == null ? "unnamed" : entity, health, 0, entity, new Vec3(5, 0, 0));
        }

        void cast(final int face) {
            assertEquals(Battle.CastResult.CAST, h.battle.cast(caster, face));
        }

        List<Integer> landed() {
            return hits.stream().map(Battle.HitReport::landed).toList();
        }

        List<String> kinds(final Model.EventKind... of) {
            final List<Model.EventKind> wanted = List.of(of);
            return events.stream().filter(e -> wanted.contains(e.kind())).map(e -> e.kind() + e.fields().reason().map(r -> " " + r).orElse("")).toList();
        }

        long effects() {
            return actions.stream().filter(Battle.Admitted::breakEffect).count();
        }

        boolean broken(final Harness.Stand s) {
            return h.battle.breaks().broken(s.id, h.tick);
        }

        int fill(final Harness.Stand s) {
            return h.battle.breaks().fill(s.id);
        }

        int wards(final Harness.Stand s) {
            return h.battle.statuses().wards(s.id);
        }

        boolean has(final Harness.Stand s, final String status) {
            return h.battle.statuses().get(s.id, rl(status)).isPresent();
        }

        double sword(final Harness.Stand target, final double amount) {
            return h.battle.weaponHit(caster, target, List.of(new Battle.WeaponPart(c("physical"), amount)), Optional.empty());
        }

        Harness.Stand minion() {
            return h.pens.stands.values().stream().filter(s -> s.summon.isPresent() && s.alive()).findFirst().orElseThrow();
        }
    }

    private static Nature nature(final String entity, final String... tags) {
        return DEFS.nature(ResourceLocation.withDefaultNamespace(entity), t -> List.of(tags).contains(t.toString()));
    }

    // ---- a tiny caster -------------------------------------------------------------------------------------------------------

    @Test
    void aTinyCastersSpellDoesNothingToWhoIsLarger() {
        final F f = new F(staff(1, null, null, "n_marks", faces("f10", "root_it", "mend", "ward_it")));
        final Harness.Stand m = f.mortal(null, 100);
        m.health = 90;
        f.caster.tiny = true;
        for (int i = 0; i < 4; i++) {
            f.cast(i);
            f.h.run(1);
        }
        assertEquals(90, m.health, "neither hurt nor healed");
        assertEquals(List.of(), f.landed());
        assertEquals(1, m.brushed, "one hit was felt");
        assertEquals(0, f.wards(m));
        assertFalse(f.has(m, "cantrip_test:rooted"));
        assertEquals(0, f.fill(m), "nothing toward a break");
        m.tiny = true;
        f.cast(0);
        f.h.run(1);
        assertEquals(80, m.health, "among the tiny all is as ever");
        m.tiny = false;
        f.caster.tiny = false;
        f.cast(0);
        assertEquals(70, m.health, "and at full size");
    }

    @Test
    void aTinyCastersHelpReachesOnlyATinyFriend() {
        final F f = new F(staff(1, faces("f10")));
        final Harness.Stand friend = f.h.player("friend", true, new Vec3(5, 0, 5));
        f.caster.tiny = true;
        assertFalse(f.h.battle.give(friend, rl("fire_cut"), Optional.of(f.caster.id)));
        assertTrue(f.h.battle.give(f.caster, rl("fire_cut"), Optional.of(f.caster.id)), "on themselves it works");
        friend.tiny = true;
        assertTrue(f.h.battle.give(friend, rl("fire_cut"), Optional.of(f.caster.id)));
    }

    @Test
    void aTinyCasterCallsNobodyAndTheirSummonsLeave() {
        final F f = new F(staff(1, faces("s5")));
        final Harness.Stand m = f.dummy(null, 100);
        f.cast(0);
        f.h.run(40);
        assertEquals(1, f.h.pens.stands.values().stream().filter(s -> s.summon.isPresent()).count());
        f.caster.tiny = true;
        final double before = m.taken;
        f.h.run(1);
        assertEquals(0, f.h.pens.stands.values().stream().filter(s -> s.summon.isPresent() && s.alive()).count(), "it left");
        assertEquals(before, m.taken, "without a last blow");
        final int left = f.h.books.get(f.caster.id).current(rl("s5"), 99);
        assertEquals(Battle.CastResult.TOO_SMALL, f.h.battle.cast(f.caster, 0));
        assertEquals(left, f.h.books.get(f.caster.id).current(rl("s5"), 99), "no charge is spent");
    }

    // ---- E1, E2: who is what -------------------------------------------------------------------------------------------------

    @Test
    void aSpeciesIsTheWholeAnswerAndElseOneKindAndEveryTypeFallOnACreature() {
        assertEquals(new Nature(Optional.of(rl("k2")), List.of(rl("y1")), Optional.of(rl("c1"))), nature("iron_golem"));
        assertEquals(new Nature(Optional.of(rl("kb")), List.of(rl("ta")), Optional.empty()), nature("husk"), "two Kinds name a husk: the higher priority, never both");
        assertEquals(new Nature(Optional.of(rl("ka")), List.of(rl("ta"), rl("tb")), Optional.empty()), nature("stray"));
        assertEquals(Optional.of(rl("kb")), nature("stray", "minecraft:skeletons").kind(), "a list may name one of the game's tags");
        assertEquals(Optional.of(rl("kc")), nature("bogged").kind(), "at equal priority the lower ID");
        assertEquals(Nature.NONE, nature("pig"));
    }

    @Test
    void aPlayersSummonHasNoKindNoTypesAndNoMeter() {
        // A silverfish stands at Fire -25 and breaks at 3; made by a player it is neither.
        final F f = new F("f10");
        final Harness.Stand d = f.dummy("silverfish", 12);
        f.cast(0);
        assertEquals(List.of(13), f.landed());
        assertTrue(f.broken(d));
        assertTrue(f.h.battle.natural(d), "a control: a creature's own");
        d.summon = Optional.of(new Combatant.SummonRecord(f.caster.id, CastRecord.paid(99, f.caster.id, CastRecord.About.NOTHING, 0), c("physical"), 1, 10_000));
        assertFalse(f.h.battle.natural(d), "nor is it shown to have any");
        f.hits.clear();
        f.h.battle.breaks().forget(d.id);
        f.cast(0);
        assertEquals(List.of(10), f.landed());
        assertFalse(f.broken(d));
    }

    // ---- E3: resistance, in the contract's order ------------------------------------------------------------------------------

    @Test
    void typesAndTheSpeciesAddAndEachStatusCountsOnce() {
        F f = new F("d10");
        f.dummy("drowned", 1000);
        f.cast(0);
        assertEquals(List.of(12), f.landed(), "30 and -50: -20");
        f = new F("d10");
        f.dummy("warden", 10_000);
        f.cast(0);
        assertEquals(List.of(7), f.landed(), "the Type's 30 and the Species' own 7: 6.3, up to 7");
        f = new F("i100");
        f.dummy("slime", 10_000);
        f.cast(0);
        assertEquals(List.of(112), f.landed(), "a quantity of -12.7 counts -12");
    }

    @Test
    void whatShowsACreatureForGoodLeavesItsStatusesAndItsBreakOut() {
        final F f = new F("f10");
        final Harness.Stand d = f.dummy("silverfish", 12);
        final Harness.Stand s = f.h.enemy("cursed", 1000, 0, "silverfish", new Vec3(40, 0, 0));
        f.h.battle.statuses().apply(s.id, DEFS.statuses().get(rl("fire_cut")), CastRecord.reactive(0, s.id), 0, java.util.OptionalInt.of(400));
        assertEquals(-325, f.h.battle.resistanceNow(s, c("fire")), "a control: the status counts for a hit");
        assertEquals(-25, f.h.battle.ownResistance(s, c("fire")), "and shows itself");
        assertEquals(new Battle.MeterNow(0, 0), f.h.battle.meterNow(d));
        f.cast(0);
        assertEquals(-50, f.h.battle.resistanceNow(d, c("fire")), "a control: broken, its weakness is doubled");
        assertEquals(-25, f.h.battle.ownResistance(d, c("fire")), "a break rewrites nothing");
        assertEquals(new Battle.MeterNow(100, f.h.battle.keep(d.id).orElseThrow().meter().orElseThrow().broken()), f.h.battle.meterNow(d));
        assertTrue(f.h.battle.meterNow(d).broken() > 0);
        assertEquals(100, f.h.battle.ownResistance(f.h.enemy("bones", 20, 0, "stray", new Vec3(60, 0, 0)), c("fire")), "a Kind's immunity");
        final Harness.Stand golem = f.h.enemy("golem", 1000, 0, "iron_golem", new Vec3(80, 0, 0));
        f.sword(golem, 50);
        assertEquals((int) (100L * f.fill(golem) / Breaks.size(1000, f.h.settings.breaks().share())), f.h.battle.meterNow(golem).fill(), "part of the way there");
        assertTrue(f.h.battle.meterNow(golem).fill() > 0);
    }

    @Test
    void aKindsImmunityStandsInPlaceOfEverythingAStatusIncluded() {
        final F f = new F("f10", "i10");
        final Harness.Stand d = f.dummy("stray", 1000);
        f.h.battle.statuses().apply(d.id, DEFS.statuses().get(rl("fire_cut")), CastRecord.reactive(0, d.id), 0, java.util.OptionalInt.of(400));
        f.cast(0);
        assertTrue(f.hits.isEmpty(), "Fire 100 with a -300 status on it: still immune (the author: a break is the only way past)");
        assertEquals(0, f.fill(d));
        d.health = 500;
        f.cast(1);
        assertEquals(505, d.health, 1e-6, "a value past 100 heals");
        final F g = new F("f10");
        g.dummy("husk", 1000);
        g.cast(0);
        assertEquals(List.of(8), g.landed(), "one below 100 fixes the element there: 20");
    }

    @Test
    void aCreaturesPhysicalIsHeldAt99AndAPlayersIsNot() {
        F f = new F("p10");
        f.dummy("phantom", 1000);
        f.cast(0);
        assertEquals(List.of(1), f.landed(), "a Kind immune to Physical stands at 99");
        f = new F("p10");
        f.dummy("stray", 1000);
        f.cast(0);
        assertEquals(List.of(1), f.landed(), "so do two Types that add up to 160");
        f.h.settings = Settings.DEFAULTS.withPhysical(150, Settings.PHYSICAL);
        f.cast(0);
        assertEquals(1, f.hits.size(), "a control: with the ceiling raised to 150 it lands nothing, and heals");
        f.h.settings = Settings.DEFAULTS.withPhysical(99, Set.of(c("ice")));
        f.hits.clear();
        f.cast(0);
        assertTrue(f.hits.isEmpty(), "the ceiling is on the elements the setting names");
    }

    @Test
    void aBreakHalvesEveryResistanceAndDoublesEveryWeakness() {
        final int[][] rows = {{0, 0, 10}, {50, 25, 8}, {99, 49, 6}, {100, 50, 5}, {150, 75, 3}, {-50, -100, 20}, {-100, -200, 30}, {75, 37, 7}, {201, 100, 0}, {-75, -150, 25}};
        for (final int[] r : rows) {
            assertEquals(r[1], DamageFunction.broken(r[0]), r[0] + " broken");
            assertEquals(r[2], DamageFunction.lands(10, DamageFunction.broken(r[0]), 0, Rounding.UP), "a hit of 10 at " + r[0]);
        }
        // In a fight: an immunity gives way. The stray's Fire 100 counts 50 once another element has broken it.
        final F f = new F("f10", "d10");
        final Harness.Stand d = f.dummy("stray", 40);
        f.cast(0);
        assertTrue(f.hits.isEmpty());
        f.cast(1);
        assertTrue(f.broken(d));
        f.hits.clear();
        f.cast(0);
        assertEquals(List.of(5), f.landed());
    }

    // ---- E4, E5: the meter and the break step --------------------------------------------------------------------------------

    @Test
    void theMeterIsAShareOfHealthFilledByWhatLandsAndDoubleOnAWeakness() {
        assertEquals(5, Breaks.size(20, 25));
        assertEquals(6, Breaks.size(21, 25), "rounded up");
        assertEquals(1, Breaks.size(1, 25), "at least 1");
        final F f = new F("p10", "f10");
        final Harness.Stand plain = f.dummy(null, 400);
        f.cast(0);
        assertEquals(10, f.fill(plain));
        final F g = new F("f10");
        final Harness.Stand weak = g.dummy("silverfish", 400);
        g.cast(0);
        assertEquals(26, g.fill(weak), "10 Fire at -25 lands 13 and fills 26");
        g.h.settings = Settings.DEFAULTS.withBreaks(new Settings.Breaks(25, 50, 100, 0, 100));
        g.cast(0);
        assertEquals(26 + 20, g.fill(weak), "at 50 percent more, 19.5, up to 20");
    }

    @Test
    void theHitThatBreaksLandsAtItsUnbrokenValueAndTheNextAtTheBroken() {
        final F f = new F("s2");
        final Harness.Stand e2 = f.h.pen("E2").get(0);
        e2.undying = true;
        f.cast(0);
        assertEquals(List.of(15), f.landed(), "10 Lightning at -50; judged first: 30 of 15");
        assertTrue(f.broken(e2));
        f.h.run(30);
        f.cast(0);
        assertEquals(List.of(15, 20), f.landed(), "at -100 now");
    }

    @Test
    void whatDoesNotFillAMeter() {
        final F f = new F("f10", "ward_it", "p10", "i10");
        final Harness.Stand d = f.dummy("stray", 40);
        f.cast(0);
        f.cast(3);
        assertEquals(0, f.fill(d), "an immune hit, and a heal");
        f.cast(1);
        f.cast(2);
        assertEquals(0, f.fill(d), "a hit a ward stops");
        f.h.battle.hurt(d, Optional.of(f.caster.id), true, 30);
        f.h.battle.statuses().spendWard(d.id);
        assertEquals(0, f.fill(d), "damage that is neither a spell's nor a weapon hit's");
        f.cast(2);
        assertEquals(1, f.fill(d), "a control: the same hit with no ward fills what it lands");
    }

    @Test
    void aBreakLastsItsWindowThenThePauseThenTheSameMeterAgain() {
        final F f = new F("p10");
        final Harness.Stand d = f.dummy(null, 40);
        f.cast(0);
        assertTrue(f.broken(d));
        f.h.run(99);
        assertTrue(f.broken(d), "broken through tick 99");
        f.h.run(1);
        assertFalse(f.broken(d));
        assertEquals(List.of("BREAK", "BREAK_ENDED window"), f.kinds(Model.EventKind.BREAK, Model.EventKind.BREAK_ENDED));
        f.cast(0);
        f.h.run(99);
        f.cast(0);
        assertFalse(f.broken(d), "nothing fills it in the pause");
        assertEquals(0, f.fill(d));
        f.h.run(1);
        f.cast(0);
        assertTrue(f.broken(d), "the same meter, no larger");
    }

    @Test
    void aHitOnTheVeryTickAWindowEndsMeetsNoBreak() {
        // The harness casts between ticks: at tick 100 the window is over though the battle has not ticked since.
        final F f = new F("f10", "d10");
        final Harness.Stand d = f.dummy("stray", 40);
        f.cast(1);
        f.h.run(99);
        f.h.tick++;
        f.hits.clear();
        f.cast(0);
        assertTrue(f.hits.isEmpty(), "immune again");
        assertEquals(1, f.kinds(Model.EventKind.BREAK_ENDED).size(), "and the end was said once, at the hit");
        f.h.battle.tick();
        assertEquals(1, f.kinds(Model.EventKind.BREAK_ENDED).size());
        assertFalse(f.broken(d));
    }

    @Test
    void aSpeciesMayHaveItsOwnShareWindowAndPause() {
        final F f = new F("i10");
        final Harness.Stand boss = f.dummy("warden", 300);
        f.cast(0);
        f.cast(0);
        assertFalse(f.broken(boss));
        f.cast(0);
        assertTrue(f.broken(boss), "a share of 10: 30 points, where the pack's 25 is 75");
        f.h.run(40);
        assertFalse(f.broken(boss));
        f.cast(0);
        assertEquals(0, f.fill(boss));
        f.h.run(20);
        f.cast(0);
        assertEquals(10, f.fill(boss), "its pause is 20");
    }

    @Test
    void aMeterKeepsItsFillUnlessThePackSetsADecay() {
        F f = new F("p10");
        Harness.Stand d = f.dummy(null, 400);
        f.cast(0);
        f.h.run(3000);
        assertEquals(10, f.fill(d));
        f = new F("p10");
        d = f.dummy(null, 400);
        f.h.settings = Settings.DEFAULTS.withBreaks(new Settings.Breaks(25, 100, 100, 60, 100));
        f.cast(0);
        f.h.run(40);
        f.cast(0);
        f.h.run(59);
        assertEquals(20, f.fill(d));
        f.h.run(1);
        assertEquals(0, f.fill(d), "60 ticks after the last fill");
    }

    @Test
    void theMeterFollowsACreaturesMaximumHealth() {
        final F f = new F("p10");
        final Harness.Stand d = f.h.pens.add(new Harness.Stand("grows", false, false, Nature.NONE, 40, 0, new Vec3(5, 0, 0)) {
            @Override public double maxHealth() {
                return f.h.tick < 5 ? 400 : 60;
            }
        });
        d.undying = true;
        f.cast(0);
        assertFalse(f.broken(d), "10 of 100");
        f.h.run(5);
        f.cast(0);
        assertTrue(f.broken(d), "20 of 15");
    }

    @Test
    void aFloorNeverUndoesABreak() {
        final Definitions defs = EngineRulesTest.with("spell", "cantrip_test:p10", hit("physical", 10), "status", "cantrip_test:firm", q("{'format':1,'duration':'permanent','controls':[{'floor':40}]}"));
        final Harness h = new Harness(defs);
        h.loadout(h.caster(), staff(1, faces("p10")));
        final Harness.Stand d = h.enemy("firm", 40, 0, null, new Vec3(5, 0, 0));
        h.give(d, "firm");
        h.battle.cast(h.caster(), 0);
        assertEquals(40, d.health, 1e-6);
        assertTrue(h.battle.breaks().broken(d.id, h.tick));
    }

    // ---- E10: the enchantment's break effect ---------------------------------------------------------------------------------

    @Test
    void theEffectFiresOnceABreakForEachPlayerAndAfterTheHit() {
        final F f = new F(staff(1, null, null, "n1", faces("p10")));
        final Harness.Stand friend = f.h.player("friend", true, new Vec3(5, 0, 5));
        f.h.loadout(friend, staff(1, null, null, "n1", faces("p10")));
        final Harness.Stand d = f.dummy("silverfish", 40);
        f.cast(0);
        assertEquals(List.of(10), f.landed());
        assertEquals(1, f.effects(), "the breaking hit is a qualifying hit");
        f.h.step();
        assertEquals(List.of(10, 5), f.landed(), "at the end of the tick, 6 Arcane at 50 broken to 25: 4.5, up to 5");
        f.cast(0);
        f.h.battle.cast(friend, 0);
        f.h.run(5);
        assertEquals(2, f.effects(), "the friend's own, once; the caster has had theirs");
        f.h.run(200);
        f.cast(0);
        assertTrue(f.broken(d));
        assertEquals(3, f.effects(), "the next break is another");
    }

    @Test
    void anEffectOnAOneShotLeavesTheKillWithTheHit() {
        final F f = new F(staff(1, null, null, "n1", faces("p10")), "t_died_broken");
        final Harness.Stand d = f.mortal(null, 8);
        f.cast(0);
        f.h.run(5);
        assertFalse(d.alive());
        assertEquals(1, f.effects(), "a hit that breaks and kills still fires it (the author, 120 C)");
        assertEquals(1, f.hits.size(), "and it finds nothing left to hurt");
        assertEquals(List.of("BREAK", "HIT", "KILL", "DIED", "BREAK_ENDED death"),
                f.kinds(Model.EventKind.BREAK, Model.EventKind.HIT, Model.EventKind.KILL, Model.EventKind.DIED, Model.EventKind.BREAK_ENDED));
        assertEquals(1, f.wards(f.caster), "a trigger on died still finds the victim broken");
    }

    @Test
    void anEffectThatKillsGivesOneKillOneDeathOneEnd() {
        final F f = new F(staff(1, null, null, "n1", faces("p10")));
        f.mortal(null, 14);
        f.cast(0);
        f.h.run(5);
        assertEquals(List.of("KILL", "DIED", "BREAK_ENDED death"), f.kinds(Model.EventKind.KILL, Model.EventKind.DIED, Model.EventKind.BREAK_ENDED));
        final Event kill = f.events.stream().filter(e -> e.kind() == Model.EventKind.KILL).findFirst().orElseThrow();
        assertTrue(kill.record().fromBreak() && kill.record().free());
        assertEquals(1, kill.record().depth());
    }

    @Test
    void aSummonsBlowIsItsOwnAndItsOwnersOnlyToTheRecord() {
        final F f = new F(staff(1, null, null, "n1", faces("s5", "s1")));
        final Harness.Stand d = f.dummy(null, 1000);
        f.cast(0);
        final List<Event> hurts = new ArrayList<>();
        f.h.battle.onEvent(e -> { if (e.kind() == Model.EventKind.HURT) hurts.add(e); });
        f.h.battle.minionHit(f.minion().id, d.id);
        assertEquals(List.of(Optional.of(f.minion().id)), hurts.stream().map(Event::striker).toList());
        assertEquals(List.of(Optional.of(f.caster.id)), hurts.stream().map(Event::caster).toList());
        f.h.run(20);
        hurts.clear();
        f.cast(1);
        f.h.run(5);
        assertEquals(Optional.of(f.caster.id), hurts.get(0).striker(), "a spell's own is its caster's");
    }

    @Test
    void onlyAHitOfASpellOnTheStaffFiresIt() {
        // A minion's attack and a zone's pulse do (the author, 127 A); a curio's chain, a spell no longer on the staff and a
        // staff with no enchantment do not.
        F f = new F(staff(1, null, null, "n1", faces("s5")));
        Harness.Stand d = f.dummy(null, 16);
        f.cast(0);
        f.h.battle.minionHit(f.minion().id, d.id);
        assertTrue(f.broken(d));
        assertEquals(1, f.effects());
        f = new F(staff(1, null, null, "n1", faces("s4")));
        d = f.dummy(null, 12);
        f.cast(0);
        f.h.run(20);
        assertTrue(f.broken(d));
        assertEquals(1, f.effects());
        f.h.run(200);
        f.h.loadout(f.caster, staff(2, null, null, "n1", faces("s1")));
        final long before = f.effects();
        f.h.battle.breaks().forget(d.id);
        f = new F(staff(1, null, null, "n1", faces("s4")));
        d = f.dummy(null, 12);
        f.cast(0);
        f.h.loadout(f.caster, staff(2, null, null, "n1", faces("s1")));
        f.h.run(20);
        assertTrue(f.broken(d));
        assertEquals(0, f.effects(), "the zone's gem is off the staff");
        assertEquals(1, before);
        f = new F(staff(1, null, null, null, faces("p10")));
        d = f.dummy(null, 40);
        f.cast(0);
        assertTrue(f.broken(d), "with no enchantment a break is still a break");
        assertEquals(0, f.effects());
        // R1's 3 Lightning breaks the second creature O1's chain reaches; its effect waits for the staff's own hit.
        f = new F(staff(1, null, null, "n1", faces("p10", "s3"), "o2", "r1"));
        f.dummy(null, 40);
        final Harness.Stand second = f.h.enemy("second", 12, 0, null, new Vec3(8, 0, 0));
        second.undying = true;
        f.cast(0);
        f.h.run(3);
        assertTrue(f.broken(second));
        assertEquals(1, f.effects());
    }

    @Test
    void nothingAnEffectCausesFiresAnEffect() {
        // N3 bursts for 6 Arcane: the paid hit breaks one of the swarm, its effect breaks the others, and theirs wait.
        F f = new F(staff(1, null, null, "n3", faces("s1")));
        final List<Harness.Stand> swarm = f.h.pen("E3");
        swarm.forEach(s -> s.undying = true);
        f.cast(0);
        f.h.run(10);
        assertTrue(swarm.stream().filter(f::broken).count() > 1);
        assertEquals(1, f.effects());
        // Nor a free cast an effect makes, though the spell sits on the staff.
        f = new F(staff(1, null, null, "n_summons", faces("wide")));
        f.dummy(null, 40);
        final Harness.Stand far = f.h.enemy("far", 40, 0, null, new Vec3(14, 0, 0));
        far.undying = true;
        f.cast(0);
        f.h.run(10);
        assertTrue(f.broken(far), "the free cast reached it and broke it");
        assertEquals(1, f.effects());
    }

    @Test
    void anEffectRunsWhereTheBrokenCreatureStandsNotAtTheAreasCentre() {
        // The wide burst reaches 6 from the first; N3's own 2 blocks are measured from the one it broke, at the burst's edge.
        final F f = new F(staff(1, null, null, "n3", faces("wide")));
        f.dummy(null, 1000);
        final Harness.Stand edge = f.h.enemy("edge", 20, 0, null, new Vec3(10.5, 0, 0));
        final Harness.Stand beyond = f.h.enemy("beyond", 1000, 0, null, new Vec3(12, 0, 0));
        edge.undying = true;
        f.cast(0);
        assertTrue(f.hits.stream().noneMatch(r -> r.target().equals(beyond.id)));
        f.h.run(2);
        assertEquals(List.of(6), f.hits.stream().filter(r -> r.target().equals(beyond.id)).map(Battle.HitReport::landed).toList());
    }

    @Test
    void aRefusedEffectLeavesThePlayerOutOfTheBreaksSet() {
        F f = new F(staff(1, null, null, "n2", faces("p10")));
        final Harness.Stand a = f.dummy(null, 40);
        f.cast(0);
        f.h.run(50);
        a.health = 0;
        final Harness.Stand b = f.h.enemy("b", 40, 0, null, new Vec3(5, 0, 0));
        b.undying = true;
        f.cast(0);
        assertTrue(f.broken(b));
        assertEquals(1, f.effects(), "N2's 100 ticks are not over");
        f.h.run(50);
        f.cast(0);
        assertEquals(2, f.effects(), "over, and b still broken: it fires now");
        f = new F(staff(1, null, null, "n1", faces("p10")));
        f.dummy(null, 40);
        f.h.settings = new Settings(4, 48, 0, 8, 64, 600, 100, 60, 20, Settings.NO_FLOOR, 8, true);
        f.cast(0);
        assertEquals(0, f.effects());
        assertEquals(1, f.h.battle.instruments().drops(Instruments.Drop.TICK_BUDGET));
        f.h.settings = Settings.DEFAULTS;
        f.cast(0);
        assertEquals(1, f.effects(), "a budget's refusal costs nothing either");
    }

    // ---- E6: weapon hits -----------------------------------------------------------------------------------------------------

    @Test
    void aWeaponHitMeetsPhysicalFillsAndBreaksAndFiresNoEffect() {
        final F f = new F(staff(1, null, null, "n1", faces("p10")));
        final Harness.Stand ghost = f.dummy("phantom", 20);
        for (int i = 0; i < 4; i++) assertEquals(1, f.sword(ghost, 6), 1e-9, "6 at 99");
        assertFalse(f.broken(ghost));
        assertEquals(1, f.sword(ghost, 6), 1e-9, "the fifth breaks it, and lands at 99 all the same");
        assertTrue(f.broken(ghost));
        assertEquals(4, f.sword(ghost, 6), 1e-9, "at 49: 3.06, up to 4");
        final Event broke = f.events.stream().filter(e -> e.kind() == Model.EventKind.BREAK).findFirst().orElseThrow();
        assertEquals(true, broke.fields().extra().get("weapon"));
        assertTrue(broke.record().reactive());
        assertEquals(Optional.of(f.caster.id), broke.caster());
        assertEquals(0, f.effects());
        assertTrue(f.kinds(Model.EventKind.HIT, Model.EventKind.HIT_PRE).isEmpty(), "it is no Cantrip hit");
        f.cast(0);
        assertEquals(1, f.effects(), "the effect comes with the player's first spell on it");
    }

    @Test
    void aWeaponHitKeepsItsFractionAtNoResistanceAndFillsItRoundedUp() {
        final F f = new F("p10");
        final Harness.Stand d = f.dummy(null, 40);
        assertEquals(3.33, f.sword(d, 3.33), 1e-9);
        assertEquals(4, f.fill(d));
        assertEquals(5.0000002, f.sword(d, 5.0000002), 1e-9);
        assertEquals(9, f.fill(d), "a float's hair over 5 fills 5");
        f.h.battle.statuses().addWards(d.id, 1, java.util.OptionalInt.empty());
        f.sword(d, 1);
        assertEquals(1, f.wards(d), "a ward stops spells, never a sword");
        assertEquals(10, f.sword(f.h.player("rival", false, new Vec3(2, 0, 0)), 10), 1e-9);
    }

    @Test
    void sparedIsFromSpellsNotFromWeapons() {
        final F f = new F("p10");
        final Harness.Stand ghost = f.dummy("phantom", 100);
        ghost.spared = true;
        f.cast(0);
        assertTrue(f.hits.isEmpty());
        assertEquals(1, f.sword(ghost, 6), 1e-9, "whether a sword may hurt it is the game's to say; if it does, at 99");
        assertEquals(1, f.fill(ghost));
    }

    @Test
    void aSwordOnTheTickAWindowEndsMeetsNoBreak() {
        final F f = new F("p10");
        final Harness.Stand ghost = f.dummy("phantom", 4);
        f.sword(ghost, 6);
        assertTrue(f.broken(ghost));
        f.h.tick = 100;
        assertEquals(1, f.sword(ghost, 6), 1e-9);
        assertEquals(List.of("BREAK_ENDED window"), f.kinds(Model.EventKind.BREAK_ENDED));
    }

    @Test
    void aWeaponMayCarryElementsAndAnEffectOfItsOwn() {
        final F f = new F("p10");
        final Harness.Stand d = f.dummy("silverfish", 40);
        final double out = f.h.battle.weaponHit(f.caster, d, List.of(new Battle.WeaponPart(c("physical"), 4), new Battle.WeaponPart(c("fire"), 4)), Optional.of(rl("n1")));
        assertEquals(4 + 5, out, 1e-9, "4 Fire at -25 is 5");
        assertTrue(f.broken(d), "4 and twice 5 of 10");
        assertEquals(1, f.effects());
        final F g = new F("p10");
        final Harness.Stand healer = g.dummy("stray", 100);
        healer.health = 50;
        assertEquals(0, g.h.battle.weaponHit(g.caster, healer, List.of(new Battle.WeaponPart(c("ice"), 10)), Optional.empty()), 1e-9);
        assertEquals(55, healer.health, 1e-6, "an element past 100 heals, as a spell's would");
    }

    @Test
    void towardZeroASwordNeverBreaksAGhostUnlessTheCeilingIsLowered() {
        final F f = new F("p10");
        final Harness.Stand ghost = f.dummy("phantom", 20);
        f.h.settings = Settings.DEFAULTS.withRounding(Rounding.TOWARD_ZERO);
        assertEquals(0, f.sword(ghost, 6), 1e-9);
        assertEquals(0, f.fill(ghost));
        f.h.settings = f.h.settings.withPhysical(83, Settings.PHYSICAL);
        assertEquals(1, f.sword(ghost, 6), 1e-9, "100 - 100/6");
        assertEquals(1, f.fill(ghost));
    }

    @Test
    void aSwordsStrikeEndsAnAnimalsPeaceForThreeSeconds() {
        final F f = new F(staff(1, null, null, null, faces("s3", "p10"), "o2", "r1"));
        f.dummy(null, 40);
        final Harness.Stand sheep = f.h.enemy("sheep", 100, 0, null, new Vec3(8, 0, 0));
        sheep.hunts = Optional.empty();
        f.cast(1);
        f.h.run(3);
        assertTrue(f.hits.stream().noneMatch(r -> r.target().equals(sheep.id)), "O2's chain passes over it");
        f.h.run(250);
        f.sword(sheep, 1);
        f.cast(1);
        f.h.run(3);
        assertTrue(f.hits.stream().anyMatch(r -> r.target().equals(sheep.id)));
    }

    // ---- E7: events, relation, broken ------------------------------------------------------------------------------------------

    @Test
    void aDeathByAnythingFiresDiedAndOnlyACantripHitsFiresKill() {
        final F f = new F("p10");
        Harness.Stand d = f.mortal(null, 5);
        f.cast(0);
        assertEquals(List.of("KILL", "DIED"), f.kinds(Model.EventKind.KILL, Model.EventKind.DIED));
        f.events.clear();
        d = f.h.enemy("falls", 5, 0, null, new Vec3(5, 0, 0));
        d.health = 0;
        f.h.battle.died(d, Optional.empty());
        assertEquals(List.of("DIED"), f.kinds(Model.EventKind.KILL, Model.EventKind.DIED));
        assertTrue(f.events.get(0).record().reactive() && f.events.get(0).caster().isEmpty());
    }

    /** What a trigger on the caster answers to: an enemy killed, then a minion of their own. */
    private static List<Integer> kills(final String status) {
        final List<Integer> out = new ArrayList<>();
        for (final boolean own : new boolean[] {false, true}) {
            final F f = new F(staff(1, faces("p10", "s5")), status);
            if (own) {
                f.cast(1);
                final Harness.Stand m = f.minion();
                m.pos = new Vec3(5, 0, 0);
                m.health = 5;
                f.dummy(null, 1000);
            } else {
                f.mortal(null, 5);
            }
            f.h.run(10);
            f.cast(0);
            f.h.run(3);
            out.add(f.wards(f.caster));
        }
        return out;
    }

    @Test
    void aKillIsAKillAnEnemyKillAnEnemyKillAndAnAllyKillAnAllyKill() {
        // The author, 154 A, word for word; for a player's triggers on a kill and on a death.
        assertEquals(List.of(1, 1), kills("t_kill"));
        assertEquals(List.of(1, 0), kills("t_kill_enemy"));
        assertEquals(List.of(0, 1), kills("t_kill_ally"));
        assertEquals(List.of(1, 1), kills("t_died"));
        assertEquals(List.of(1, 0), kills("t_died_enemy"));
        assertEquals(List.of(0, 1), kills("t_died_ally"));
    }

    @Test
    void aSummonsLossSaysWhoKilledItToItsOwnerAndWhoseItWasToOneNear() {
        // Who kills the minion: an enemy's bite, a friend's spell, the owner's own, nobody.
        final String[] killers = {"enemy", "friend", "own", "nobody"};
        final String[][] rows = {{"t_lost", "1111"}, {"t_lost_enemy", "1000"}, {"t_lost_ally", "0100"}, {"t_lost_self", "0010"}, {"t_near_lost_ally", "1111"}, {"t_near_lost_enemy", "0000"}};
        for (final String[] row : rows) {
            final StringBuilder got = new StringBuilder();
            for (final String by : killers) {
                final F f = new F(staff(1, faces("p10", "s5")), row[0]);
                final Harness.Stand friend = f.h.player("friend", true, new Vec3(0, 0, 3));
                f.h.loadout(friend, staff(1, faces("p10")));
                final Harness.Stand d = f.dummy(null, 1000);
                f.cast(1);
                f.h.run(10);
                final Harness.Stand m = f.minion();
                m.pos = d.pos;
                m.health = 5;
                switch (by) {
                    case "enemy" -> f.h.bitten(m, d);
                    case "friend" -> f.h.battle.cast(friend, 0);
                    case "own" -> f.cast(0);
                    default -> {
                        m.health = 0;
                        f.h.battle.died(m, Optional.empty());
                    }
                }
                assertFalse(m.alive());
                f.h.run(3);
                got.append(f.wards(f.caster));
            }
            assertEquals(row[1], got.toString(), row[0] + " for a minion killed by " + String.join(", ", killers));
        }
        // An enemy summoner's loss, to a player near: the summon was an enemy's.
        for (final String[] row : new String[][] {{"t_near_lost_enemy", "1"}, {"t_near_lost_ally", "0"}}) {
            final F f = new F(staff(1, faces("p10")), row[0]);
            final Harness.Stand d = f.dummy(null, 1000);
            f.h.loadout(d, staff(1, faces("s5")));
            f.h.battle.cast(d, 0);
            final Harness.Stand add = f.minion();
            f.h.battle.summonLost(add.id, Battle.SummonLoss.KILLED, Optional.empty());
            f.h.run(3);
            assertEquals(Integer.parseInt(row[1]), f.wards(f.caster), row[0]);
        }
    }

    @Test
    void aMatchMayAskWhetherTheTargetIsBroken() {
        for (final String[] row : new String[][] {{"t_hit_broken", "2"}, {"t_hit_whole", "1"}}) {
            final F f = new F(staff(1, faces("p10")), row[0]);
            f.dummy(null, 80);
            for (int i = 0; i < 3; i++) f.cast(0);
            assertEquals(Integer.parseInt(row[1]), f.actions.size(), row[0] + ": the second hit breaks it, and is seen on a broken creature");
        }
    }

    @Test
    void aHealOfNothingFiresNothingAndEachSourceIsNamed() {
        final F f = new F(staff(1, faces("mend", "i10")), "t_healed");
        final Harness.Stand d = f.dummy("stray", 100);
        f.cast(0);
        f.cast(1);
        f.h.battle.healed(d, 0, Optional.empty());
        assertTrue(f.kinds(Model.EventKind.HEALED).isEmpty(), "at full health neither the piece nor the resistance healed anything");
        d.health = 97;
        f.cast(0);
        final Event piece = f.events.stream().filter(e -> e.kind() == Model.EventKind.HEALED).findFirst().orElseThrow();
        assertEquals(3, piece.fields().dealt(), 1e-6, "what was restored, not what was offered");
        d.health = 50;
        f.cast(1);
        f.h.battle.healed(d, 2, Optional.empty());
        assertEquals(List.of("HEALED piece", "HEALED resistance", "HEALED game"), f.kinds(Model.EventKind.HEALED));
        f.h.step();
        assertEquals(1, f.wards(f.caster), "the match's reason picks one");
    }

    @Test
    void wardsGivenFireWardedWithTheirNumber() {
        final F f = new F("ward_it");
        f.dummy(null, 100);
        f.cast(0);
        final Event e = f.events.stream().filter(x -> x.kind() == Model.EventKind.WARDED).findFirst().orElseThrow();
        assertEquals(2, e.fields().stacks());
        final F g = new F(staff(1, null, null, "n2", faces("p10")));
        g.h.battle.statuses().addWards(g.caster.id, 2, java.util.OptionalInt.empty());
        g.dummy(null, 40);
        g.cast(0);
        g.h.run(2);
        assertEquals(1, g.effects());
        assertTrue(g.kinds(Model.EventKind.WARDED).isEmpty(), "up_to 2 left nothing to give");
    }

    // ---- E8: creatures as bearers --------------------------------------------------------------------------------------------

    @Test
    void aKindMayChangeAHitBeforeItLands() {
        final F f = new F("d10");
        f.dummy("phantom", 1000);
        f.cast(0);
        assertEquals(List.of(15), f.landed());
    }

    @Test
    void aReactionHasARootOfItsOwnCarriesTheDepthAndSpendsNothingOfThePlayers() {
        final F f = new F("i10");
        final Harness.Stand d = f.dummy("witch", 1000);
        f.h.battle.joined(d);
        f.cast(0);
        final Battle.Admitted a = f.actions.get(0);
        assertEquals(d.id, a.action().caster());
        assertEquals(1, a.action().depth());
        assertTrue(a.action().rootId() != a.event().rootId());
        assertEquals(0, f.h.battle.rootCount(a.event().rootId()), "the paid cast's budget is untouched");
        assertEquals(1, f.h.battle.rootCount(a.action().rootId()));
        f.h.settings = new Settings(4, 0, 0, 8, 0, 600, 100, 60, 20, Settings.NO_FLOOR, 8, true);
        f.h.run(300);
        f.cast(0);
        assertEquals(3, f.actions.size(), "with every budget of a player's at 0 a creature still reacts (the coat put back, and turned again)");
        assertEquals(0, f.h.battle.instruments().budgetDrops());
    }

    @Test
    void aStatusAPlayerLaysOnACreatureIsStillThatPlayersToPayFor() {
        final F f = new F("p10");
        final Harness.Stand d = f.dummy(null, 1000);
        f.h.battle.statuses().apply(d.id, DEFS.statuses().get(rl("t_curse")), CastRecord.reactive(0, f.caster.id), 0, java.util.OptionalInt.empty());
        f.cast(0);
        assertEquals(f.actions.get(0).event().rootId(), f.actions.get(0).action().rootId());
        final F g = new F("p10");
        final Harness.Stand own = g.dummy(null, 1000);
        g.h.give(own, "t_curse");
        g.cast(0);
        assertTrue(g.actions.get(0).event().rootId() != g.actions.get(0).action().rootId(), "one the creature gave itself is its own");
    }

    @Test
    void aCreaturesBlessingIsNeverAPlayersToPayForThoughItsGiverIsGone() {
        for (final boolean gone : new boolean[] {false, true}) {
            final F f = new F("p10");
            final Harness.Stand d = f.dummy(null, 1000);
            final Harness.Stand shaman = f.h.enemy("shaman", 10, 0, null, new Vec3(30, 0, 0));
            f.h.battle.statuses().apply(d.id, DEFS.statuses().get(rl("t_curse")), CastRecord.reactive(0, shaman.id), 0, java.util.OptionalInt.empty());
            if (gone) f.h.pens.stands.remove(shaman.id);
            f.cast(0);
            assertEquals(1, f.actions.size());
            assertEquals(0, f.h.battle.rootCount(f.actions.get(0).event().rootId()), gone ? "its giver gone" : "its giver there");
        }
    }

    @Test
    void aTamedAnimalsStartingStatusIsItsOwn() {
        final F f = new F("i10");
        final Harness.Stand pet = f.dummy("llama", 1000);
        pet.tamedBy = Optional.of(f.h.player("friend", true, new Vec3(0, 0, 9)).id);
        f.h.battle.joined(pet);
        assertTrue(f.has(pet, "t_curse"));
        f.cast(0);
        assertEquals(1, f.actions.size());
        assertEquals(0, f.h.battle.rootCount(f.actions.get(0).event().rootId()));
    }

    @Test
    void aReactionAndABlowCarryWhatTheirChainDoes() {
        final CastRecord r = CastRecord.paid(1, new UUID(0, 1), CastRecord.About.NOTHING, 0).breakEffect(2, new UUID(0, 1)).asPeriodic().asMinion()
                .triggered(3, new UUID(0, 1), CastRecord.About.NOTHING, Optional.of("worn"));
        final CastRecord reaction = r.reaction(4, new UUID(0, 2));
        assertEquals(r.marks(), reaction.marks(), "every mark, and the sources in the chain");
        assertEquals(4, reaction.rootId());
        assertEquals(3, reaction.depth());
        assertEquals(new CastRecord.Marks(false, false, false, true, Set.of("worn")), r.answered(5).marks(), "a blow is no pulse and no minion's, but the break effect and the sources stay");
    }

    @Test
    void aPlayersSummonAnswersNothingAsItsSpecies() {
        final Harness h = new Harness(DEFS);
        final Harness.Stand caster = h.caster();
        final Harness.Stand goat = h.enemy("goat", 20, 0, "goat", new Vec3(5, 0, 0));
        final Harness.Stand pig = h.enemy("pig", 20, 0, "pig", new Vec3(9, 0, 0));
        assertEquals(2, h.battle.behaviours(goat).size());
        assertEquals(List.of(), h.battle.behaviours(pig), "no Species");
        assertEquals(List.of(), h.battle.behaviours(caster));
        goat.summon = Optional.of(new Combatant.SummonRecord(pig.id, CastRecord.paid(99, pig.id, CastRecord.About.NOTHING, 0), c("physical"), 1, 10_000));
        assertEquals(2, h.battle.behaviours(goat).size(), "an enemy's summon is a creature like any");
        goat.summon = Optional.of(new Combatant.SummonRecord(caster.id, CastRecord.paid(99, caster.id, CastRecord.About.NOTHING, 0), c("physical"), 1, 10_000));
        assertEquals(List.of(), h.battle.behaviours(goat));
    }

    @Test
    void aPlayersSummonHasNoCoatAndNoReactions() {
        final F f = new F("d10");
        final Harness.Stand ghost = f.dummy("phantom", 1000);
        final Harness.Stand witch = f.h.enemy("witch", 1000, 0, "witch", new Vec3(9, 0, 0));
        for (final Harness.Stand s : List.of(ghost, witch)) {
            s.summon = Optional.of(new Combatant.SummonRecord(f.caster.id, CastRecord.paid(99, f.caster.id, CastRecord.About.NOTHING, 0), c("physical"), 1, 10_000));
            f.h.battle.joined(s);
        }
        assertFalse(f.has(witch, "coat"));
        f.cast(0);
        assertEquals(List.of(10), f.landed(), "a phantom's Kind adds half to a Dark hit; a player's summon has no Kind");
    }

    @Test
    void aCreatureThatCastsChangesItsOwnHits() {
        final F f = new F("p10");
        final Harness.Stand victim = f.h.enemy("victim", 1000, 0, null, new Vec3(2, 0, 0));
        victim.undying = true;
        final Harness.Stand fierce = f.h.enemy("fierce", 100, 0, "pillager", new Vec3(9, 0, 0));
        f.h.loadout(fierce, staff(1, faces("p10")));
        f.h.battle.cast(fierce, 0);
        assertEquals(List.of(15), f.landed());
    }

    @Test
    void aCastHeardNearIsTheCastersWhoeverItWasAimedAt() {
        final F f = new F(staff(1, faces("s2+l3")), "t_enemy_casts");
        f.mortal(null, 5);
        f.h.enemy("next", 1000, 0, null, new Vec3(8, 0, 0));
        f.cast(0);
        f.h.run(5);
        assertEquals(2, f.kinds(Model.EventKind.CAST).size(), "L3's free line, aimed at an enemy");
        assertEquals(0, f.wards(f.caster), "is the player's own cast, not an enemy's");
    }

    @Test
    void aDeathInsideAHitsOwnHurtIsToldOnce() {
        final F f = new F("p10");
        f.h.pens.add(new Harness.Stand("told", false, false, Nature.NONE, 5, 0, new Vec3(5, 0, 0)) {
            @Override
            public Taken receive(final ResourceLocation element, final int amount, final CastRecord record, final Vec3 impact) {
                final Taken t = super.receive(element, amount, record, impact);
                f.h.battle.died(this, Optional.empty());                                  // the game's death event comes while the hurt runs
                return t;
            }
        });
        f.cast(0);
        assertEquals(List.of("KILL", "DIED"), f.kinds(Model.EventKind.KILL, Model.EventKind.DIED));
    }

    @Test
    void aCrowdAnsweringItsOwnDeathsDropsNothingOfThePlayers() {
        // Thirty that each burst on another's death, six rows of five, while the player's L3 chain runs through them.
        final F f = new F(staff(1, null, null, null, faces("s2+l3")));
        final List<Harness.Stand> crowd = new ArrayList<>();
        for (int i = 0; i < 30; i++) crowd.add(f.h.enemy("m" + i, 10, 0, "vex", new Vec3(2 + i % 5, 0, i / 5)));
        f.cast(0);
        f.h.run(20);
        assertTrue(crowd.stream().filter(s -> !s.alive()).count() > 12);
        final Set<UUID> creatures = new java.util.HashSet<>(crowd.stream().map(s -> s.id).toList());
        assertTrue(f.actions.stream().filter(a -> creatures.contains(a.action().caster())).count() > 20, "the crowd did answer");
        assertEquals(5, f.actions.stream().filter(a -> a.action().caster().equals(f.caster.id)).count(), "a free line for each of the five the paid one killed");
        assertTrue(f.h.battle.instruments().drops(Instruments.Drop.CREATURE) > 0, "theirs meet their own budget or the depth");
        assertEquals(0, f.h.battle.instruments().budgetDrops(), "the player's lost nothing");
        assertTrue(f.actions.stream().allMatch(a -> a.action().depth() <= 4));
    }

    @Test
    void aCreaturesOwnBudgetIsEightATick() {
        for (final int budget : new int[] {8, 2}) {
            final F f = new F("p10");
            f.h.settings = Settings.DEFAULTS.withCreatureTickBudget(budget);
            f.h.enemy("mourner", 1000, 0, "vex", new Vec3(5, 0, 0));
            for (int i = 0; i < 12; i++) f.h.battle.died(f.h.enemy("x" + i, 1, 0, null, new Vec3(9, 0, 0)), Optional.empty());
            assertEquals(budget, f.actions.size());
            assertEquals(12 - budget, f.h.battle.instruments().drops(Instruments.Drop.CREATURE));
        }
        assertEquals(8, Settings.DEFAULTS.creatureTickBudget());
    }

    @Test
    void aNearTriggerLooksForBearersOnlyAtItsOwnEvent() {
        assertEquals(40, Battle.nearRange(DEFS).get(Model.EventKind.DIED), 1e-9);
        assertEquals(17, Battle.nearRange(DEFS).get(Model.EventKind.MOVED), 1e-9, "a Kind's");
        assertEquals(18, Battle.nearRange(DEFS).get(Model.EventKind.RESISTED), 1e-9, "a Type's");
        assertFalse(Battle.nearRange(DEFS).containsKey(Model.EventKind.HIT));
    }

    @Test
    void sameSpeciesNarrowsAnAlly() {
        final F f = new F("ward_it");
        final Harness.Stand a = f.dummy("cave_spider", 100);
        final Harness.Stand b = f.h.enemy("b", 100, 0, "cave_spider", new Vec3(9, 0, 0));
        final Harness.Stand other = f.h.enemy("other", 100, 0, "zombie", new Vec3(12, 0, 0));
        f.cast(0);
        f.h.step();
        assertEquals(1, f.wards(b), "its twin was warded");
        assertEquals(2, f.wards(a), "not its own ward: an ally is never the bearer");
        f.h.run(10);
        assertEquals(0, f.wards(other));
        assertTrue(f.wards(a) <= 4 && f.wards(b) <= 3, "they answer each other until the depth cap: " + f.wards(a) + ", " + f.wards(b));
        a.health = 0;
        b.health = 0;
        final int was = f.actions.size();
        f.cast(0);
        f.h.step();
        assertEquals(was, f.actions.size(), "a zombie warded is nobody's twin");
    }

    @Test
    void whatACreatureDoesAtItsOwnDeathStillRuns() {
        final F f = new F("p10");
        f.caster.pos = new Vec3(3, 0, 0);
        f.mortal("creeper", 5);
        f.cast(0);
        f.h.run(3);
        assertEquals(16, f.caster.health, 1e-6, "4 Fire on the player beside it, and on no creature");
    }

    // ---- E9: statuses on joining, remove_status, State Alchemy; a Species' clarity ---------------------------------------------

    @Test
    void aCoatIsGivenOnJoiningTurnedByItsElementAndPutsItselfBack() {
        final F f = new F("i10", "f10", "p10");
        final Harness.Stand d = f.dummy("witch", 10_000);
        assertFalse(f.has(d, "coat"));
        f.h.battle.joined(d);
        assertTrue(f.has(d, "coat"), "the engine gives what its Type starts with");
        f.cast(1);
        assertTrue(f.hits.isEmpty(), "Fire 100");
        f.cast(0);
        f.h.step();
        assertFalse(f.has(d, "coat"));
        assertTrue(f.has(d, "opening"));
        f.hits.clear();
        f.cast(2);
        assertEquals(List.of(15), f.landed(), "Physical -50 while it is open");
        f.h.run(161);
        assertTrue(f.has(d, "coat"), "the tick after the opening ends");
        assertFalse(f.has(d, "opening"));
    }

    @Test
    void aCoatTurnedByAZonesPulseOrAMinionStillComesBack() {
        final Definitions defs = EngineRulesTest.with(
                "tag", "cantrip_test:coated", tag("creature_type"), "type", "cantrip_test:coated", DEFS_COATED, "status", "cantrip_test:coat", COAT, "status", "cantrip_test:opening", OPENING,
                "spell", "cantrip_test:cold_ground", q("{'format':1,'tags':[],'stats':{'max_charges':9},'recharge':'cantrip_test:heavy','cast':{'piece':'zone','range':20,'radius':2,'duration':20,'pulse':20,"
                        + "'each_pulse':[{'piece':'damage','element':'cantrip:ice','amount':1}]}}"));
        final Harness h = new Harness(defs);
        h.loadout(h.caster(), staff(1, faces("cold_ground")));
        final Harness.Stand d = h.enemy("witch", 1000, 0, "witch", new Vec3(5, 0, 0));
        h.battle.joined(d);
        h.battle.cast(h.caster(), 0);
        h.run(22);
        assertTrue(h.battle.statuses().get(d.id, rl("opening")).isPresent());
        h.run(165);
        assertTrue(h.battle.statuses().get(d.id, rl("coat")).isPresent(), "its end carries the pulse's mark, which the second trigger lets in");
    }

    private static final String COAT = q("{'format':1,'duration':'permanent','boon':{'resistances':{'cantrip:fire':100,'cantrip:physical':75}}}");
    private static final String OPENING = q("{'format':1,'duration':160,'boon':{'resistances':{'cantrip:physical':-50}}}");
    private static final String DEFS_COATED = q("{'format':1,'entities':['minecraft:witch'],'statuses':['cantrip_test:coat'],'triggers':["
            + "{'on':'hit','as':'target','match':{'element':'cantrip:ice','target_status':'cantrip_test:coat'},'include_periodic':true,'include_minions':true,'cooldown':80,"
            + "'do':[{'piece':'remove_status','status':'cantrip_test:coat'},{'piece':'status','status':'cantrip_test:opening'}]},"
            + "{'on':'status_ended','as':'target','match':{'status':'cantrip_test:opening'},'include_free':true,'include_periodic':true,'include_minions':true,"
            + "'do':[{'piece':'status','status':'cantrip_test:coat'}]}]}");

    @Test
    void removeStatusEndsAStatusButNeverAClarity() {
        final F f = new F("strip", "root_it");
        final Harness.Stand d = f.dummy("witch", 1000);
        f.h.battle.joined(d);
        f.cast(1);
        f.h.run(45);
        assertTrue(f.h.battle.statuses().get(d.id, c("clear_of_holds")).isPresent(), "a control: the root left its clarity");
        f.events.clear();
        f.cast(0);
        assertFalse(f.has(d, "coat"));
        assertEquals(List.of("STATUS_ENDED removed"), f.kinds(Model.EventKind.STATUS_ENDED));
        assertTrue(f.h.battle.statuses().get(d.id, c("clear_of_holds")).isPresent());
    }

    @Test
    void aSpeciesMayStayClearOfAHoldForItsOwnTime() {
        for (final String[] row : new String[][] {{"zombie", "100"}, {"warden", "200"}}) {
            final F f = new F("root_it");
            final Harness.Stand d = f.dummy(row[0], 1000);
            f.cast(0);
            f.h.run(40);
            assertFalse(f.has(d, "rooted"));
            int clear = 0;
            while (f.h.battle.statuses().get(d.id, c("clear_of_holds")).isPresent()) {
                f.h.step();
                clear++;
            }
            assertEquals(Integer.parseInt(row[1]), clear, row[0]);
        }
    }

    // ---- E12: the break display ----------------------------------------------------------------------------------------------

    @Test
    void theDisplayIsWrittenWhenAStepIsCrossedAtTheBreakAndAtItsEnd() {
        final Definitions defs = EngineRulesTest.with("spell", "cantrip_test:p10", hit("physical", 10),
                "break_display", "cantrip_test:bd", q("{'format':1,'on_fill':[],'on_break':[],'on_end':[]}"));
        final Harness h = new Harness(defs);
        h.loadout(h.caster(), staff(1, faces("p10")));
        final Harness.Stand d = h.enemy("big", 320, 0, null, new Vec3(5, 0, 0));
        d.undying = true;
        for (int i = 0; i < 8; i++) h.battle.cast(h.caster(), 0);
        assertEquals(List.of("break_step 1", "break_step 2", "break_step 3", "break_step 4"), h.host.numbers, "a meter of 80 in quarters, not at each hit of 10");
        assertEquals(5, h.host.outcomes.size(), "and the break");
        h.battle.cast(h.caster(), 0);
        h.run(100);
        assertEquals(6, h.host.outcomes.size(), "and its end: six writes for the whole round");
        // A creature whose maximum health changes while it is broken: nothing is written, and never a step past the last.
        final Harness g = new Harness(defs);
        g.loadout(g.caster(), staff(1, faces("p10")));
        final float[] most = {160};
        final Harness.Stand shrinks = g.pens.add(new Harness.Stand("shrinks", false, false, Nature.NONE, 160, 0, new Vec3(5, 0, 0)) {
            @Override public double maxHealth() {
                return most[0];
            }
        });
        shrinks.undying = true;
        for (int i = 0; i < 4; i++) g.battle.cast(g.caster(), 0);
        assertEquals(List.of("break_step 1", "break_step 2", "break_step 3", "break_step 4"), g.host.numbers);
        for (final float now : new float[] {40, 320}) {
            most[0] = now;
            g.battle.cast(g.caster(), 0);
            assertEquals(4, g.host.numbers.size(), "its maximum health now " + now);
        }
    }
}
