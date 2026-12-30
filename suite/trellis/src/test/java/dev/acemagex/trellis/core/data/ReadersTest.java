package dev.acemagex.trellis.core.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.trellis.FakeHost;
import dev.acemagex.trellis.TestData;
import dev.acemagex.trellis.core.rules.Defs.Settings;
import dev.acemagex.trellis.core.rules.GardenData;
import dev.acemagex.trellis.core.rules.GardenSession;
import dev.acemagex.trellis.core.rules.Kinds.Mechanic;
import dev.acemagex.trellis.core.rules.Tile;
import dev.acemagex.trellis.core.rules.TileState.Top;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The six kinds' readers and the load checks (docs/data-formats.md). */
class ReadersTest {

    private static boolean any(final List<String> lines, final String part) {
        return lines.stream().anyMatch(l -> l.contains(part));
    }

    @Test
    void theStartingDataLoadsCleanAndWhole() {
        final TrellisReaders.Loaded l = TestData.loaded();
        assertEquals(List.of(), l.refused());
        assertEquals(List.of(), l.warnings());
        final GardenData d = l.data();
        assertEquals(17, d.species().size());
        assertEquals(7, d.pairs().all().size());
        assertEquals(4, d.pests().size());
        assertEquals(3, d.weeds().size());
        assertEquals(11, d.tiers().size());
        assertEquals(45, d.species(TestData.id("dewcap")).orElseThrow().wilt());
        assertEquals(30, d.species(TestData.id("emberpod")).orElseThrow().wilt());
        assertEquals(EnumSet.of(Mechanic.OBSTACLES, Mechanic.SMALL_ROCKS, Mechanic.RINGS, Mechanic.MEDIUM_ROCKS, Mechanic.SHORT_GRASS,
                Mechanic.TROWEL, Mechanic.SPARES), d.mechanicsAt(5));
        assertEquals(EnumSet.of(Mechanic.OBSTACLES), d.mechanicsAt(1));
        assertTrue(d.tier(7).orElseThrow().pests().containsKey(TestData.id("swarmlet")), "the Swarmlet from tier 7 (F2)");
    }

    @Test
    void settingsDefaultToTheContractsStartingValues() {
        final Settings s = TrellisReaders.settings(JsonParser.parseString("{\"format\":1}"));
        assertEquals(Settings.DEFAULT.startMana(), s.startMana());
        assertEquals(10, s.startMana());
        assertEquals(List.of(3, 4, 3), List.of(s.cap(0), s.cap(1), s.cap(2)));
        assertEquals(15, s.refill());
        assertEquals(196, s.weedTilesCap());
        final Settings t = TrellisReaders.settings(JsonParser.parseString("{\"format\":1,\"charges\":{\"scythe\":{\"cap\":5}},\"prices\":{\"spare\":6}}"));
        assertEquals(5, t.cap(2));
        assertEquals(6, t.prices().spare());
        assertEquals(8, t.prices().summon());
    }

    @Test
    void unknownKeysAndBadValuesAreRefused() {
        final TrellisReaders.Files f = TestData.files();
        f.species().get(TestData.id("dewcap")).getAsJsonObject().addProperty("colour", "blue");
        f.species().get(TestData.id("hushmoss")).getAsJsonObject().addProperty("magical", "always");
        f.weeds().get(TestData.id("creepvine")).getAsJsonObject().addProperty("health", 5);
        final TrellisReaders.Loaded l = TrellisReaders.read(f);
        assertTrue(any(l.refused(), "species trellis_test:dewcap: unknown key \"colour\""), l.refused().toString());
        assertTrue(any(l.refused(), "species trellis_test:hushmoss: unknown key \"magical\""), l.refused().toString());
        assertTrue(any(l.refused(), "weed trellis_test:creepvine: health must be 1 to 4"), l.refused().toString());
        assertTrue(any(l.refused(), "tier trellis_test:tier5: weeds names trellis_test:creepvine, which is no weed type"), l.refused().toString());
    }

    @Test
    void aSpeciesKeepsWhatItsPlantsLeave() {
        final TrellisReaders.Files f = TestData.files();
        f.species().get(TestData.id("dewcap")).getAsJsonObject().addProperty("produce", "mypack:cap");
        f.species().get(TestData.id("hushmoss")).getAsJsonObject().addProperty("produce", "mypack:gone");
        final TrellisReaders.Loaded l = TrellisReaders.read(f, "mypack:cap"::equals);
        assertEquals("mypack:cap", l.data().species(TestData.id("dewcap")).orElseThrow().produce());
        assertEquals("", l.data().species(TestData.id("glimmerbean")).orElseThrow().produce(), "none named, none left");
        assertEquals("", l.data().species(TestData.id("hushmoss")).orElseThrow().produce(), "the plant is kept, what it leaves is not");
        assertEquals(List.of("species trellis_test:hushmoss: its produce mypack:gone is no item: its plants leave seeds alone"), l.warnings());
        assertEquals(List.of(), l.refused());

        f.species().get(TestData.id("dewcap")).getAsJsonObject().addProperty("produce", "cap");
        assertTrue(any(TrellisReaders.read(f).refused(), "species trellis_test:dewcap: produce must be an item's ID with its namespace"));
    }

    @Test
    void pairsAreCheckedAgainstTheSpecies() {
        final TrellisReaders.Files f = TestData.files();
        final JsonArray pairs = f.pairs().get(TestData.id("starting")).getAsJsonObject().getAsJsonArray("pairs");
        pairs.add(pair("dewcap", "nettle", "moonbell"));
        pairs.add(pair("glimmerbean", "dewcap", "fernwhistle"));
        pairs.add(pair("dewcap", "dewcap", "moonbell"));
        pairs.add(pair("ashblossom", "glimmerbean", "dewcap"));
        final TrellisReaders.Loaded l = TrellisReaders.read(f);
        assertTrue(any(l.refused(), "is no species"), l.refused().toString());
        assertTrue(any(l.refused(), "is listed twice"), l.refused().toString());
        assertTrue(any(l.refused(), "both parents are"), l.refused().toString());
        assertTrue(any(l.warnings(), "trellis_test:dewcap is tier 1, below its higher parent's 9"), l.warnings().toString());
        assertEquals("trellis_test:moonbell", l.data().pairs().child(TestData.id("glimmerbean"), TestData.id("dewcap")).orElseThrow(),
                "the first listing kept");
    }

    @Test
    void tiersWarnOfAGapAndOfARoundNothingReaches() {
        final TrellisReaders.Files f = TestData.files();
        f.tiers().remove(TestData.id("tier4"));
        f.tiers().get(TestData.id("tier8")).getAsJsonObject().addProperty("rounds", 4);
        final TrellisReaders.Loaded l = TrellisReaders.read(f);
        assertTrue(any(l.warnings(), "tier 4 has no file"), l.warnings().toString());
        assertTrue(any(l.warnings(), "tier 8: no four species of its tier or lower reach its 4 round(s)"), l.warnings().toString());
        f.tiers().get(TestData.id("tier3")).getAsJsonObject().remove("pest_cap");
        assertTrue(any(TrellisReaders.read(f).refused(), "pests with no pest_interval or pest_cap"));
    }

    @Test
    void theRoundIsAskedOfFourSpeciesWithOneOfTheTiersOwn() {
        // tier 11's round of three is reached by Glimmerbean, Brindlewort, Ashblossom and Starglass: no warning (above)
        // a tier none of whose own species can lead a set that reaches its round warns, though five or more could
        final TrellisReaders.Files f = TestData.files();
        f.species().get(TestData.id("starglass")).getAsJsonObject().addProperty("tier", 10);
        f.species().get(TestData.id("faerune")).getAsJsonObject().addProperty("tier", 10);
        final TrellisReaders.Loaded l = TrellisReaders.read(f);
        assertTrue(any(l.warnings(), "tier 11: no species of its own"), l.warnings().toString());
        // tier 9 asked for three rounds: the species up to tier 9 together reach Faerune (Wyrdrose from Glimmerbean,
        // Brindlewort and Ashblossom; Starglass from Dewcap, Glimmerbean, Thimbleroot and Hushmoss), as a pooled check
        // would find; no four of them do
        final TrellisReaders.Files g = TestData.files();
        g.tiers().get(TestData.id("tier9")).getAsJsonObject().addProperty("rounds", 3);
        final List<String> w = TrellisReaders.read(g).warnings();
        assertTrue(any(w, "tier 9: no four species of its tier or lower reach its 3 round(s)"), w.toString());
        assertTrue(dev.acemagex.trellis.core.rules.BeginCheck.bestRound(TestData.ids("ashblossom", "glimmerbean", "brindlewort", "dewcap",
                "thimbleroot", "hushmoss"), TrellisReaders.read(g).data()) >= 3, "the control: six of them do");
    }

    @Test
    void aMalformedFileIsRefusedAndTheRestLoads() {
        final TrellisReaders.Files f = TestData.files();
        f.pairs().put(TestData.id("broken"), JsonParser.parseString("{\"format\":1,\"pairs\":\"dewcap\"}"));
        f.tiers().get(TestData.id("tier2")).getAsJsonObject().addProperty("introduces", "rings");
        f.species().put(TestData.id("bad"), JsonParser.parseString("[1, 2]"));
        // Gson's own exception, not the reader's: parents that are objects, not IDs
        f.pairs().put(TestData.id("odd"), JsonParser.parseString("{\"format\":1,\"pairs\":[{\"parents\":[{},{}],\"child\":\"trellis_test:moonbell\"}]}"));
        final TrellisReaders.Loaded l = TrellisReaders.read(f);
        assertTrue(any(l.refused(), "pairs trellis_test:broken: pairs must be a list"), l.refused().toString());
        assertTrue(any(l.refused(), "tier trellis_test:tier2: introduces must be a list"), l.refused().toString());
        assertTrue(any(l.refused(), "species trellis_test:bad: not an object"), l.refused().toString());
        assertTrue(any(l.refused(), "pairs trellis_test:odd: "), l.refused().toString());
        // a format that is no number is refused by its name, and so is one that only looks like the right one
        for (final String format : List.of("\"one\"", "\"1\"", "[1]", "{}", "null", "true")) {
            final TrellisReaders.Files h = TestData.files();
            h.pairs().put(TestData.id("wordy"), JsonParser.parseString("{\"format\":" + format + ",\"pairs\":[]}"));
            final TrellisReaders.Loaded w = TrellisReaders.read(h);
            assertTrue(any(w.refused(), "pairs trellis_test:wordy: format must be 1"), format + ": " + w.refused());
            assertEquals(7, w.data().pairs().all().size());
        }
        final TrellisReaders.Files i = TestData.files();
        i.tiers().get(TestData.id("tier2")).getAsJsonObject().add("introduces", JsonParser.parseString("[{}]"));
        assertTrue(any(TrellisReaders.read(i).refused(), "tier trellis_test:tier2: introduces must list words"));
        // a good pair before a malformed one: the whole file is left out, the good pair included
        final TrellisReaders.Files g = TestData.files();
        g.pairs().put(TestData.id("mixed"), JsonParser.parseString("{\"format\":1,\"pairs\":["
                + "{\"parents\":[\"trellis_test:dewcap\",\"trellis_test:thimbleroot\"],\"child\":\"trellis_test:moonbell\"},"
                + "{\"parents\":\"trellis_test:hushmoss\",\"child\":\"trellis_test:moonbell\"}]}"));
        final TrellisReaders.Loaded m = TrellisReaders.read(g);
        assertTrue(any(m.refused(), "pairs trellis_test:mixed: parents must be a list"), m.refused().toString());
        assertTrue(m.data().pairs().child(TestData.id("dewcap"), TestData.id("thimbleroot")).isEmpty(), "the good pair before it is left out too");
        assertEquals(7, m.data().pairs().all().size());
        assertEquals(7, l.data().pairs().all().size(), "the good pairs file still loads");
        assertEquals(10, l.data().tiers().size());
    }

    @Test
    void aMixsWeightsAreWholeNumbersAndTheirSumIsOneToo() {
        final TrellisReaders.Files f = TestData.files();
        final JsonObject tier = f.tiers().get(TestData.id("tier5")).getAsJsonObject();
        for (final String kind : List.of("weeds", "pests")) {
            final String a = TestData.id(kind.equals("weeds") ? "creepvine" : "nibbler");
            final String b = TestData.id(kind.equals("weeds") ? "thornrush" : "mothling");
            // together past the largest int: such a tier was read without a word, and its gardens broke as they drew one
            tier.add(kind, mix(a, 2_000_000_000, b, 2_000_000_000));
            assertTrue(any(TrellisReaders.read(f).refused(), "tier trellis_test:tier5: " + kind + ": " + a + " must be 1 to 1000000"), kind);
            tier.add(kind, mix(a, 1.9, b, 1));
            assertTrue(any(TrellisReaders.read(f).refused(), "tier trellis_test:tier5: " + kind + ": " + a + " must be a whole number"), kind);
            final JsonObject wordy = mix(a, 1, b, 1);
            wordy.addProperty(a, "often");
            tier.add(kind, wordy);
            assertTrue(any(TrellisReaders.read(f).refused(), "tier trellis_test:tier5: " + kind + ": " + a + " must be a number"), kind);
            tier.add(kind, mix(a, 0, b, 1));
            assertTrue(any(TrellisReaders.read(f).refused(), "tier trellis_test:tier5: " + kind + ": " + a + " must be 1 to 1000000"), kind);
            // the control: the heaviest a mix may hold is read, and its garden draws from it
            tier.add(kind, mix(a, 1_000_000, b, 1_000_000));
            tier.addProperty("pest_interval", 30);
            tier.addProperty("pest_cap", 8);
            final TrellisReaders.Loaded l = TrellisReaders.read(f);
            assertEquals(List.of(), l.refused());
            final GardenSession s = GardenSession.begin(TestData.ids("saltreed", "dewcap", "glimmerbean", "thimbleroot"), 12, 12, 42, l.data(), new FakeHost()).session();
            for (int k = 0; k < 60 * GardenSession.TPS; k++) s.tick();
        }
    }

    private static JsonObject mix(final String a, final double first, final String b, final double second) {
        final JsonObject o = new JsonObject();
        o.addProperty(a, first);
        o.addProperty(b, second);
        return o;
    }

    @Test
    void numbersTheRulesCannotCountInTicksAreRefused() {
        // arrivals are counted off one by one: an interval of nearly nothing, or a rush without end, held the server's tick for good
        for (final String key : List.of("weed_interval", "pest_interval", "timer")) refusedAt("tier", "tier5", key, 1e-300, " must be at least 0.05");
        refusedAt("tier", "tier5", "defence_multiplier", 101, " above 100");
        // a step under a tick is none: a plant was ripe while its tile showed a seedling for good
        for (final String key : List.of("growth", "water", "wilt", "fertility")) refusedAt("species", "dewcap", key, 0.02, " must be at least 0.05");
        refusedAt("weed", "creepvine", "fertility", 0.02, " must be at least 0.05");
        for (final String key : List.of("refill", "eat_seconds")) refusedAt("settings", "settings", key, 0.02, " must be at least 0.05");
        // and past what a tick count holds, it turned around: a plant that takes for ever was ripe at once, a spent charge back at once
        final String most = " must be at most 1000000";
        for (final double huge : new double[] { 1_000_001, 2e17, 1e300 }) {
            for (final String key : List.of("weed_interval", "pest_interval", "timer")) refusedAt("tier", "tier5", key, huge, most);
            for (final String key : List.of("growth", "water", "wilt", "fertility", "hardiness")) refusedAt("species", "dewcap", key, huge, most);
            refusedAt("weed", "creepvine", "fertility", huge, most);
            refusedAt("pest", "nibbler", "strength", huge, most);
            for (final String key : List.of("refill", "eat_seconds", "water_boost")) refusedAt("settings", "settings", key, huge, most);
        }
        refusedAt("weed", "creepvine", "format", 1.7, "");
        // tier 1 has neither weeds nor pests: what is written for them is looked at all the same
        for (final String key : List.of("weed_interval", "pest_interval")) {
            refusedAt("tier", "tier1", key, 1e300, most);
            refusedAt("tier", "tier1", key, 0.02, " must be at least 0.05");
        }
        refusedAt("tier", "tier1", "pest_cap", 9999, " must be 1 to 64");
        // the control: the least growth is read, and is a step
        final TrellisReaders.Files f = TestData.files();
        f.species().get(TestData.id("dewcap")).getAsJsonObject().addProperty("growth", 0.05);
        final TrellisReaders.Loaded l = TrellisReaders.read(f);
        assertEquals(List.of(), l.refused());
        final GardenSession s = GardenSession.begin(TestData.ids("saltreed", "dewcap", "glimmerbean", "thimbleroot"), 12, 12, 42, l.data(), new FakeHost()).session();
        s.testPutPlant(new Tile(5, 5), TestData.id("dewcap"));
        for (int k = 0; k < 3; k++) s.tick();
        assertEquals(3, assertInstanceOf(Top.Plant.class, s.tile(new Tile(5, 5)).top()).stage(), "three steps of a tick each");
    }

    private static void refusedAt(final String kind, final String file, final String key, final double value, final String why) {
        final TrellisReaders.Files f = TestData.files();
        final var files = switch (kind) {
            case "tier" -> f.tiers();
            case "species" -> f.species();
            case "weed" -> f.weeds();
            case "pest" -> f.pests();
            default -> f.settings();
        };
        files.get(TestData.id(file)).getAsJsonObject().addProperty(key, value);
        final List<String> refused = TrellisReaders.read(f).refused();
        assertTrue(any(refused, kind + " trellis_test:" + file + ": " + key + why), key + " " + value + ": " + refused);
    }

    @Test
    void aTiersBoardOverridesTheSettingsKeyByKey() {
        final TrellisReaders.Files f = TestData.files();
        final JsonObject board = new JsonObject();
        board.addProperty("obstacles", 0.1);
        f.tiers().get(TestData.id("tier1")).getAsJsonObject().add("board", board);
        final GardenData d = TrellisReaders.read(f).data();
        assertEquals(0.1, d.tier(1).orElseThrow().board().obstacles());
        assertEquals(0.08, d.tier(1).orElseThrow().board().smallRocks());
        assertEquals(0.04, d.tier(2).orElseThrow().board().obstacles());
    }

    private static JsonObject pair(final String a, final String b, final String c) {
        final JsonObject o = new JsonObject();
        final JsonArray p = new JsonArray();
        p.add(TestData.id(a));
        p.add(TestData.id(b));
        o.add("parents", p);
        o.addProperty("child", TestData.id(c));
        return o;
    }

    @Test
    void theDefenceMultiplierReadsInEitherSpellingAndNotInBoth() {
        final TrellisReaders.Files f = TestData.files();
        final JsonObject tier = f.tiers().get(TestData.id("tier5")).getAsJsonObject();
        tier.remove("defence_multiplier");
        tier.addProperty("defense_multiplier", 7);
        final TrellisReaders.Loaded l = TrellisReaders.read(f);
        assertEquals(List.of(), l.refused());
        assertEquals(7, l.data().tier(5).orElseThrow().defenceMultiplier());
        tier.addProperty("defense_multiplier", 0.5);
        assertTrue(any(TrellisReaders.read(f).refused(), "tier trellis_test:tier5: defense_multiplier below 1"));
        tier.addProperty("defence_multiplier", 7);
        assertTrue(any(TrellisReaders.read(f).refused(), "tier trellis_test:tier5: \"defence_multiplier\" and \"defense_multiplier\" are two spellings of one key"));
    }
}
