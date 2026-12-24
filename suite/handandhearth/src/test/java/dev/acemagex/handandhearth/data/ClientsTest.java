package dev.acemagex.handandhearth.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import dev.acemagex.handandhearth.data.ProcessFile.Yield;
import dev.acemagex.handandhearth.rules.Amount;
import dev.acemagex.handandhearth.rules.Clock;
import dev.acemagex.handandhearth.rules.Engine;
import dev.acemagex.handandhearth.rules.Fit;
import dev.acemagex.handandhearth.rules.Hands;
import dev.acemagex.handandhearth.rules.Hands.Lifted;
import dev.acemagex.handandhearth.rules.Ran;
import dev.acemagex.handandhearth.rules.State;
import dev.acemagex.handandhearth.rules.Turn;
import dev.acemagex.handandhearth.rules.Work;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What the mod is for (docs/core.md, "What It Must Carry"), each written as its files would be and worked out by hand. */
class ClientsTest {

    private static final ResourceLocation STATION = ResourceLocation.parse("test:station");

    private Definitions<String> data;
    private Engine<Yield<String>> engine;
    private State now;

    private void station(final int slots, final String station, final String... processes) {
        final Read read = Read.of(station, processes);
        assertEquals(List.of(), read.errors);
        data = read.data();
        engine = data.engine(STATION).orElseThrow();
        now = State.empty(new At(0), 0, slots);
    }

    private record At(long now) implements Clock {
        @Override
        public String name() {
            return "game";
        }

        @Override
        public long since(final long then) {
            return Math.max(0, now - then);
        }
    }

    private void put(final int slot, final String stage) {
        now = Hands.put(now, slot, new Work("test:p0", stage, Map.of()));
    }

    private void fill(final String pool, final double amount) {
        now = Hands.fill(now, pool, data.stations().get(STATION).station().pools().get(pool), Amount.of(amount)).after();
    }

    private void sees(final String reading, final double value) {
        now = now.seeing(Map.of(reading, Amount.of(value)));
    }

    private List<Turn> go(final long ticks, final boolean alone) {
        final Ran ran = engine.run(now, ticks, alone);
        now = ran.state();
        return ran.turns();
    }

    private List<Turn> go(final long ticks) {
        return go(ticks, false);
    }

    private String stage(final int slot) {
        return now.slots().get(slot).orElseThrow().stage();
    }

    private double dose(final int slot, final String dose) {
        return Amount.number(now.slots().get(slot).orElseThrow().dose(dose));
    }

    private double pool(final String name) {
        return Amount.number(now.pools().get(name));
    }

    /** Takes what a slot gives: the item's name, "piece", or "" where it stays. */
    private String lift(final int slot) {
        final Lifted<Yield<String>> lifted = Hands.lift(engine, now, slot);
        now = lifted.after();
        return switch (lifted) {
            case Lifted.Nothing<Yield<String>> n -> "";
            case Lifted.Piece<Yield<String>> p -> "piece";
            case Lifted.Thing<Yield<String>> t -> t.thing().item();
        };
    }

    // ---- the moth frame: many slots, one stock of leaves ------------------------------------------------------------------

    private static final String FRAME = """
            { "format": 1, "pools": { "leaves": { "holds": 96000 } } }""";
    private static final String MOTH = """
            {
              "format": 1, "at": ["test:station"], "takes": "moth_egg", "spoils_away": %s,
              "stages": [
                { "name": "egg", "doses": [{ "name": "age", "gains": 1, "right": { "min": 2400 } }], "goes": { "right": "worm" } },
                {
                  "name": "worm",
                  "doses": [
                    { "name": "food", "gains": 1, "eats": "leaves", "right": { "min": 6000 } },
                    { "name": "hunger", "gains": [{ "add": 1, "short_of": "leaves" }], "right": { "max": 4800 } }
                  ],
                  "goes": { "right": "cocoon", "too_much": "dead" },
                  "lift": { "too_little": "refused" }
                },
                { "name": "cocoon", "lift": { "right": { "item": "cocoon" } } },
                { "name": "dead", "lift": { "right": { "item": "string" } } }
              ]
            }""";

    private void frame(final boolean spoils, final double leaves) {
        station(16, FRAME, MOTH.formatted(spoils));
        for (int k = 0; k < 16; k++) put(k, "worm");
        fill("leaves", leaves);
    }

    @Test
    void aFullPoolFeedsAFullFrame() {
        frame(false, 96_000);
        assertEquals(List.of(), go(5999));
        assertEquals(16, go(1).stream().filter(t -> t.to().equals("cocoon")).count());
        assertEquals(0, pool("leaves"));
        assertEquals("cocoon", lift(7));
    }

    @Test
    void halfAPoolStarvesThemIfNobodyComes() {
        frame(true, 48_000);
        // 16 a tick: gone after 3000 ticks, and 4801 hungry ones are one too many
        go(7800, true);
        assertEquals("worm", stage(0));
        assertEquals(3000, dose(15, "food"));
        assertEquals(4800, dose(15, "hunger"));
        assertEquals(16, go(1, true).stream().filter(t -> t.to().equals("dead")).count());
    }

    /** Unless the file says otherwise, whoever comes back finds them with half their hunger to go. */
    @Test
    void whatNobodySeesDoesNotSpoil() {
        frame(false, 48_000);
        assertEquals(List.of(), go(100_000, true));
        assertEquals(2400, dose(3, "hunger"));
        fill("leaves", 48_000);
        assertEquals(List.of(), go(2999));
        assertEquals(16, go(1).size());
        assertEquals("cocoon", stage(3));
    }

    @Test
    void anEggIsAWormAndEatsFromTheNextTick() {
        station(1, FRAME, MOTH.formatted(false));
        fill("leaves", 10);
        now = Hands.put(now, 0, "test:p0", data.processes().get(ResourceLocation.parse("test:p0")).process());
        assertEquals(List.of(2400L), go(2405).stream().map(Turn::after).toList());
        assertEquals(5, dose(0, "food"));
        assertEquals(5, pool("leaves"));
        assertEquals("", lift(0));
    }

    // ---- a window ------------------------------------------------------------------------------------------------------------

    @Test
    void flaxRetsInAWindow() {
        station(1, "{ \"format\": 1 }", """
                { "format": 1, "at": ["test:station"], "takes": "flax", "stages": [
                  { "name": "wet", "doses": [{ "name": "time", "gains": 1, "right": { "min": 6000, "max": 12000 } }],
                    "goes": { "too_much": "rotten" }, "lift": { "too_little": "refused", "right": { "item": "fibre", "count": 2 } } },
                  { "name": "rotten", "lift": { "right": { "item": "muck" } } } ] }""");
        put(0, "wet");
        go(5999);
        assertEquals("", lift(0));
        go(6001);
        final State edge = now;
        assertEquals("fibre", lift(0));
        now = edge;
        go(1);
        assertEquals("muck", lift(0));
        // left alone it stops halfway through the window
        put(0, "wet");
        go(1_000_000, true);
        assertEquals(9000, dose(0, "time"));
    }

    // ---- days of sun and rain --------------------------------------------------------------------------------------------------

    private static final String STACK = """
            { "format": 1, "clock": "day", "readings": {
                "sun": { "is": { "type": "light" }, "only": "day" }, "rain": { "is": { "type": "rain" }, "away": 0 } } }""";
    private static final String TIMBER = """
            { "format": 1, "at": ["test:station"], "takes": "#test:timber", "spoils_away": true, "stages": [
              { "name": "green", "doses": [
                  { "name": "dryness", "gains": [{ "add": 1 }, { "add": -3, "when": { "rain": "any" } }], "right": { "min": 200000 } },
                  { "name": "strain", "gains": [{ "add": 1, "when": { "sun": { "min": 12 } } }, { "add": -1, "when": { "sun": { "max": 11 } } }], "right": { "max": 20000 } } ],
                "goes": { "right": "seasoned", "too_much": "split" } },
              { "name": "seasoned", "lift": { "right": { "item": "seasoned_timber" } } },
              { "name": "split", "lift": { "right": { "item": "stick" } } } ] }""";

    @Test
    void timberSplitsInTheSunAndSeasonsInTheShade() {
        station(8, STACK, TIMBER);
        put(0, "green");
        sees("sun", 15);
        // 13000 up by day and 11000 down by night: 8000 left after four days, and the fifth goes over 20000
        final List<Turn> split = go(300_000, true);
        assertEquals(List.of(new Turn(4 * 24_000 + 12_001, 0, "test:p0", "green", Fit.TOO_MUCH, "split")), split);

        now = State.empty(new At(0), 0, 8);
        put(0, "green");
        sees("sun", 3);
        assertEquals(List.of(200_000L), go(300_000, true).stream().map(Turn::after).toList());
        assertEquals("seasoned", stage(0));
    }

    @Test
    void rainWetsItAgainWhileSomebodyIsThere() {
        station(1, STACK, TIMBER);
        put(0, "green");
        go(5000);
        sees("rain", 1);
        go(1000);
        assertEquals(3000, dose(0, "dryness"));
        // the rain nobody sees counts for nothing
        go(1000, true);
        assertEquals(4000, dose(0, "dryness"));
    }

    // ---- heat, and what carries through the stages ------------------------------------------------------------------------------

    private static final String VESSEL = """
            { "format": 1, "pools": { "fuel": { "holds": 8000, "drains": 1 } },
              "levels": { "heat": { "starts": 20, "rises": 2, "falls": 0.5, "towards": [{ "to": 900, "when": { "fuel": "any" } }, { "to": 20 }] } } }""";

    @Test
    void theGreatWorkGoesColourByColourAndItsSootStays() {
        final String time = "{ \"name\": \"time\", \"gains\": [{ \"add\": 1, \"when\": { \"heat\": { \"min\": 600 } } }], \"right\": { \"min\": 1000 } }";
        final String soot = "{ \"name\": \"soot\", \"gains\": [{ \"add\": 0.25, \"when\": { \"heat\": { \"min\": 880 } } }], \"carries\": true }";
        station(1, VESSEL, """
                { "format": 1, "at": ["test:station"], "takes": "matter", "stages": [
                  { "name": "black", "doses": [%1$s, %2$s], "goes": { "right": "white" } },
                  { "name": "white", "doses": [%1$s, %2$s], "goes": { "right": "red" } },
                  { "name": "red", "doses": [%2$s], "lift": { "right": { "item": "stone" } } } ] }""".formatted(time, soot));
        put(0, "black");
        fill("fuel", 2000);
        // 600 degrees stand at the start of the 291st tick, 880 at the start of the 431st
        assertEquals(List.of(1290L), go(1290).stream().map(Turn::after).toList());
        assertEquals(860 * 0.25, dose(0, "soot"));
        assertEquals(0, dose(0, "time"));
        assertEquals(900, Amount.number(now.levels().get("heat")));
        // the fuel is out after 2000 ticks: half a degree a tick from there, so over 600 for 600 more
        assertEquals(List.of(1000L), go(2000).stream().map(Turn::after).toList());
        assertEquals("red", stage(0));
        assertEquals(900 - 0.5 * 1290, Amount.number(now.levels().get("heat")));
        assertEquals((2000 - 430 + 41) * 0.25, dose(0, "soot"));
    }

    @Test
    void ironTakenOutEarlyIsAPieceThatRemembers() {
        station(2, VESSEL, """
                { "format": 1, "at": ["test:station"], "takes": "iron", "stages": [
                  { "name": "soaking", "doses": [{ "name": "soak", "gains": [{ "add": 1, "when": { "heat": { "min": 700 } } }], "right": { "min": 4000 } }],
                    "lift": { "right": { "item": "blister_steel" } } } ] }""");
        put(0, "soaking");
        fill("fuel", 8000);
        go(1340);
        final Work piece = assertInstanceOf(Lifted.Piece.class, Hands.lift(engine, now, 0)).piece();
        assertEquals(1000 * Amount.ONE, piece.dose("soak"));
        assertEquals("piece", lift(0));
        now = Hands.put(now, 1, piece);
        go(3000);
        assertEquals("blister_steel", lift(1));
    }

    @Test
    void tooShortACoolingMakesItBrittle() {
        station(1, "{ \"format\": 1 }", """
                { "format": 1, "at": ["test:station"], "takes": "hot_glass", "stages": [
                  { "name": "cooling", "doses": [{ "name": "rest", "gains": 1, "right": { "min": 2000 } }],
                    "lift": { "too_little": { "item": "brittle_glass" }, "right": { "item": "glass" } } } ] }""");
        put(0, "cooling");
        go(1999);
        assertEquals("brittle_glass", lift(0));
        put(0, "cooling");
        go(2000);
        assertEquals("glass", lift(0));
    }

    // ---- what starts by itself, and starts again ---------------------------------------------------------------------------------

    @Test
    void saltGrowsByItselfAndAHandTakesALayer() {
        station(1, """
                { "format": 1, "clock": "day", "readings": { "sun": { "is": { "type": "light" }, "only": "day" } }, "pools": { "brine": { "holds": 20000 } } }""", """
                { "format": 1, "at": ["test:station"], "stages": [
                  { "name": "pan", "doses": [{ "name": "salt", "gains": [{ "add": 1, "when": { "sun": { "min": 10 } } }], "eats": "brine", "most": 15000 }] } ] }""");
        fill("brine", 20_000);
        sees("sun", 15);
        go(24_000);
        assertEquals(13_000, dose(0, "salt"));
        assertEquals("", lift(0));
        now = Hands.add(engine, now, 0, "salt", -1000 * Amount.ONE);
        go(24_000);
        // 3000 more fit, and what does not fit is not taken from the brine
        assertEquals(15_000, dose(0, "salt"));
        assertEquals(20_000 - 13_000 - 3000, pool("brine"));
    }

    @Test
    void aClamStartsItsNextPearlWhenThisOneIsTaken() {
        station(1, "{ \"format\": 1 }", """
                { "format": 1, "at": ["test:station"], "takes": "clam", "stages": [
                  { "name": "opening", "doses": [{ "name": "rest", "gains": 1, "right": { "min": 100 } }], "goes": { "right": "growing" } },
                  { "name": "growing", "doses": [{ "name": "nacre", "gains": 1, "right": { "min": 5000, "max": 9000 } }],
                    "lift": { "too_little": "refused", "right": { "item": "pearl", "then": "growing" }, "too_much": { "item": "baroque_pearl", "then": "growing" } } } ] }""");
        put(0, "opening");
        go(5100);
        assertEquals("pearl", lift(0));
        assertEquals("growing", stage(0));
        assertEquals(0, dose(0, "nacre"));
        go(9001);
        assertEquals("baroque_pearl", lift(0));
    }

    @Test
    void aCultureStarvesOnTooLittleAndBlightsOnTooMuch() {
        station(1, "{ \"format\": 1, \"pools\": { \"mash\": { \"holds\": 10000 } } }", """
                { "format": 1, "at": ["test:station"], "takes": "yeast", "stages": [
                  { "name": "alive", "doses": [
                      { "name": "growth", "gains": 1, "eats": "mash" },
                      { "name": "hunger", "gains": [{ "add": 1, "short_of": "mash" }, { "add": -1, "when": { "mash": { "min": 1 } } }], "right": { "max": 1000 } },
                      { "name": "blight", "gains": [{ "add": 1, "when": { "mash": { "min": 6000 } } }], "right": { "max": 500 } } ],
                    "goes": { "too_much": "spent" } },
                  { "name": "spent" } ] }""");
        put(0, "alive");
        fill("mash", 6500);
        // over 6000 for the first 501 ticks, which is one too many
        assertEquals(List.of(501L), go(600).stream().map(Turn::after).toList());

        now = State.empty(new At(0), 0, 1);
        put(0, "alive");
        fill("mash", 300);
        go(800);
        assertEquals(500, dose(0, "hunger"));
        fill("mash", 200);
        go(100);
        assertEquals(400, dose(0, "hunger"));
        // the mash lasts another 100, hunger falls to 300 in them, and then has 701 to go
        assertEquals(List.of(100 + 701L), go(1200).stream().map(Turn::after).toList());

        // what is less than a bite feeds nobody
        now = State.empty(new At(0), 0, 1);
        put(0, "alive");
        fill("mash", 300.5);
        assertEquals(List.of(300 + 1001L), go(1400).stream().map(Turn::after).toList());
    }
}
