package dev.acemagex.anneal.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.acemagex.anneal.Shipped;
import dev.acemagex.anneal.data.Definitions.Files;
import dev.acemagex.anneal.data.Definitions.Loaded;
import dev.acemagex.anneal.rules.Metal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Anneal's files: what loads, and that a mistake is refused by name with a reason a maker can act on. */
class DefinitionsTest {

    private static final ResourceLocation IRON = ResourceLocation.parse("anneal:iron");
    private static final ResourceLocation BLADE = ResourceLocation.parse("anneal:plain_blade");
    private static final ResourceLocation LUMP = ResourceLocation.parse("anneal:raw_lump");
    private static final ResourceLocation CHARCOAL = ResourceLocation.parse("anneal:charcoal");
    private static final ResourceLocation HEARTH = ResourceLocation.parse("anneal:forge_hearth");
    private static final ResourceLocation BOG = ResourceLocation.parse("anneal:bog_iron");

    /** What a stack of an item holds, where it is not 64. */
    private static final Map<String, Integer> STACKS = Map.of("anneal:plain_blade", 1, "minecraft:ender_pearl", 16);

    private final List<String> log = new ArrayList<>();

    private Loaded<String, JsonElement> read(final Files files) {
        log.clear();
        return Definitions.read(files, Codec.STRING, item -> STACKS.getOrDefault(item, 64), json -> json.isJsonObject() ? DataResult.success(json) : DataResult.error(() -> "an outcome is an object"), DefinitionsTest::holds, log::add);
    }

    /** Stands in for the game's own conditions: "yes", "no", or one it cannot read. */
    private static boolean holds(final JsonObject json) {
        final JsonElement c = json.get(Definitions.CONDITIONS);
        if (c.isJsonArray()) return true;
        if (c.getAsString().equals("odd")) throw new IllegalStateException("no such condition");
        return c.getAsString().equals("yes");
    }

    private static Files with(final Consumer<JsonObject> metal, final Consumer<JsonObject> work, final Consumer<JsonObject> fire) {
        final Files f = Shipped.files();
        metal.accept(f.metals().get(IRON).getAsJsonObject());
        work.accept(f.works().get(BLADE).getAsJsonObject());
        fire.accept(f.fires().get(HEARTH).getAsJsonObject());
        return f;
    }

    private static Consumer<JsonObject> same() {
        return o -> { };
    }

    private static Consumer<JsonObject> put(final String key, final String json) {
        return o -> o.add(key, JsonParser.parseString(json));
    }

    /** One fault, one file refused, one line that names the file and says why. */
    private void refused(final Files files, final String file, final String... why) {
        final Loaded<String, JsonElement> l = read(files);
        final List<String> lines = log.stream().filter(s -> s.startsWith("Anneal: " + file + " refused: ")).toList();
        assertEquals(1, lines.size(), "one line for " + file + ": " + log);
        assertEquals(log.size(), l.refused());
        for (final String part : why) assertTrue(lines.getFirst().contains(part), "\"" + part + "\" in: " + lines.getFirst());
    }

    private void metal(final Consumer<JsonObject> change, final String... why) {
        refused(with(change, same(), same()), "metal file anneal:iron", why);
    }

    private void work(final Consumer<JsonObject> change, final String... why) {
        refused(with(same(), change, same()), "work file anneal:plain_blade", why);
    }

    private void fire(final Consumer<JsonObject> change, final String... why) {
        refused(with(same(), same(), change), "fire file anneal:forge_hearth", why);
    }

    private static Consumer<JsonObject> band(final int i, final String key, final String json) {
        return o -> o.getAsJsonArray("bands").get(i).getAsJsonObject().add(key, JsonParser.parseString(json));
    }

    @Test
    void theShippedFilesLoad() {
        final Loaded<String, JsonElement> l = read(Shipped.files());
        assertEquals(List.of(), log);
        assertEquals(1, l.definitions().metals().size());
        assertEquals(2, l.definitions().works().size());
        assertEquals(1, l.definitions().fires().size());
        assertEquals(2, l.definitions().baths().size());
        assertEquals(1, l.definitions().bloomeries().size());
        assertEquals(1, l.definitions().charges().size());
        assertEquals(2, l.definitions().fuels().size());
        assertEquals("sequence", l.finishes().get(BLADE).getAsJsonObject().get("type").getAsString());
        assertTrue(!l.finishes().get(BLADE).getAsJsonObject().has(Definitions.CONDITIONS), "the outcome is read without them");
        assertEquals(BLADE, l.definitions().ofBlank("anneal:blade_blank").orElseThrow());
        assertTrue(l.definitions().ofBlank("minecraft:stick").isEmpty());
    }

    /** What the furnace gives is hammered clean first, and is a blade's blank then. */
    @Test
    void aRawLumpGoesOnAsABlade() {
        final Definitions<String> d = Shipped.definitions();
        final WorkFile<String> lump = d.works().get(d.ofBlank(d.charges().get(BOG).result().item()).orElseThrow());
        assertEquals(BLADE, d.next(lump).orElseThrow());
        assertTrue(d.next(d.works().get(BLADE)).isEmpty(), "a blade is finished");
        // a work that is quenched is finished by its temper, whatever that makes
        final Files f = Shipped.files();
        put("quench", "{ \"soft\": 0.3, \"warp\": 0.3 }").accept(f.works().get(LUMP).getAsJsonObject());
        final Definitions<String> hard = read(f).definitions();
        assertEquals(List.of(), log);
        assertTrue(hard.next(hard.works().get(LUMP)).isEmpty());
    }

    private void lump(final Consumer<JsonObject> lump, final Consumer<JsonObject> blade, final String file, final String... why) {
        final Files f = Shipped.files();
        lump.accept(f.works().get(LUMP).getAsJsonObject());
        blade.accept(f.works().get(BLADE).getAsJsonObject());
        refused(f, "work file " + file, why);
    }

    @Test
    void aWorkThatCouldNotGoOnIsRefused() {
        lump(put("result", "{ \"item\": \"anneal:blade_blank\", \"count\": 2 }"), same(), "anneal:raw_lump", "result: anneal:blade_blank is the blank of anneal:plain_blade, so one piece makes one, not 2");
        // round and round: the first of the two is refused, and the other is a work with an end then
        final Consumer<JsonObject> back = put("result", "{ \"item\": \"anneal:raw_lump\" }");
        lump(same(), back.andThen(o -> o.remove("quench")), "anneal:plain_blade", "result: anneal:raw_lump is the blank of anneal:raw_lump, and that leads back here, so it would never be finished");
        lump(back, same(), "anneal:raw_lump", "leads back here");
        final Files f = Shipped.files();
        final Map<ResourceLocation, JsonElement> metals = new TreeMap<>(f.metals());
        metals.put(ResourceLocation.parse("anneal:bronze"), f.metals().get(IRON).deepCopy());
        put("metal", "\"anneal:bronze\"").accept(f.works().get(LUMP).getAsJsonObject());
        refused(new Files(metals, f.works(), f.fires(), f.baths(), f.bloomeries(), f.charges(), f.fuels(), List.of()), "work file anneal:raw_lump",
                "result: anneal:blade_blank is the blank of anneal:plain_blade, which is made of another metal");
    }

    private void fuel(final String key, final String json, final String... why) {
        final Files f = Shipped.files();
        put(key, json).accept(f.fuels().get(CHARCOAL).getAsJsonObject());
        refused(f, "fuel file anneal:charcoal", why);
    }

    @Test
    void aBadFuelIsRefused() {
        fuel("drift", "-1", "-1.0 is not from 0 to 5000");
        fuel("burns", "1600", "unknown key \"burns\"", "the keys are drift, fuel");
        fuel("format", "2", "format");
        final Files twice = Shipped.files();
        put("fuel", "\"minecraft:coal\"").accept(twice.fuels().get(CHARCOAL).getAsJsonObject());
        refused(twice, "fuel file anneal:coal", "fuel: minecraft:coal is the fuel of anneal:charcoal already");
    }

    @Test
    void whatAClientIsSentIsWhatTheServerHas() {
        final Definitions<String> d = Shipped.definitions();
        assertEquals(d, Shipped.sent(d));
    }

    @Test
    void aBadMetalIsRefused() {
        metal(put("format", "2"), "format");
        metal(o -> o.remove("format"), "format");
        metal(put("colour_of_money", "1"), "unknown key \"colour_of_money\"", "the keys are air, bands, best, blend");
        metal(o -> o.remove("bands"), "bands");
        metal(put("bands", "[]"));
        metal(band(1, "colour", "\"red\""), "\"red\" is not a colour (write \"#RRGGBB\")");
        metal(band(1, "name", "\"Dark Red\""), "\"Dark Red\" is not a name");
        metal(band(1, "name", "\"black\""), "\"black\" is there twice");
        metal(band(2, "from", "500"), "\"cherry\" starts at 500.0, not above \"dark_red\" at 600.0", "coldest first");
        metal(band(3, "glow", "2"), "not from 0 to 1");
        metal(put("blend", "60"), "blend: 60.0", "\"cherry\"");
        metal(put("air", "{ \"degrees\": 20, \"slow\": 0 }"), "0.0 is not from 1 to 72000");
        metal(put("air", "{ \"degrees\": 900, \"slow\": 600 }"), "air: at 900.0 degrees the metal is \"orange\"");
        metal(o -> o.getAsJsonArray("bands").forEach(b -> b.getAsJsonObject().addProperty("works", false)), "none has \"works\": true");
        metal(put("best", "{ \"poor\": 0.9, \"pure\": 0.6 }"), "best: poor: 0.9 is above pure: 0.6");
        metal(put("best", "{ \"poor\": 0.6 }"), "pure");
        metal(put("best", "{ \"poor\": 0.6, \"pure\": 1.2 }"), "not from 0 to 1");
        metal(band(4, "burns", "true").andThen(band(5, "burns", "false")), "\"white\" is hotter than a band that burns");
    }

    @Test
    void aMetalThatSaysNoBestHoldsNoSmithBack() {
        final Loaded<String, JsonElement> l = read(with(o -> o.remove("best"), same(), same()));
        assertEquals(List.of(), log);
        assertEquals(1, l.definitions().metals().get(IRON).best().at(0));
    }

    private static Consumer<JsonObject> temper(final String json) {
        return put("temper", "{ " + json + " }");
    }

    @Test
    void aBadTemperIsRefused() {
        metal(o -> o.remove("temper"), "temper: missing");
        metal(band(2, "hardens", "false"), "temper: no band has \"hardens\": true");
        metal(temper("\"colours\": [], \"gone\": 320"));
        metal(temper("\"colours\": [ { \"name\": \"straw\", \"from\": 200, \"colour\": \"#E8C860\" } ]"), "gone");
        metal(temper("\"colours\": [ { \"name\": \"straw\", \"from\": 200, \"colour\": \"#E8C860\" } ], \"gone\": 200"), "gone: 200.0 is not above the last colour at 200.0");
        metal(temper("\"colours\": [ { \"name\": \"straw\", \"from\": 200, \"colour\": \"#E8C860\" } ], \"gone\": 781"), "gone: 781.0 is above 780.0", "it must be soft by then");
        metal(temper("\"colours\": [ { \"name\": \"straw\", \"from\": 20, \"colour\": \"#E8C860\" } ], \"gone\": 320"), "\"straw\" starts at 20.0, not above 20.0");
        metal(temper("\"colours\": [ { \"name\": \"straw\", \"from\": 200, \"colour\": \"#E8C860\" }, { \"name\": \"straw\", \"from\": 230, \"colour\": \"#E8C860\" } ], \"gone\": 320"), "\"straw\" is there twice");
        metal(band(4, "hardens", "true"), "\"yellow\" hardens and a duller band between it and \"cherry\" does not");
        metal(band(3, "hardens", "true").andThen(band(4, "hardens", "true")).andThen(band(5, "hardens", "true")), "\"white\" burns, so it cannot be the colour to quench from");
        metal(put("air", "{ \"degrees\": 790, \"slow\": 600 }"), "air: at 790.0 degrees the metal would harden with no heat at all");
    }

    @Test
    void aTemperInTheOtherSpellingIsTheSame() {
        final Files f = with(o -> {
            final JsonObject temper = o.getAsJsonObject("temper");
            temper.getAsJsonArray("colours").forEach(c -> c.getAsJsonObject().add("color", c.getAsJsonObject().remove("colour")));
            temper.add("colors", temper.remove("colours"));
        }, same(), same());
        assertEquals(Shipped.definitions(), read(f).definitions());
        assertEquals(List.of(), log);
    }

    private void bath(final String key, final String json, final String... why) {
        final Files f = Shipped.files();
        put(key, json).accept(f.baths().get(ResourceLocation.parse("anneal:oil")).getAsJsonObject());
        refused(f, "bath file anneal:oil", why);
    }

    @Test
    void aBadBathIsRefused() {
        bath("fluid", "\"oil\"", "\"oil\" is not a fluid (write \"namespace:path\", or \"#namespace:path\" for a tag)");
        bath("fluid", "\"#Bad:oil\"", "is not a fluid");
        final Files twice = Shipped.files();
        put("fluid", "\"#minecraft:water\"").accept(twice.baths().get(ResourceLocation.parse("anneal:oil")).getAsJsonObject());
        refused(twice, "bath file anneal:water", "fluid: #minecraft:water is the bath anneal:oil already");
        bath("hardness", "0", "0.0 is not from 0.01 to 1");
        bath("forgives", "-1");
        bath("cost", "10", "unknown key \"cost\"");
    }

    private void bloomery(final String key, final String json, final String... why) {
        final Files f = Shipped.files();
        put(key, json).accept(f.bloomeries().get(ResourceLocation.parse("anneal:bloomery")).getAsJsonObject());
        refused(f, "bloomery file anneal:bloomery", why);
    }

    @Test
    void aBadBloomeryIsRefused() {
        bloomery("fuel", "0", "0.0 is not from 0.001 to 100");
        bloomery("fade", "0", "0.0 is not from 1 to 72000");
        bloomery("layers", "0", "0.0 is not from 1 to 16");
        bloomery("layers", "2.5", "2.5 is not a whole number");
        bloomery("ore", "4", "unknown key \"ore\"");
        bloomery("steady", "\"hot\"");
        bloomery("drift", "-5", "-5.0 is not from 0 to 5000");
    }

    private void charge(final String key, final String json, final String... why) {
        final Files f = Shipped.files();
        put(key, json).accept(f.charges().get(BOG).getAsJsonObject());
        refused(f, "charge file anneal:bog_iron", why);
    }

    @Test
    void aBadChargeIsRefused() {
        charge("metal", "\"anneal:gold\"", "metal: no metal file anneal:gold has loaded");
        charge("forms", "0", "0.0 is not from 1 to 72000");
        charge("count", "65", "65.0 is not from 1 to 64");
        charge("burn", "{ \"limit\": 60, \"warn\": 60 }", "warn: 60 is not below the limit of 60");
        charge("result", "{ \"item\": \"anneal:blade_blank\", \"count\": 0 }");
        charge("fuel", "3", "unknown key \"fuel\"");
        // a metal that never burns, or burns in its second colour: no colour to hold the flame at
        refused(with(band(5, "burns", "false"), same(), same()), "charge file anneal:bog_iron", "metal: anneal:iron has no colour between its coldest and one that \"burns\"");
    }

    /** A layer goes in with one click, out of one stack. */
    @Test
    void aLayerIsNoMoreThanAStackOfItsOre() {
        final Files f = Shipped.files();
        final JsonObject charge = f.charges().get(BOG).getAsJsonObject();
        put("ore", "\"anneal:plain_blade\"").andThen(put("count", "1")).accept(charge);
        assertEquals(1, read(f).definitions().charges().size(), log.toString());
        put("count", "2").accept(charge);
        refused(f, "charge file anneal:bog_iron", "count: 2 of anneal:plain_blade, but a stack of it holds 1");
        put("ore", "\"minecraft:ender_pearl\"").andThen(put("count", "16")).accept(charge);
        assertEquals(1, read(f).definitions().charges().size(), log.toString());
        put("count", "17").accept(charge);
        refused(f, "charge file anneal:bog_iron", "count: 17 of minecraft:ender_pearl, but a stack of it holds 16");
        put("ore", "\"#anneal:blades\"").accept(charge);
        assertEquals(1, read(f).definitions().charges().size(), "what a tag holds is not known yet: " + log);
    }

    @Test
    void oneOreIsOneCharge() {
        final Files f = Shipped.files();
        final Map<ResourceLocation, JsonElement> charges = new TreeMap<>(f.charges());
        charges.put(ResourceLocation.parse("anneal:second"), f.charges().get(BOG).deepCopy());
        refused(new Files(f.metals(), f.works(), f.fires(), f.baths(), f.bloomeries(), charges, f.fuels(), List.of()), "charge file anneal:second", "ore: minecraft:raw_iron is the ore of anneal:bog_iron already");
    }

    @Test
    void anOreMayBeATag() {
        final Files f = Shipped.files();
        put("ore", "\"#c:raw_materials/iron\"").accept(f.charges().get(BOG).getAsJsonObject());
        final Definitions<String> d = read(f).definitions();
        assertEquals(List.of(), log);
        assertEquals(ResourceLocation.parse("c:raw_materials/iron"), d.charges().get(BOG).ore().is().left().orElseThrow());
        assertEquals(d, Shipped.sent(d));
    }

    @Test
    void aMetalMayHaveBandsColderThanTheAir() {
        final Metal metal = read(with(band(0, "from", "-100").andThen(band(1, "from", "0")), same(), same())).definitions().metals().get(IRON);
        assertEquals(List.of(), log);
        assertEquals("dark_red", metal.band(metal.air()).name());
        assertTrue(metal.cold(metal.air()), "as cold as the air, it has no colour of heat");
        assertTrue(metal.cold(-50), "nor in a colder band");
        assertTrue(!metal.cold(780), "cherry");
    }

    @Test
    void aBadFireIsRefused() {
        fire(put("beside", "{ \"steady\": 900 }"), "soak");
        fire(put("beside", "{ \"steady\": 900, \"soak\": 0 }"), "0.0 is not from 1 to 72000");
        fire(put("burns", "\"coal\""), "unknown key \"burns\"");
        fire(put("fuel", "\"coal\""), "Not a number");
        fire(put("fuel", "0"), "0.0 is not from 0.001 to 100");
        fire(o -> o.remove("steady"), "steady");
        fire(put("soak", "0"), "0.0 is not from 1 to 72000");
        fire(put("stroke", "-1"));
        fire(put("stroke", "1.5"), "1.5 is not a whole number");
    }

    @Test
    void aBadWorkIsRefused() {
        work(put("metal", "\"anneal:gold\""), "metal: no metal file anneal:gold has loaded");
        work(put("blows", "0"));
        work(put("blows", "18.9"), "18.9 is not a whole number");
        work(put("burn", "{ \"limit\": 100, \"warn\": 100 }"), "warn: 100 is not below the limit of 100");
        work(put("crack", "{ \"limit\": 1, \"warn\": 1 }"), "1.0 is not from 2 to 1000");
        work(put("crack", "{ \"limit\": 4, \"warn\": 3, \"spares\": 1 }"), "unknown key \"spares\"");
        work(put("result", "{ \"item\": \"anneal:plain_blade\", \"count\": 65 }"));
        work(put("result", "{ \"item\": \"anneal:plain_blade\", \"count\": 3 }"), "result: 3 of anneal:plain_blade", "a stack of it holds 1");
        work(put("finish", "3"), "finish: an outcome is an object");
        work(o -> o.remove("forging"), "forging");
        work(put("quench", "{ \"soft\": 0.3 }"), "warp");
        work(put("quench", "{ \"soft\": 2, \"warp\": 0 }"), "2.0 is not from 0 to 1");
    }

    @Test
    void aFileThatIsNoJsonIsCountedToo() {
        final Files f = Shipped.files();
        refused(new Files(f.metals(), f.works(), f.fires(), f.baths(), f.bloomeries(), f.charges(), f.fuels(), List.of("Anneal: work file anneal:torn refused: it could not be read")), "work file anneal:torn", "could not be read");
    }

    @Test
    void aMetalThatIsRefusedTakesItsWorksAndChargesWithIt() {
        final Loaded<String, JsonElement> l = read(with(put("blend", "60"), same(), same()));
        assertEquals(4, l.refused());
        assertTrue(l.definitions().works().isEmpty() && l.finishes().isEmpty() && l.definitions().charges().isEmpty());
        assertEquals(1, l.definitions().fires().size(), "the rest still load");
    }

    @Test
    void aWorkIsQuenchedOnlyWhenItsMetalHardens() {
        final Consumer<JsonObject> soft = band(2, "hardens", "false").andThen(o -> o.remove("temper"));
        refused(with(soft, same(), same()), "work file anneal:plain_blade", "quench: no band of the metal anneal:iron has \"hardens\": true");
        read(with(soft, o -> o.remove("quench"), same()));
        assertEquals(List.of(), log, "without one it is only forged");
    }

    @Test
    void aFireThatDoesNotSayWhereAHardPieceLiesTempersAsTheShippedOneDoes() {
        final Loaded<String, JsonElement> l = read(with(same(), same(), o -> o.remove("beside")));
        assertEquals(List.of(), log);
        assertEquals(Shipped.definitions().fires(), l.definitions().fires());
    }

    @Test
    void aFileWhoseConditionsDoNotHoldIsPassedOver() {
        Loaded<String, JsonElement> l = read(with(same(), put(Definitions.CONDITIONS, "\"no\""), same()));
        assertEquals(List.of(), log, "in silence");
        assertEquals(java.util.Set.of(LUMP), l.definitions().works().keySet());
        l = read(with(put(Definitions.CONDITIONS, "\"yes\""), same(), same()));
        assertEquals(List.of(), log);
        assertEquals(1, l.definitions().metals().size());
        fire(put(Definitions.CONDITIONS, "\"odd\""), "neoforge:conditions: no such condition");
    }

    @Test
    void aFinishThatNeedsAModNotThereIsLeftOffAndTheWorkLoads() {
        final Loaded<String, JsonElement> l = read(with(same(), o -> o.getAsJsonObject("finish").addProperty(Definitions.CONDITIONS, "no"), same()));
        assertEquals(List.of(), log);
        assertEquals(2, l.definitions().works().size());
        assertTrue(l.finishes().isEmpty());
    }

    private static final ResourceLocation SECOND = ResourceLocation.parse("anneal:second");
    private static final Consumer<JsonObject> ITS_OWN = put("pattern", "\"minecraft:bone\"");

    /** The shipped files and a second work of the blade's blank, changed so from the blade's. */
    private static Files second(final Consumer<JsonObject> change) {
        final Files f = Shipped.files();
        final Map<ResourceLocation, JsonElement> works = new TreeMap<>(f.works());
        works.put(SECOND, f.works().get(BLADE).deepCopy());
        change.accept(works.get(SECOND).getAsJsonObject());
        final Map<ResourceLocation, JsonElement> metals = new TreeMap<>(f.metals());
        metals.put(ResourceLocation.parse("anneal:bronze"), f.metals().get(IRON).deepCopy());
        return new Files(metals, works, f.fires(), f.baths(), f.bloomeries(), f.charges(), f.fuels(), List.of());
    }

    @Test
    void worksShareABlankOnlyWhereAPatternTellsThemApart() {
        final String already = "blank: anneal:blade_blank is the blank of anneal:plain_blade already, and ";
        refused(second(same()), "work file anneal:second", "pattern: anneal:blade_pattern is the pattern of anneal:plain_blade already");
        refused(second(o -> o.remove("pattern")), "work file anneal:second", already + "works share one only where each names its \"pattern\"");
        refused(second(ITS_OWN.andThen(put("metal", "\"anneal:bronze\""))), "work file anneal:second", already + "that one is made of another metal");
        refused(second(ITS_OWN.andThen(o -> o.getAsJsonObject("burn").addProperty("warn", 50))), "work file anneal:second", already + "that one has another \"burn\" limit");
        refused(second(ITS_OWN.andThen(o -> o.getAsJsonObject("crack").addProperty("limit", 5))), "work file anneal:second", already + "that one has another \"crack\" limit");
    }

    @Test
    void thePatternPicksAmongTheWorksOfABlank() {
        final Definitions<String> d = read(second(ITS_OWN.andThen(put("blows", "7")))).definitions();
        assertEquals(List.of(), log);
        final String blank = "anneal:blade_blank";
        assertEquals(List.of(BLADE, SECOND), d.allOfBlank(blank));
        assertEquals(BLADE, d.ofBlank(blank).orElseThrow(), "the first stands in");
        assertEquals(SECOND, d.chosen(blank, Optional.of("minecraft:bone")).orElseThrow());
        assertEquals(BLADE, d.chosen(blank, Optional.of("anneal:blade_pattern")).orElseThrow());
        assertTrue(d.chosen(blank, Optional.empty()).isEmpty(), "with none there is nothing to go by");
        assertTrue(d.chosen(blank, Optional.of("minecraft:stick")).isEmpty(), "nor with something else");
        assertTrue(d.open(d.works().get(SECOND), 0));
        assertTrue(!d.open(d.works().get(SECOND), 1), "once begun it is what it is");
        assertTrue(d.isPattern("minecraft:bone") && !d.isPattern(blank));
        assertEquals(d, Shipped.sent(d), "a client picks alike");
    }

    @Test
    void theOnlyWorkOfABlankAsksForNoPattern() {
        final Definitions<String> d = Shipped.definitions();
        assertEquals(BLADE, d.chosen("anneal:blade_blank", Optional.empty()).orElseThrow());
        assertTrue(!d.forks("anneal:blade_blank") && !d.open(d.works().get(BLADE), 0));
    }

    /** The blade has an end, the second work makes a lump again: the lump could be hammered for ever. */
    @Test
    void everyBranchIsFollowedBack() {
        refused(second(ITS_OWN.andThen(put("result", "{ \"item\": \"anneal:raw_lump\" }")).andThen(o -> o.remove("quench"))), "work file anneal:raw_lump", "leads back here");
    }

    @Test
    void eitherSpellingIsTakenAndBothAreRefused() {
        final Files f = with(o -> o.getAsJsonArray("bands").forEach(b -> {
            final JsonObject band = b.getAsJsonObject();
            band.add("color", band.remove("colour"));
        }), same(), same());
        assertEquals(Shipped.definitions(), read(f).definitions());
        assertEquals(List.of(), log);
        metal(band(1, "color", "\"#000000\""), "\"colour\" is given in both spellings");
    }
}
