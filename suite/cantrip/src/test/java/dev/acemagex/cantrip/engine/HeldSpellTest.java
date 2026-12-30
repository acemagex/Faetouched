package dev.acemagex.cantrip.engine;

import static dev.acemagex.cantrip.engine.Harness.faces;
import static dev.acemagex.cantrip.engine.Harness.rl;
import static dev.acemagex.cantrip.engine.Harness.staff;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.data.DataReader;
import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.Defs;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A held spell, as far as it needs no game [contract 3.3; the sketch of 0.5.0, section 7]. */
class HeldSpellTest {

    private static final String HIT = "{\"piece\":\"cantrip:damage\",\"element\":\"cantrip:physical\",\"amount\":2}";

    private static String spell(final String stats, final String rest, final String cast) {
        return "{\"format\":1,\"tags\":[],\"damage_types\":[],\"stats\":{\"range\":20,\"max_charges\":3,\"cooldown\":20,\"recovery\":10" + stats + "},"
                + "\"recharge\":\"cantrip_test:heavy\"," + rest + "\"cast\":" + cast + "}";
    }

    private static final String BURST = "{\"piece\":\"cantrip:burst\",\"radius\":0.5,\"on_hit\":[" + HIT + "]}";
    private static final String WARD = "\"do\":[{\"piece\":\"cantrip:self\",\"do\":[{\"piece\":\"cantrip:ward\",\"amount\":1}]}]}]}}";

    private static final Definitions DEFS = EngineRulesTest.with(
            "spell", "cantrip_test:jet", spell(",\"cast_time\":40,\"pulse\":10", "\"channel\":\"stream\",", BURST),
            "spell", "cantrip_test:slow", spell(",\"cast_time\":40", "", BURST),
            "spell", "cantrip_test:quick", spell("", "", BURST),
            "spell", "cantrip_test:blast", spell("", "", "{\"piece\":\"cantrip:bolt\",\"on_hit\":[" + BURST + "]}"),
            "glyph", "cantrip_test:l_long", "{\"format\":1,\"paths\":\"cantrip_test:p\"}",
            "pair", "cantrip_test:long_quick", "{\"format\":1,\"spell\":\"cantrip_test:quick\",\"glyph\":\"cantrip_test:l_long\",\"stats\":{\"cast_time\":{\"flat\":25}}}",
            "status", "cantrip_test:t_plain", "{\"format\":1,\"duration\":\"permanent\",\"boon\":{\"triggers\":[{\"on\":\"hit\"," + WARD,
            "status", "cantrip_test:t_pulses", "{\"format\":1,\"duration\":\"permanent\",\"boon\":{\"triggers\":[{\"on\":\"hit\",\"include_periodic\":true," + WARD);

    private static final class F {
        final Harness h = new Harness(DEFS);
        final Harness.Stand caster = h.caster();
        final Harness.Stand dummy = h.enemy("dummy", 1000, 0, null, new Vec3(5, 0, 0));
        final List<Battle.HitReport> hits = new ArrayList<>();
        int casts;

        F(final String face, final String... statuses) {
            dummy.undying = true;
            h.loadout(caster, staff(1, faces(face)));
            for (final String s : statuses) h.give(caster, s);
            h.battle.onHit(hits::add);
            h.battle.onEvent(e -> { if (e.kind() == Model.EventKind.CAST) casts++; });
        }

        Battle.Stream open() {
            final Battle.Opened o = h.battle.open(caster, 0, true);
            assertEquals(Battle.CastResult.CAST, o.result());
            return o.stream().orElseThrow();
        }

        /** Holds a stream for its whole length. */
        void held(final Battle.Stream s, final int pulses) {
            for (int i = 1; i < pulses; i++) {
                h.run(10);
                h.battle.pulse(s);
            }
        }

        /** Each delivery, and whether the caster's client has shown it at the press. */
        List<String> shown() {
            return h.pens.delivered.stream().map(d -> d.kind() + " " + d.atPress()).toList();
        }

        int charges() {
            return h.books.get(caster.id).current(rl("jet"), 3);
        }
    }

    @Test
    void aStreamIsOneCastAndOneChargeHoweverOftenItPulses() {
        final F f = new F("jet");
        f.held(f.open(), 5);
        assertEquals(5, f.hits.size(), "every pulse lands, the first at once");
        assertEquals(1, f.casts);
        assertEquals(2, f.charges());
        assertEquals(1, f.hits.stream().map(x -> x.hit().record().rootId()).distinct().count(), "one chain");
    }

    @Test
    void twoPulsesOnOneTickAreTwoHits() {
        // What a slow bolt of one pulse and a quick one of the next come to: the ledger must not take the second for the first again.
        final F f = new F("jet");
        final Battle.Stream s = f.open();
        f.h.battle.pulse(s);
        assertEquals(2, f.hits.size());
    }

    @Test
    void onlyTheFirstPulseIsAnOrdinaryHit() {
        final F f = new F("jet", "t_plain");
        f.held(f.open(), 5);
        f.h.run(2);
        assertEquals(List.of(false, true, true, true, true), f.hits.stream().map(x -> x.hit().record().periodic()).toList());
        assertEquals(1, f.h.battle.statuses().wards(f.caster.id), "a trigger that does not ask for pulses answers a stream once");
        final F g = new F("jet", "t_pulses");
        g.held(g.open(), 5);
        g.h.run(2);
        assertEquals(5, g.h.battle.statuses().wards(g.caster.id), "and one that does, each time");
    }

    @Test
    void aPressShowsItsCasterTheFirstPieceAlone() {
        final F f = new F("blast");
        assertEquals(Battle.CastResult.CAST, f.h.battle.cast(f.caster, 0));
        assertEquals(List.of("BOLT true", "BURST false"), f.shown(), "what a bolt lets go where it lands no client could show at the press");
        final F g = new F("jet");
        g.held(g.open(), 3);
        assertEquals(List.of("BURST true", "BURST false", "BURST false"), g.shown(), "a later pulse is the server's to tell of");
    }

    @Test
    void theRecoveryAndTheCooldownRunFromTheEnd() {
        final F f = new F("jet");
        final Battle.Stream s = f.open();
        f.held(s, 5);                                                                     // 40 ticks: the ones set at the start have long run out
        f.h.battle.close(s);
        assertEquals(Battle.CastResult.RECOVERY, f.h.battle.ready(f.caster, 0, true).result());
        f.h.run(10);
        assertEquals(10, f.h.battle.ready(f.caster, 0, true).waits(), "20 of cooldown, 10 gone");
        f.h.run(10);
        assertEquals(Battle.CastResult.CAST, f.h.battle.ready(f.caster, 0, true).result());
        assertEquals(2, f.charges(), "closing spends nothing");
    }

    @Test
    void aStreamCutOffWithoutAWordLeavesTheLongerWait() {
        final F f = new F("jet");
        f.open();                                                                         // and nobody ever closes it
        assertEquals(50, f.h.battle.ready(f.caster, 0, true).waits(), "40 of holding and 10 of recovery");
        f.h.run(50);
        assertEquals(Battle.CastResult.COOLDOWN, f.h.battle.ready(f.caster, 0, true).result());
        assertEquals(10, f.h.battle.ready(f.caster, 0, true).waits(), "40 and 20 of cooldown, 50 gone");
    }

    @Test
    void lettingGoEarlyPullsTheWaitsIn() {
        final F f = new F("jet");
        final Battle.Stream s = f.open();
        f.h.run(5);
        f.h.battle.close(s);
        assertEquals(10, f.h.battle.ready(f.caster, 0, true).waits());
    }

    @Test
    void aStreamThatIsRefusedOpensNothing() {
        final F f = new F("jet");
        f.h.battle.close(f.open());
        final Battle.Opened o = f.h.battle.open(f.caster, 0, true);
        assertEquals(Battle.CastResult.RECOVERY, o.result());
        assertTrue(o.stream().isEmpty());
        assertEquals(1, f.hits.size());
        assertEquals(2, f.charges());
    }

    @Test
    void aStreamPulsesNoMoreOnceItsCasterIsDead() {
        final F f = new F("jet");
        final Battle.Stream s = f.open();
        f.caster.health = 0;
        f.h.battle.pulse(s);
        assertEquals(1, f.hits.size());
    }

    @Test
    void aSpellIsHeldIfItHasACastTimeWhoeverGaveIt() {
        assertEquals(Optional.of(Defs.Channel.STREAM), held("jet"));
        assertEquals(Optional.of(Defs.Channel.WINDUP), held("slow"), "with nothing said, a wind-up");
        assertEquals(Optional.empty(), held("quick"));
        assertEquals(Optional.of(Defs.Channel.WINDUP), held("quick+l_long"), "a glyph can make a quick spell one");
    }

    private static Optional<Defs.Channel> held(final String face) {
        final F f = new F(face);
        return f.h.battle.resolve(f.caster.id, 0).orElseThrow().held();
    }

    @Test
    void theReaderRefusesAChannelThatCannotBe() {
        refused("no cast_time", spell("", "\"channel\":\"stream\",", BURST), "it has no stat cast_time");
        refused("a stream without pulse", spell(",\"cast_time\":40", "\"channel\":\"stream\",", BURST), "it needs the stat pulse");
        refused("another word", spell(",\"cast_time\":40", "\"channel\":\"hum\",", BURST), "\"windup\" or \"stream\"");
        for (final String lies : List.of("zone", "pool")) {
            final String zone = "{\"piece\":\"cantrip:" + lies + "\",\"radius\":1,\"duration\":40,\"each_pulse\":[" + HIT + "]}";
            refused("a stream of zones", spell(",\"cast_time\":40,\"pulse\":10", "\"channel\":\"stream\",", zone), "may not run inside a pulse");
            final String leaves = "{\"piece\":\"cantrip:burst\",\"radius\":1,\"on_hit\":[" + zone + "]}";
            refused("a stream whose hits leave zones", spell(",\"cast_time\":40,\"pulse\":10", "\"channel\":\"stream\",", leaves), "may not run inside a pulse");
            EngineRulesTest.with("spell", "cantrip_test:fine", spell(",\"cast_time\":40,\"pulse\":10", "\"channel\":\"windup\",", zone));      // wound up, it is one zone
        }
    }

    private static void refused(final String what, final String json, final String why) {
        final var files = TestEnv.sliceFiles();
        TestEnv.put(files, "spell", "cantrip_test:bad", json);
        final List<String> r = DataReader.read(files, TestEnv.env()).definitions().refused();
        assertTrue(r.size() == 1 && r.get(0).contains(why), what + ": " + r);
    }
}
