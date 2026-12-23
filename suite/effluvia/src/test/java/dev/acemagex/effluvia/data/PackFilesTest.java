package dev.acemagex.effluvia.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.effluvia.engine.Gas;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The pack's own files, as tools/effluvia-export.js wrote them, against the tables the live script ran with when the traces
 * were recorded. Both are read here by separate code, so a field lost on the way shows. The recording holds the gases, the
 * reactions and the bleach entries; the other kinds are only counted here, and the exporter's --check holds their values.
 */
class PackFilesTest {

    private static DefinitionReader.Loaded loaded;
    private static JsonObject tables;
    /** The pack's namespace and its colon, as the files give it. */
    private static String prefix;

    @BeforeAll
    static void read() throws IOException {
        tables = json(Path.of(System.getProperty("effluvia.traces"), "tables.json")).getAsJsonObject();
        final String folder = System.getProperty("effluvia.pack");
        assertNotNull(folder, "the pack's gas files are missing: no folder in minecraft/kubejs/data holds an effluvia folder. A copy of suite/ needs minecraft/kubejs/data beside it");
        final Path pack = Path.of(folder);
        prefix = pack.getParent().getFileName() + ":";
        final Map<String, Map<String, JsonElement>> files = new HashMap<>();
        try (Stream<Path> all = Files.walk(pack)) {
            for (final Path p : all.filter(f -> f.toString().endsWith(".json")).toList()) {
                final String name = p.getFileName().toString();
                files.computeIfAbsent(p.getParent().getFileName().toString(), k -> new HashMap<>())
                        .put(prefix + name.substring(0, name.length() - ".json".length()), json(p));
            }
        }
        loaded = DefinitionReader.read(files, Map.of(), AnyNames.INSTANCE);
    }

    private static JsonElement json(final Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p));
    }

    @Test
    void everyFileIsGood() {
        assertEquals(Map.of(), loaded.refused());
        assertEquals(List.of(), loaded.warnings());
        final Definitions d = loaded.definitions();
        assertEquals(17, d.gases().size());
        assertEquals(40, d.reactions().size());
        assertEquals(2, d.intakes().size());
        assertEquals(1, d.masks().size());
        assertEquals(1, d.detectors().size());
        assertEquals(5, d.bleaches().size());
    }

    @Test
    void gasesAreTheScripts() {
        for (final JsonElement e : tables.getAsJsonArray("gases")) {
            final JsonObject t = e.getAsJsonObject();
            final String id = prefix + t.get("key").getAsString();
            final GasFile g = loaded.definitions().gases().get(loaded.definitions().gasIndex(id));
            final Gas m = g.motion();
            assertEquals(id + "_cloud", g.cloud());
            assertEquals(id, g.fluid());
            assertEquals(effects(t), g.effects(), id);
            assertEquals(t.get("density").getAsInt(), m.density(), id);
            assertEquals(t.get("interval").getAsInt(), m.interval(), id);
            assertEquals(t.get("density").getAsInt() < 0, m.rising(), id);
            assertEquals(m.rising() ? Gas.DRIFT_RISING : Gas.DRIFT_SINKING, m.drift(), id);
            assertEquals(m.rising() ? Gas.WORLD_TOP : Gas.NO_CEILING, m.ceiling(), id);
            assertEquals(t.has("ceilings") ? t.getAsJsonObject("ceilings").size() : 0, m.ceilings().size(), id);
            m.ceilings().forEach((dim, y) -> assertEquals(t.getAsJsonObject("ceilings").get(dim).getAsInt(), y, id));
            final JsonObject settles = t.getAsJsonObject("settles");
            assertEquals(settles == null ? 0 : settles.get("after").getAsInt(), m.settleAfter(), id);
            assertEquals(settles == null ? null : settles.getAsJsonObject("into").get("fluid").getAsString(), g.settlesInto(), id);
        }
    }

    private static List<GasFile.Effect> effects(final JsonObject gas) {
        final List<GasFile.Effect> out = new ArrayList<>();
        if (gas.has("effects")) {
            for (final JsonElement e : gas.getAsJsonArray("effects")) {
                final JsonObject t = e.getAsJsonObject();
                out.add(t.has("damage") ? new GasFile.Damage(t.get("damage").getAsString(), t.get("amount").getAsDouble(), (int) number(t, "every", 10))
                        : new GasFile.Potion(t.get("id").getAsString(), t.get("seconds").getAsInt(), (int) number(t, "amplifier", 0)));
            }
        }
        return out;
    }

    @Test
    void reactionsAreTheScripts() {
        final JsonArray script = tables.getAsJsonArray("reactions");
        for (int i = 0; i < script.size(); i++) {
            final JsonObject t = script.get(i).getAsJsonObject();
            final Reaction r = loaded.definitions().reactions().get(i);
            final String id = t.get("id").getAsString();
            assertEquals(prefix + id, r.id(), "rule " + i + " in the order they are tried");
            assertEquals(prefix + t.get("gas").getAsString(), r.gas(), id);
            assertEquals(number(t, "minLayers", 1), r.minLayers(), id);
            assertEquals(number(t, "chance", 1), r.chance(), id);
            assertEquals("all".equals(t.get("consume").getAsString()) ? Reaction.ALL : t.get("consume").getAsInt(), r.consume(), id);
            assertEquals(number(t, "consumeOther", 0), r.consumeOther(), id);
            assertEquals(t.has("skipUltraWarm") && t.get("skipUltraWarm").getAsBoolean(), r.skipUltrawarm(), id);
            assertEquals(t.has("bleach") ? t.getAsJsonObject("bleach").get("radius").getAsInt() : 0, r.bleachRadius(), id);
            assertEquals(null, r.vibration(), id);
            partners(t.get("with"), r, id);
            result(t.getAsJsonObject("result"), r.result(), id);
            burst(t.getAsJsonObject("effect"), r.burst(), id);
        }
    }

    private static double number(final JsonObject t, final String key, final double otherwise) {
        return t.has(key) ? t.get(key).getAsDouble() : otherwise;
    }

    private static void partners(final JsonElement with, final Reaction r, final String id) {
        final List<Reaction.Partner> expected = new ArrayList<>();
        final List<String> when = new ArrayList<>();
        for (final JsonElement e : with.isJsonArray() ? with.getAsJsonArray() : List.of(with)) {
            final JsonObject p = e.getAsJsonObject();
            final Map<String, String> state = new HashMap<>();
            if (p.has("state")) {
                p.getAsJsonObject("state").entrySet().forEach(s -> state.put(s.getKey(), s.getValue().getAsString()));
            }
            if (p.has("condition")) {
                when.add(p.get("condition").getAsString());
            } else if (p.has("gas")) {
                expected.add(new Reaction.OfGas(prefix + p.get("gas").getAsString()));
            } else if (p.has("block")) {
                expected.add(new Reaction.OfBlock(p.get("block").getAsString(), state, p.has("growing")));
            } else {
                expected.add(new Reaction.OfFluid(p.get("fluid").getAsString(), p.has("source")));
            }
        }
        assertEquals(expected, r.with(), id);
        assertEquals(when.stream().sorted().toList(), r.when().stream().map(Condition::key).sorted().toList(), id);
    }

    private static void result(final JsonObject t, final Reaction.Result r, final String id) {
        if (t == null) {
            assertEquals(null, r, id);
            return;
        }
        final boolean atPartner = t.has("at") && "partner".equals(t.get("at").getAsString());
        final Reaction.Result expected;
        if (t.has("gas")) {
            final boolean same = !t.has("layers") || "same".equals(t.get("layers").getAsString());
            expected = new Reaction.MakeGas(prefix + t.get("gas").getAsString(), same ? 0 : t.get("layers").getAsInt(), number(t, "ratio", 0), atPartner, t.has("whenFull"));
        } else if (t.has("block")) {
            expected = new Reaction.PutBlock(t.get("block").getAsString(), atPartner);
        } else if (t.has("fluid")) {
            expected = new Reaction.PutFluid(t.get("fluid").getAsString(), atPartner);
        } else if (t.has("tick")) {
            expected = new Reaction.Tick(t.get("tick").getAsInt());
        } else {
            final Map<String, String> state = new HashMap<>();
            t.getAsJsonObject("state").entrySet().forEach(s -> state.put(s.getKey(), s.getValue().getAsString()));
            expected = new Reaction.SetState(state);
        }
        assertEquals(expected, r, id);
    }

    private static void burst(final JsonObject t, final Reaction.Burst b, final String id) {
        if (t == null) {
            assertEquals(null, b, id);
        } else if (t.has("particle")) {
            assertEquals(new Reaction.Particles(t.get("particle").getAsString(), t.get("count").getAsInt()), b, id);
        } else {
            assertEquals(new Reaction.Explosion(t.get("powerPerLayer").getAsDouble(), t.get("maxPower").getAsDouble(), t.get("fire").getAsBoolean(),
                    "tnt".equals(t.get("mode").getAsString())), b, id);
        }
    }

    @Test
    void bleachesAreTheScripts() {
        final JsonArray script = tables.getAsJsonArray("bleach");
        assertFalse(script.isEmpty());
        for (int i = 0; i < script.size(); i++) {
            final JsonObject t = script.get(i).getAsJsonObject();
            final Definitions.Bleach b = loaded.definitions().bleaches().get(i);
            assertEquals(t.get("from").getAsString(), b.from());
            assertEquals(t.get("to").getAsString(), b.to());
            assertEquals(t.has("except") ? t.getAsJsonArray("except").size() : 0, b.except().size(), b.from());
            b.except().forEach(x -> assertTrue(t.getAsJsonArray("except").toString().contains(x), x));
        }
    }

    /** Takes every name for a real one. */
    enum AnyNames implements GameNames {
        INSTANCE;

        @Override
        public boolean has(final Kind kind, final String id) {
            return true;
        }

        @Override
        public boolean stands(final String fluid) {
            return true;
        }

        @Override
        public boolean air(final String block) {
            return false;
        }

        @Override
        public boolean hasState(final String block, final String property, final String value) {
            return true;
        }

        @Override
        public Cloud cloud(final String block) {
            final JsonObject gas = tables.getAsJsonArray("gases").asList().stream().map(JsonElement::getAsJsonObject)
                    .filter(g -> block.equals(prefix + g.get("key").getAsString() + "_cloud")).findFirst().orElseThrow();
            return gas.get("dir").getAsInt() > 0 ? Cloud.RISING : Cloud.SINKING;
        }
    }
}
