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
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Anneal's files: what loads, and that a mistake is refused by name with a reason a maker can act on. */
class DefinitionsTest {

    private static final ResourceLocation IRON = ResourceLocation.parse("anneal:iron");
    private static final ResourceLocation BLADE = ResourceLocation.parse("anneal:plain_blade");
    private static final ResourceLocation HEARTH = ResourceLocation.parse("anneal:forge_hearth");

    private final List<String> log = new ArrayList<>();

    private Loaded<String, JsonElement> read(final Files files) {
        log.clear();
        return Definitions.read(files, Codec.STRING, item -> item.equals("anneal:plain_blade") ? 1 : 64, json -> json.isJsonObject() ? DataResult.success(json) : DataResult.error(() -> "an outcome is an object"), DefinitionsTest::holds, log::add);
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
        assertEquals(1, l.definitions().works().size());
        assertEquals(1, l.definitions().fires().size());
        assertEquals("qualia:set_quale_from_score", l.finishes().get(BLADE).getAsJsonObject().get("type").getAsString());
        assertTrue(!l.finishes().get(BLADE).getAsJsonObject().has(Definitions.CONDITIONS), "the outcome is read without them");
        assertEquals(BLADE, l.definitions().ofBlank("anneal:blade_blank").orElseThrow());
        assertTrue(l.definitions().ofBlank("minecraft:stick").isEmpty());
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
        metal(put("colour_of_money", "1"), "unknown key \"colour_of_money\"", "the keys are air, bands, blend");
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
        metal(band(4, "burns", "true").andThen(band(5, "burns", "false")), "\"white\" is hotter than a band that burns");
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
        fire(put("fuel", "\"coal\""), "unknown key \"fuel\"");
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
    }

    @Test
    void aFileThatIsNoJsonIsCountedToo() {
        final Files f = Shipped.files();
        refused(new Files(f.metals(), f.works(), f.fires(), List.of("Anneal: work file anneal:torn refused: it could not be read")), "work file anneal:torn", "could not be read");
    }

    @Test
    void aMetalThatIsRefusedTakesItsWorksWithIt() {
        final Loaded<String, JsonElement> l = read(with(put("blend", "60"), same(), same()));
        assertEquals(2, l.refused());
        assertTrue(l.definitions().works().isEmpty() && l.finishes().isEmpty());
        assertEquals(1, l.definitions().fires().size(), "the rest still load");
    }

    @Test
    void aFileWhoseConditionsDoNotHoldIsPassedOver() {
        Loaded<String, JsonElement> l = read(with(same(), put(Definitions.CONDITIONS, "\"no\""), same()));
        assertEquals(List.of(), log, "in silence");
        assertTrue(l.definitions().works().isEmpty());
        l = read(with(put(Definitions.CONDITIONS, "\"yes\""), same(), same()));
        assertEquals(List.of(), log);
        assertEquals(1, l.definitions().metals().size());
        fire(put(Definitions.CONDITIONS, "\"odd\""), "neoforge:conditions: no such condition");
    }

    @Test
    void aFinishThatNeedsAModNotThereIsLeftOffAndTheWorkLoads() {
        final Loaded<String, JsonElement> l = read(with(same(), o -> o.getAsJsonObject("finish").addProperty(Definitions.CONDITIONS, "no"), same()));
        assertEquals(List.of(), log);
        assertEquals(1, l.definitions().works().size());
        assertTrue(l.finishes().isEmpty());
    }

    @Test
    void oneBlankIsOneWork() {
        final Files f = Shipped.files();
        final Map<ResourceLocation, JsonElement> works = new TreeMap<>(f.works());
        works.put(ResourceLocation.parse("anneal:second"), f.works().get(BLADE).deepCopy());
        refused(new Files(f.metals(), works, f.fires(), List.of()), "work file anneal:second", "blank: anneal:blade_blank is the blank of anneal:plain_blade already");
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
