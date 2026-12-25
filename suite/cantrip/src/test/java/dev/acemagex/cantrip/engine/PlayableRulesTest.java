package dev.acemagex.cantrip.engine;

import static dev.acemagex.cantrip.engine.Harness.c;
import static dev.acemagex.cantrip.engine.Harness.faces;
import static dev.acemagex.cantrip.engine.Harness.rl;
import static dev.acemagex.cantrip.engine.Harness.staff;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.Defs;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What the engine gained for the first playable staff (B-212; the sketch of 0.4.0, section 2: N2 to N11): one test for each,
 *  on the slice and a few fixture files. */
class PlayableRulesTest {
    private static final Optional<UUID> NOBODY = Optional.empty();


    private static String q(final String json) {
        return json.replace('\'', '"');
    }

    private static String spell(final String damageTypes, final String stats, final String onHit) {
        return q("{'format':1,'tags':[" + damageTypes + "],'damage_types':[" + damageTypes + "],'stats':{'range':30,'max_charges':9,'recovery':0" + stats + "},"
                + "'recharge':'cantrip_test:workhorse','cast':{'piece':'burst','radius':0.5,'on_hit':[" + onHit + "]}}");
    }

    private static String lies(final String piece) {
        return "{'piece':'" + piece + "','radius':1,'duration':40,'pulse':20,'each_pulse':[{'piece':'damage','element':'cantrip:fire','amount':1}],"
                + "'on_end':[{'piece':'burst','radius':1,'on_hit':[{'piece':'damage','element':'cantrip:fire','amount':7}]}]}";
    }

    private static String aimed(final String piece) {
        return q("{'format':1,'tags':[],'stats':{'range':30,'max_charges':9,'recovery':0},'recharge':'cantrip_test:heavy','cast':" + lies(piece) + "}");
    }

    private static final Definitions DEFS = EngineRulesTest.with(
            "spell", "cantrip_test:f10", spell("", "", "{'piece':'damage','element':'cantrip:fire','amount':10}"),
            "spell", "cantrip_test:shove", spell("'cantrip:fire','cantrip:ice'", ",'damage':2,'knockback':1.5", "{'piece':'damage','from':'caster'}"),
            "spell", "cantrip_test:pull", spell("", "", "{'piece':'damage','element':'cantrip:fire','amount':1,'knockback':-0.5}"),
            "spell", "cantrip_test:windy", q("{'format':1,'tags':['cantrip:fire'],'damage_types':['cantrip:fire'],'stats':{'damage':1,'range':30,'radius':9,'duration':20,'pulse':20,"
                    + "'max_charges':9,'recovery':0,'knockback':2},'recharge':'cantrip_test:heavy','cast':{'piece':'zone','each_pulse':[{'piece':'damage'}]}}"),
            "spell", "cantrip_test:both", spell("", "", lies("zone") + "," + lies("pool")),
            "spell", "cantrip_test:aimed_zone", aimed("zone"),
            "spell", "cantrip_test:aimed_pool", aimed("pool"),
            "spell", "cantrip_test:high_zone", aimed("zone").replace("\"radius\":1,\"duration\"", "\"radius\":2,\"duration\""),
            "spell", "cantrip_test:high_pool", aimed("pool").replace("\"radius\":1,\"duration\"", "\"radius\":2,\"duration\""),
            "spell", "cantrip_test:through", q("{'format':1,'tags':[],'stats':{'range':30,'max_charges':9,'recovery':0},'recharge':'cantrip_test:heavy','cast':{'piece':'line','on_hit':["
                    + "{'piece':'damage','element':'cantrip:fire','amount':1,'knockback':1}," + lies("zone") + "," + lies("pool") + "]}}"),
            "spell", "cantrip_test:calls", spell("", "", "{'piece':'cast','spell':'cantrip_test:aimed_zone','aim':'nearest_enemy'},{'piece':'cast','spell':'cantrip_test:aimed_pool','aim':'nearest_enemy'}"),
            "spell", "cantrip_test:slow", spell("", ",'cooldown':30", "{'piece':'damage','element':'cantrip:fire','amount':1}"),
            "spell", "cantrip_test:ache", spell("", "", "{'piece':'status','status':'cantrip_test:aching'}"),
            "spell", "cantrip_test:ache_twice", spell("", "", "{'piece':'status','status':'cantrip_test:aching'},{'piece':'status','status':'cantrip_test:aching'}"),
            "spell", "cantrip_test:brisk", spell("", "", "{'piece':'damage','element':'cantrip:fire','amount':1}").replace("\"recovery\":0", "\"recovery\":10"),
            "status", "cantrip_test:t_echo", q("{'format':1,'duration':'permanent','boon':{'triggers':[{'on':'hit','do':[{'piece':'cast','spell':'cantrip_test:shove'}]}]}}"),
            "spell", "cantrip_test:root_it", spell("", "", "{'piece':'status','status':'cantrip_test:rooted'}"),
            "spell", "cantrip_test:burn_it", spell("", "", "{'piece':'status','status':'cantrip_test:burning'}"),
            "status", "cantrip_test:aching", q("{'format':1,'stacking':'stack','max_stacks':3,'duration':100,'pulse':{'every':20,'do':[{'piece':'damage','element':'cantrip:fire','amount':1}]}}"),
            "status", "cantrip_test:echoing", q("{'format':1,'stacking':'stack','max_stacks':50,'duration':100,'show':{'on_start':[],'on_change':[]}}"),
            "status", "cantrip_test:a_first", q("{'format':1,'duration':40,'show':{'on_end':[]}}"),
            "status", "cantrip_test:regripping", q("{'format':1,'duration':40,'controls':['root'],'groups':['cantrip:immobilize'],'show':{'on_end':[]}}"),
            "status", "cantrip_test:stretching", q("{'format':1,'stacking':'extend','duration':40,'pulse':{'every':20,'do':[{'piece':'outcome','outcome':[]}]}}"),
            "status", "cantrip_test:bigger", q("{'format':1,'duration':50,'boon':{'bonuses':[{'scope':'global','stat':'cantrip:damage','flat':10}]}}"),
            "status", "cantrip_test:smaller", q("{'format':1,'duration':50,'boon':{'bonuses':[{'scope':'global','stat':'cantrip:damage','flat':-1}]}}"),
            "enchantment", "cantrip_test:n_marks", q("{'format':1,'break_effect':[{'piece':'damage','element':'cantrip:arcane','amount':1}]}"));

    private static final class F {
        final Harness h = new Harness(DEFS);
        final Harness.Stand caster = h.caster();
        final List<Event> events = new ArrayList<>();
        final List<Battle.HitReport> hits = new ArrayList<>();
        final List<String> changes = new ArrayList<>();

        F(final String... faces) {
            h.loadout(caster, staff(1, null, null, "n_marks", faces(faces)));
            h.battle.onEvent(events::add);
            h.battle.onHit(hits::add);
            h.battle.onStatus(x -> changes.add(x.status().getPath() + " " + x.stacks() + (x.ticksLeft().isPresent() ? " " + x.ticksLeft().getAsInt() : "")));
        }

        Harness.Stand mob(final String name, final float health) {
            return h.enemy(name, health, 0, null, new Vec3(5, 0, 0));
        }

        void cast(final int face) {
            assertEquals(Battle.CastResult.CAST, h.battle.cast(caster, face));
        }

        long count(final Model.EventKind k) {
            return events.stream().filter(e -> e.kind() == k).count();
        }

        boolean broken(final Harness.Stand s) {
            return h.battle.breaks().broken(s.id, h.tick);
        }
    }

    @Test
    void aHurtThatThrowsLeavesNothingForTheNextHit() {
        final F f = new F("f10");
        final Harness.Stand m = f.mob("m", 100);
        m.onReceive = () -> {
            m.onReceive = null;
            assertTrue(f.h.battle.inFlight().isPresent());
            f.h.battle.gone(m.id);
            throw new IllegalStateException("another mod's handler");
        };
        try {
            f.h.battle.cast(f.caster, 0);
        } catch (final IllegalStateException e) {
            assertEquals("another mod's handler", e.getMessage());
        }
        assertTrue(f.h.battle.inFlight().isEmpty());
        f.hits.clear();
        f.h.run(1);
        f.cast(0);
        assertEquals(1, f.count(Model.EventKind.HIT));
        assertEquals(10, f.h.battle.breaks().fill(m.id));
    }

    // ---- what the commands and the rows ask ---------------------------------------------------------------------------------

    @Test
    void aStatusLaidOutrightIsRefusedWhileItsBearerIsHeldOrClear() {
        final F f = new F("f10");
        final Harness.Stand m = f.mob("m", 100);
        assertTrue(f.h.battle.lay(m, rl("cantrip_test:rooted")));
        assertFalse(f.h.battle.lay(m, rl("cantrip_test:rooted")), "held already");
        f.h.run(45);
        assertTrue(f.h.battle.statuses().get(m.id, rl("cantrip_test:rooted")).isEmpty());
        assertFalse(f.h.battle.lay(m, rl("cantrip_test:rooted")), "clear of holds");
        assertTrue(f.h.battle.lay(m, rl("cantrip_test:burning")), "no hold, so clarity does not meet it");
        assertFalse(f.h.battle.lay(m, rl("cantrip_test:nothing")), "no such status");
        m.health = 0;
        assertFalse(f.h.battle.lay(m, rl("cantrip_test:aching")), "dead");
    }

    @Test
    void aRuleGivesAStatusByTheRulesASpellsMeets() {
        final F f = new F("f10");
        final Harness.Stand m = f.mob("m", 100);
        assertTrue(f.h.battle.give(m, rl("cantrip_test:rooted"), NOBODY));
        assertFalse(f.h.battle.give(m, rl("cantrip_test:rooted"), NOBODY), "held already");
        f.h.run(45);
        assertTrue(f.h.battle.statuses().get(m.id, rl("cantrip_test:rooted")).isEmpty(), "it ends by its own time");
        assertFalse(f.h.battle.give(m, rl("cantrip_test:rooted"), NOBODY), "clear of holds");
        assertTrue(f.h.battle.give(f.caster, rl("cantrip_test:rooted"), NOBODY), "a player is held as a creature is");
        assertFalse(f.h.battle.give(m, rl("cantrip_test:nothing"), NOBODY), "no such status");
        final Harness.Stand spared = f.mob("spared", 100);
        spared.spared = true;
        assertFalse(f.h.battle.give(spared, rl("cantrip_test:rooted"), NOBODY), "no hold on who is spared");
        assertTrue(f.h.battle.give(spared, rl("cantrip_test:bigger"), NOBODY), "what holds nobody they may have");
        m.health = 0;
        assertFalse(f.h.battle.give(m, rl("cantrip_test:aching"), NOBODY), "dead");
    }

    @Test
    void aStatusThatGivesItselfEndsAtTheDepthLimit() {
        final F f = new F("f10");
        final Harness.Stand m = f.mob("m", 100);
        f.h.host.acts = () -> f.h.battle.give(m, rl("cantrip_test:echoing"), NOBODY);
        assertTrue(f.h.battle.give(m, rl("cantrip_test:echoing"), NOBODY));
        assertEquals(5, f.h.battle.statuses().get(m.id, rl("cantrip_test:echoing")).orElseThrow().stacks().size(), "its own, and one at each depth to 4");
        f.h.host.acts = () -> { };
        assertTrue(f.h.battle.give(m, rl("cantrip_test:echoing"), NOBODY), "the chain is over: the next is a chain of its own");
    }

    @Test
    void aHoldThatEndsIsClearBeforeWhatItsEndGives() {
        final F f = new F("f10");
        final Harness.Stand m = f.mob("m", 100);
        final Harness.Stand two = f.mob("two", 100);
        assertTrue(f.h.battle.give(m, rl("cantrip_test:regripping"), NOBODY));
        assertTrue(f.h.battle.give(two, rl("cantrip_test:a_first"), NOBODY));
        assertTrue(f.h.battle.give(two, rl("cantrip_test:regripping"), NOBODY));
        final int[] ran = new int[1];
        f.h.host.acts = () -> {
            ran[0]++;
            assertFalse(f.h.battle.give(m, rl("cantrip_test:regripping"), NOBODY), "its own end gives it again");
            assertFalse(f.h.battle.give(two, rl("cantrip_test:regripping"), NOBODY), "another's end in the same tick gives it again");
        };
        f.h.run(45);
        assertEquals(3, ran[0], "each end ran its outcome");
        final Harness.Stand early = f.mob("early", 100);
        f.h.host.acts = () -> assertFalse(f.h.battle.give(early, rl("cantrip_test:regripping"), NOBODY), "taken off early, its end gives it again");
        assertTrue(f.h.battle.give(early, rl("cantrip_test:regripping"), NOBODY));
        assertTrue(f.h.battle.removeStatus(early.id, rl("cantrip_test:regripping")));
        assertTrue(f.h.battle.statuses().get(early.id, rl("cantrip_test:regripping")).isEmpty());
        assertTrue(f.h.battle.statuses().get(m.id, rl("cantrip_test:regripping")).isEmpty());
        assertTrue(f.h.battle.statuses().get(two.id, rl("cantrip_test:regripping")).isEmpty());
    }

    @Test
    void aStatusThatExtendsItselfEndsAtTheDepthLimit() {
        final F f = new F("f10");
        final Harness.Stand m = f.mob("m", 100);
        f.h.host.acts = () -> f.h.battle.give(m, rl("cantrip_test:stretching"), NOBODY);
        assertTrue(f.h.battle.give(m, rl("cantrip_test:stretching"), NOBODY));
        f.h.run(1000);
        assertTrue(f.h.battle.statuses().get(m.id, rl("cantrip_test:stretching")).isEmpty(), "it is on for ever");
    }

    @Test
    void aStatusARuleGivesIsItsActorsOwn() {
        final F f = new F("f10");
        final Harness.Stand m = f.mob("m", 100);
        assertTrue(f.h.battle.give(m, rl("cantrip_test:aching"), Optional.of(f.caster.id)));
        f.h.run(45);
        assertTrue(m.health < 100, "it does the actor's damage");
    }

    @Test
    void aCreatureIsBrokenForItsWindowAndNobodyElseIs() {
        final F f = new F("f10");
        final Harness.Stand m = f.mob("m", 100);
        assertFalse(f.h.battle.broken(m.id), "nothing has hit it");
        assertFalse(f.h.battle.broken(f.caster.id), "a player has no meter");
        f.cast(0);
        assertFalse(f.h.battle.broken(m.id), "a meter that only fills");
        for (int i = 0; i < 2; i++) f.cast(0);
        assertTrue(f.h.battle.broken(m.id));
        f.h.run(101);
        assertFalse(f.h.battle.broken(m.id), "the window is over");
    }

    @Test
    void aMeterInWordsAndAResistanceNowFollowTheBreak() {
        final F f = new F("f10");
        final Harness.Stand m = f.mob("m", 100);
        final int bare = f.h.battle.resistanceNow(m, c("fire"));
        assertEquals(0, bare);
        assertEquals("0 of 25", f.h.battle.meter(m));
        f.cast(0);
        assertEquals("10 of 25", f.h.battle.meter(m));
        f.cast(0);
        f.cast(0);
        assertTrue(f.broken(m));
        assertTrue(f.h.battle.meter(m).startsWith("broken, "), f.h.battle.meter(m));
        assertEquals("no meter", f.h.battle.meter(f.caster));
    }

    @Test
    void theCountersStartAgain() {
        final F f = new F("f10");
        f.mob("m", 100);
        f.cast(0);
        assertEquals(10, f.h.battle.instruments().maxHit());
        f.h.battle.instruments().drop(Instruments.Drop.SPARED);
        f.h.battle.instruments().nonFinite();
        f.h.battle.instruments().queueTicks(3);
        f.h.battle.instruments().reset();
        assertEquals(new Instruments().toString(), f.h.battle.instruments().toString());
    }

    // ---- N9: what counts toward the break ------------------------------------------------------------------------------------

    @Test
    void aHitTheCreatureRefusesFillsNothingAndBreaksNothing() {
        final F f = new F("f10");
        final Harness.Stand m = f.mob("m", 20);
        m.refuses = true;
        f.cast(0);
        assertEquals(0, f.h.battle.breaks().fill(m.id));
        assertFalse(f.broken(m));
        assertEquals(0, f.count(Model.EventKind.BREAK));
        m.refuses = false;
        f.h.run(1);
        f.cast(0);
        assertTrue(f.broken(m), "taken, the same hit breaks it");
    }

    @Test
    void aOneShotStillBreaksBeforeItKills() {
        final F f = new F("f10");
        f.mob("m", 10);
        f.cast(0);
        final List<Model.EventKind> order = f.events.stream().map(Event::kind)
                .filter(k -> List.of(Model.EventKind.BREAK, Model.EventKind.HIT, Model.EventKind.KILL, Model.EventKind.DIED, Model.EventKind.BREAK_ENDED).contains(k)).toList();
        assertEquals(List.of(Model.EventKind.BREAK, Model.EventKind.HIT, Model.EventKind.KILL, Model.EventKind.DIED, Model.EventKind.BREAK_ENDED), order);
    }

    // ---- N11: a hit inside a hit ------------------------------------------------------------------------------------------------

    @Test
    void aHitSetOffInsideAnothersHurtLeavesTheOuterOneInFlight() {
        final F f = new F("f10");
        final Harness.Stand m = f.mob("m", 10);
        // The game answers the hurt with a blow of its own making: another battle's hit nested in this one, then the death.
        m.onReceive = () -> {
            m.onReceive = null;
            final Harness.Stand other = f.h.enemy("other", 10, 0, null, new Vec3(5, 0, 0.1));
            f.h.battle.cast(f.caster, 0);
            assertEquals(Optional.of(m.id), f.h.battle.inFlight().map(Battle.Hit::target), "the outer hit is the one in flight again");
            assertFalse(other.alive());
            assertFalse(m.alive(), "the inner burst reaches it too, and kills it first");
        };
        f.cast(0);
        assertTrue(f.h.battle.inFlight().isEmpty());
        for (final Model.EventKind k : List.of(Model.EventKind.BREAK, Model.EventKind.KILL, Model.EventKind.DIED, Model.EventKind.BREAK_ENDED)) {
            assertEquals(1, f.events.stream().filter(e -> e.kind() == k && e.target().filter(m.id::equals).isPresent()).count(), k + " of the one that died inside its own hurt");
        }
        assertEquals(0, f.h.battle.breaks().tracked().size(), "no meter of the dead");
    }

    @Test
    void aCreatureThatLeavesInsideItsOwnHurtLeavesNoMeterBehind() {
        final F f = new F("pull");
        final Harness.Stand m = f.mob("m", 1000);
        m.onReceive = () -> f.h.battle.gone(m.id);
        f.cast(0);
        assertEquals(0, f.h.battle.breaks().tracked().size());
        m.onReceive = null;
        f.cast(0);
        assertEquals(1, f.h.battle.breaks().fill(m.id), "the next hit finds it as any other");
    }

    // ---- N6: the push ---------------------------------------------------------------------------------------------------------------

    @Test
    void aPushIsGivenOnceForABlowInTwoElementsFromWhereThePieceSays() {
        final F f = new F("shove", "pull");
        final Harness.Stand m = f.mob("m", 100);
        f.cast(0);
        assertEquals(List.of("1.5 from " + f.caster.pos), m.pushes);
        m.pushes.clear();
        f.cast(1);
        assertEquals(List.of("-0.5 from " + m.pos), m.pushes, "a pull, from the hit's own place");
    }

    @Test
    void theSpellsPushIsForItsOwnCastNotItsPulses() {
        final F f = new F("windy");
        final Harness.Stand m = f.mob("m", 100);
        f.cast(0);
        f.h.run(21);
        assertEquals(1, f.hits.size());
        assertEquals(List.of(), m.pushes);
    }

    @Test
    void theSpellsPushIsNotForWhatATriggerCasts() {
        final F f = new F("pull");
        final Harness.Stand m = f.mob("m", 1000);
        f.h.give(f.caster, "t_echo");
        f.cast(0);
        f.h.run(2);
        assertEquals(3, f.hits.size(), "the pull, then a free shove in two elements");
        assertEquals(List.of("-0.5 from " + m.pos), m.pushes);
    }

    @Test
    void neitherTheDeadNorARefuserIsPushed() {
        final F f = new F("pull");
        final Harness.Stand m = f.mob("m", 1);
        f.cast(0);
        assertFalse(m.alive());
        assertEquals(List.of(), m.pushes);
        final Harness.Stand n = f.mob("n", 100);
        n.refuses = true;
        f.cast(0);
        assertEquals(List.of(), n.pushes);
    }

    // ---- N7: creative ------------------------------------------------------------------------------------------------------------------

    @Test
    void aCastThatSpendsNothingNeedsNoChargeAndStillCools() {
        final F f = new F("slow");
        f.mob("m", 1000);
        final ChargeBook book = new ChargeBook();
        f.h.books.put(f.caster.id, book);
        for (int i = 0; i < 9; i++) book.spend(rl("slow"), 0, Optional.empty(), false, 0);
        assertEquals(Battle.CastResult.NO_CHARGE, f.h.battle.cast(f.caster, 0));
        assertEquals(Battle.CastResult.CAST, f.h.battle.cast(f.caster, 0, false));
        assertEquals(9, book.state(rl("slow")).spent());
        assertEquals(Battle.CastResult.COOLDOWN, f.h.battle.cast(f.caster, 0, false));
        assertEquals(0, f.count(Model.EventKind.CHARGES));
    }

    @Test
    void aCastThatSpendsNothingStillRecovers() {
        final F f = new F("brisk");
        f.mob("m", 1000);
        assertEquals(Battle.CastResult.CAST, f.h.battle.cast(f.caster, 0, false));
        assertEquals(Battle.CastResult.RECOVERY, f.h.battle.cast(f.caster, 0, false));
        f.h.run(10);
        assertEquals(Battle.CastResult.CAST, f.h.battle.cast(f.caster, 0, false));
    }

    // ---- N3: a player who has not cast yet ----------------------------------------------------------------------------------------

    @Test
    void aPlayerWhoIsHereRechargesBeforeTheirFirstCastAndOneGoneDoesNot() {
        final F f = new F("f10");
        final ChargeBook book = new ChargeBook();
        f.h.books.put(f.caster.id, book);
        for (int i = 0; i < 3; i++) book.spend(rl("f10"), 0, Optional.empty(), false, 0);
        f.h.run(100);
        assertEquals(3, book.state(rl("f10")).spent(), "nobody has said they are here");
        f.h.battle.present(f.caster.id);
        f.h.run(81);
        assertEquals(1, book.state(rl("f10")).spent(), "one every 40 ticks");
        f.h.battle.gone(f.caster.id);
        f.h.run(100);
        assertEquals(1, book.state(rl("f10")).spent());
    }

    @Test
    void aPlayerSentAwayByTheirOwnRechargeDoesNotStopTheTick() {
        final F f = new F("f10");
        final Harness.Stand friend = f.h.player("friend", true, new Vec3(0, 0, 3));
        for (final Harness.Stand s : List.of(f.caster, friend)) {
            f.h.loadout(s, staff(1, faces("f10")));
            final ChargeBook book = new ChargeBook();
            book.spend(rl("f10"), 0, Optional.empty(), false, 0);
            f.h.books.put(s.id, book);
            f.h.battle.present(s.id);
        }
        f.h.battle.onEvent(e -> {
            if (e.kind() == Model.EventKind.CHARGES) f.h.battle.gone(e.caster().orElseThrow());
        });
        f.h.run(41);
        assertEquals(2, f.count(Model.EventKind.CHARGES), "both recharged in the one tick");
    }

    @Test
    void aRechargeHeldByCombatGoesOnWhenAReloadLetsItRunInCombat() {
        final ChargeBook b = new ChargeBook();
        b.spend(rl("slow"), 0, Optional.of(new Defs.TimeAvenue(40, 1, false)), true, 100);
        b.tick(rl("slow"), 4, Optional.of(new Defs.TimeAvenue(40, 1, false)), true, 101);
        assertEquals(3, b.current(rl("slow"), 4), "held while the fight lasts");
        for (long now = 102; now <= 200; now++) b.tick(rl("slow"), 4, Optional.of(new Defs.TimeAvenue(40, 1, true)), true, now);
        assertEquals(4, b.current(rl("slow"), 4), "the file now says it goes on in a fight");
    }

    // ---- N4: what the core is told of statuses --------------------------------------------------------------------------------------

    @Test
    void everyChangeOfAStatusIsToldClarityToo() {
        final F f = new F("burn_it", "root_it");
        f.mob("m", 1000);
        f.cast(0);
        f.h.run(10);
        f.cast(0);
        assertEquals(List.of("burning 1 60", "burning 2 60"), f.changes);
        f.h.run(50);
        assertEquals("burning 1 10", f.changes.get(2), "one stack has run out");
        f.h.run(10);
        assertEquals("burning 0", f.changes.get(3));
        f.changes.clear();
        f.cast(1);
        f.h.run(40);
        assertEquals(List.of("rooted 1 40", "rooted 0", "clear_of_holds 1 100"), f.changes);
        f.h.run(100);
        assertEquals("clear_of_holds 0", f.changes.get(3));
    }

    @Test
    void theEndOfAStatusWhoseFileIsGoneIsTold() {
        final F f = new F("burn_it", "f10");
        final Harness.Stand m = f.mob("m", 1000);
        f.cast(0);
        final java.util.SortedMap<net.minecraft.resources.ResourceLocation, dev.acemagex.cantrip.data.Defs.Status> less = new java.util.TreeMap<>(DEFS.statuses());
        less.remove(rl("burning"));
        f.h.battle.definitions(PlayableRulesTest.withStatuses(less));
        f.h.run(60);
        assertEquals(List.of("burning 1 60", "burning 0"), f.changes);
        f.h.battle.definitions(DEFS);
        f.cast(0);
        f.h.battle.definitions(PlayableRulesTest.withStatuses(less));
        m.health = 0;
        f.h.battle.died(m, Optional.empty());
        assertEquals("burning 0", f.changes.get(3), "at a death too");
    }

    private static Definitions withStatuses(final java.util.SortedMap<net.minecraft.resources.ResourceLocation, dev.acemagex.cantrip.data.Defs.Status> statuses) {
        final Definitions d = DEFS;
        return new Definitions(d.generation() + 1, d.elements(), d.tags(), d.spells(), d.gems(), d.glyphs(), d.pairs(), statuses, d.controlGroups(), d.recharges(), d.frames(), d.woods(),
                d.enchantments(), d.namedEffects(), d.curioSources(), d.curioResults(), d.kinds(), d.types(), d.species(), d.resistanceDisplays(), d.breakDisplays(), d.refused());
    }

    @Test
    void aDeathEndsWhatIsMirrored() {
        final F f = new F("burn_it", "f10");
        f.mob("m", 5);
        f.cast(0);
        f.cast(1);
        assertEquals(List.of("burning 1 60", "burning 0"), f.changes);
    }

    // ---- N5: zones ------------------------------------------------------------------------------------------------------------------------

    @Test
    void aZoneIsToldWithWhatItTakesToShowIt() {
        final F f = new F("windy");
        f.mob("m", 100);
        final List<Battle.AreaMade> made = new ArrayList<>();
        f.h.battle.onArea(made::add);
        f.cast(0);
        assertEquals(1, made.size());
        assertEquals(new Vec3(5, 0, 0), made.get(0).point());
        assertEquals(9, made.get(0).radius());
        assertEquals(20, made.get(0).duration());
        assertEquals(Optional.of(rl("windy")), made.get(0).spell().map(ResolvedSpell::spell));
    }

    @Test
    void aZoneLiesWhereItWasLaidAndAPoolOnTheGroundUnderIt() {
        // Aimed by a caster, and laid where a burst strikes: at one on the ground, 3 blocks up, and 6, where there is no ground near.
        for (final String[] of : new String[][] {{"aimed_zone", "aimed_pool"}, {"both"}}) {
            assertEquals(List.of("ZONE 0.0", "POOL 0.0"), laid(0, of));
            assertEquals(List.of("ZONE 3.0", "POOL 0.0"), laid(3, of));
            assertEquals(List.of("ZONE 6.0"), laid(6, of));
        }
    }

    /** What the spells lay at a creature so far up, and how high each lies. */
    private static List<String> laid(final double up, final String... spells) {
        final F f = new F(spells);
        f.mob("m", 100).pos = new Vec3(5, up, 0);
        final List<String> made = new ArrayList<>();
        f.h.battle.onArea(a -> {
            assertEquals(new Vec3(5, a.point().y, 0), a.point());
            made.add(a.kind() + " " + a.point().y);
        });
        for (int i = 0; i < spells.length; i++) f.cast(i);
        return made;
    }

    @Test
    void aPoolReachesAsHighAsAJumpAndAZoneEveryoneNear() {
        for (final String of : List.of("high_zone", "high_pool")) {
            final F f = new F(of);
            final Harness.Stand stands = f.mob("stands", 100), jumps = f.mob("jumps", 100), flies = f.mob("flies", 100);
            jumps.pos = stands.pos.add(0, 1.25, 0);
            flies.pos = stands.pos.add(0, 1.5, 0);
            f.cast(0);
            f.h.run(20);
            assertEquals(List.of(1.0, 1.0, of.equals("high_zone") ? 1.0 : 0.0), List.of(stands.taken, jumps.taken, flies.taken), of);
        }
    }

    @Test
    void aLineStrikesEachWhereItMeetsThem() {
        // 30 blocks long, through one at 5 and one at 9: what it lays lies at each of them, and it pushes from there, not from its end.
        final F f = new F("through");
        final Harness.Stand near = f.mob("near", 100), far = f.mob("far", 100);
        far.pos = new Vec3(9, 0, 0);
        final List<String> made = areas(f);
        f.cast(0);
        assertEquals(List.of("ZONE 5.0", "ZONE 9.0", "POOL 5.0", "POOL 9.0"), made);
        assertEquals(List.of(List.of("1.0 from " + near.pos), List.of("1.0 from " + far.pos)), List.of(near.pushes, far.pushes));
    }

    @Test
    void aFreeCastsZoneAndPoolGoToWhomItIsAimedAt() {
        final F f = new F("calls");
        f.mob("struck", 100);
        f.mob("aimed at", 100).pos = new Vec3(9, 0, 0);
        final List<String> made = areas(f);
        f.cast(0);
        assertEquals(List.of("ZONE 9.0", "POOL 9.0"), made);
    }

    private static List<String> areas(final F f) {
        final List<String> made = new ArrayList<>();
        f.h.battle.onArea(a -> made.add(a.kind() + " " + a.point().x));
        return made;
    }

    @Test
    void aZoneAndAPoolOfOneCastEachPulseAndEndByThemselves() {
        final F f = new F("both");
        f.mob("m", 100);
        f.cast(0);
        f.h.run(40);
        assertEquals(List.of(1, 1, 1, 1, 7, 7), f.hits.stream().map(Battle.HitReport::landed).sorted().toList(), "two pulses of each, and what each does as it ends");
    }

    // ---- N10: versions ----------------------------------------------------------------------------------------------------------------------

    @Test
    void aForgottenBearersNextStatusesAreNotTakenForTheLast() {
        // Bigger, then death or a reload, then smaller: each is the first change of a bearer newly made.
        final F f = new F("shove");
        final Harness.Stand m = f.mob("m", 1000);
        f.h.battle.statuses().apply(f.caster.id, DEFS.statuses().get(rl("bigger")), CastRecord.reactive(0, f.caster.id), 0, OptionalInt.of(50));
        f.cast(0);
        assertEquals(12, f.hits.get(0).raw());
        f.h.battle.gone(f.caster.id);
        f.h.battle.statuses().apply(f.caster.id, DEFS.statuses().get(rl("smaller")), CastRecord.reactive(0, f.caster.id), 0, OptionalInt.of(50));
        f.hits.clear();
        f.h.run(1);
        f.cast(0);
        assertEquals(1, f.hits.get(0).raw());
        assertTrue(m.alive());
    }

    // ---- N2: what outlives a battle ------------------------------------------------------------------------------------------------------

    /** The same creature in another battle, 500 ticks later by the clock, taken up with what the first kept of it. */
    private static F movedOn(final F from, final Harness.Stand m) {
        final Optional<Kept> kept = from.h.battle.keep(m.id);
        final F to = new F("f10", "ache", "root_it");
        to.h.tick = from.h.tick + 500;
        final Harness.Stand n = to.mob(m.name, m.max);
        assertEquals(m.id, n.id);
        kept.ifPresent(k -> to.h.battle.takeUp(n, k));
        return to;
    }

    @Test
    void aCreatureWithNothingOnItKeepsNothing() {
        final F f = new F("f10");
        assertEquals(Optional.empty(), f.h.battle.keep(f.mob("m", 100).id));
    }

    @Test
    void statusesGoOnWithTheTicksTheyHadLeftAndPulseOnTime() {
        final F f = new F("ache");
        final Harness.Stand m = f.mob("m", 1000);
        f.cast(0);
        f.h.run(30);
        f.cast(0);
        f.h.run(5);                                                                       // pulsed at 20; the next is due in 5; stacks end in 65 and 95
        final F g = movedOn(f, m);
        assertEquals(List.of("aching 2 95"), g.changes);
        assertEquals(0, g.events.size(), "nothing has happened to it: no event");
        g.h.run(4);
        assertEquals(0, g.hits.size());
        g.h.run(1);
        assertEquals(1, g.hits.size());
        g.h.run(60);
        assertEquals("aching 1 30", g.changes.get(1));
        g.h.run(30);
        assertEquals("aching 0", g.changes.get(2));
    }

    @Test
    void aBreakGoesOnForWhatWasLeftOfItAndItsPauseAfter() {
        final F f = new F("f10");
        final Harness.Stand m = f.mob("m", 40);
        f.cast(0);
        f.h.run(2);                                                                       // the effect has fired
        assertTrue(f.broken(m));
        f.h.run(58);
        F g = movedOn(f, m);
        final Harness.Stand n = g.h.pens.stands.get(m.id);
        assertTrue(g.broken(n));
        g.cast(0);
        g.h.run(2);
        assertEquals(0, g.hits.stream().filter(x -> x.hit().element().equals(c("arcane"))).count(), "the effect fires once a break, whichever battle it is in");
        g.h.run(37);
        assertTrue(g.broken(n));
        g.h.run(1);
        assertFalse(g.broken(n), "100 ticks in all");
        n.undying = true;
        g.h.run(60);
        g = movedOn(g, n);
        final Harness.Stand o = g.h.pens.stands.get(m.id);
        o.undying = true;
        g.h.run(39);
        g.cast(0);
        assertFalse(g.broken(o), "the pause is not skipped: 60 of 100, and 39");
        g.h.run(1);
        g.cast(0);
        assertTrue(g.broken(o));
    }

    @Test
    void aFillWardsAndClarityAreKept() {
        final F f = new F("pull", "root_it");
        final Harness.Stand m = f.mob("m", 1000);
        f.cast(0);
        f.cast(1);
        f.h.run(50);                                                                      // rooted for 40, clear for 10
        f.h.battle.statuses().addWards(m.id, 2, OptionalInt.empty());
        final F g = movedOn(f, m);
        assertEquals(1, g.h.battle.breaks().fill(m.id));
        assertEquals(2, g.h.battle.statuses().wards(m.id));
        g.cast(2);
        assertTrue(g.h.battle.statuses().get(m.id, rl("rooted")).isEmpty(), "still clear of holds");
        g.h.run(90);
        g.cast(2);
        assertTrue(g.h.battle.statuses().get(m.id, rl("rooted")).isPresent());
    }

    @Test
    void aMetersIdlenessAndItsStepAreKeptAndOneBegunMeanwhileStands() {
        final java.util.UUID who = java.util.UUID.randomUUID();
        final Breaks.Rule rule = new Breaks.Rule(40, 100, 100);
        final Breaks a = new Breaks();
        a.fill(who, 30, rule, 10);
        assertEquals(3, a.crossed(who, 40, 4));
        final Kept.Meter kept = a.keep(who, 70).orElseThrow();
        final Breaks b = new Breaks();
        b.takeUp(who, kept, 1000);
        assertEquals(-1, b.crossed(who, 40, 4), "the step its display shows already");
        assertFalse(b.decayed(who, 100, 1039));
        assertTrue(b.decayed(who, 100, 1040), "60 ticks idle there, 40 here");
        final Breaks c = new Breaks();
        c.fill(who, 5, rule, 1000);
        c.takeUp(who, kept, 1000);
        assertEquals(5, c.fill(who));
    }

    @Test
    void twoStacksOfOneChainShareOneStill() {
        final F f = new F("ache_twice");
        final Harness.Stand m = f.mob("m", 1000);
        f.cast(0);
        final List<Statuses.Stack> before = f.h.battle.statuses().get(m.id, rl("aching")).orElseThrow().stacks();
        assertEquals(before.get(0).record().rootId(), before.get(1).record().rootId());
        final List<Statuses.Stack> after = movedOn(f, m).h.battle.statuses().get(m.id, rl("aching")).orElseThrow().stacks();
        assertEquals(2, after.size());
        assertEquals(after.get(0).record().rootId(), after.get(1).record().rootId());
    }

    @Test
    void recordsTakenUpGetChainsOfTheirOwn() {
        final F f = new F("ache");
        final Harness.Stand m = f.mob("m", 1000);
        f.cast(0);
        f.cast(0);
        final List<Statuses.Stack> before = f.h.battle.statuses().get(m.id, rl("aching")).orElseThrow().stacks();
        assertNotEquals(before.get(0).record().rootId(), before.get(1).record().rootId());
        final F g = movedOn(f, m);
        g.cast(0);                                                                        // a cast of this battle's own, with its lowest IDs
        final List<Statuses.Stack> after = g.h.battle.statuses().get(m.id, rl("aching")).orElseThrow().stacks();
        assertNotEquals(after.get(0).record().rootId(), after.get(1).record().rootId());
        assertTrue(g.events.stream().filter(e -> e.kind() == Model.EventKind.CAST)
                .noneMatch(e -> after.stream().anyMatch(s -> s.record().rootId() == e.record().rootId())), "no chain of the new battle is an old one's");
        assertEquals(before.get(0).record().about(), after.get(0).record().about());
        assertEquals(before.get(0).record().caster(), after.get(0).record().caster());
    }

    @Test
    void whatItHasMeanwhileStandsAndAStatusWithNoFileIsLeftOut() {
        final F f = new F("ache");
        final Harness.Stand m = f.mob("m", 1000);
        f.cast(0);
        final Kept k = f.h.battle.keep(m.id).orElseThrow();
        final F g = new F("ache");
        final Harness.Stand n = g.mob("m", 1000);
        g.cast(0);
        g.cast(0);
        final java.util.Map<net.minecraft.resources.ResourceLocation, Kept.Status> two = new java.util.HashMap<>(k.statuses());
        two.put(rl("no_such_file"), k.statuses().get(rl("aching")));
        g.h.battle.takeUp(n, new Kept(two, 0, Optional.empty()));
        assertEquals(2, g.h.battle.statuses().get(n.id, rl("aching")).orElseThrow().stacks().size());
        assertTrue(g.h.battle.statuses().get(n.id, rl("no_such_file")).isEmpty());
    }

    // ---- N8: the number a display reads ------------------------------------------------------------------------------------------------

    @Test
    void theMetersStepCanBeAskedAtAnyTime() {
        final Breaks b = new Breaks();
        final java.util.UUID who = java.util.UUID.randomUUID();
        assertEquals(0, b.step(who));
        b.fill(who, 30, new Breaks.Rule(40, 100, 100), 0);
        assertEquals(3, b.crossed(who, 40, 4));
        assertEquals(3, b.step(who));
    }
}
