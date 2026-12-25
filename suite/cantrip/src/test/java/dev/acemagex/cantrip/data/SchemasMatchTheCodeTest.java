package dev.acemagex.cantrip.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.api.EffectPiece;
import dev.acemagex.cantrip.api.PieceKind;
import dev.acemagex.cantrip.api.SpeciesBehaviour;
import dev.acemagex.cantrip.engine.Model;
import dev.acemagex.cantrip.engine.StatDef;
import dev.acemagex.cantrip.piece.Builtins;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * The JSON Schemas say what the code reads: every piece with its settings, their limits and what a pair may change, every
 * stat, every event and its reasons, every kind's keys. An editor (the visualizer's magic editor) draws its fields and its
 * errors from the schemas, so a piece changed in the code alone fails here.
 */
class SchemasMatchTheCodeTest {

    private static final Map<String, JsonObject> READ = new HashMap<>();
    private static final JsonObject PIECES = defs("pieces");

    private static JsonObject schema(final String name) {
        return READ.computeIfAbsent(name, n -> {
            try {
                return JsonParser.parseString(Files.readString(Path.of(System.getProperty("cantrip.schemas")).resolve(n + ".schema.json"), StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (final IOException e) {
                throw new AssertionError(e);
            }
        });
    }

    private static JsonObject defs(final String name) {
        return schema(name).getAsJsonObject("$defs");
    }

    private static Set<String> words(final JsonElement list) {
        return StreamSupport.stream(list.getAsJsonArray().spliterator(), false).map(JsonElement::getAsString).collect(Collectors.toCollection(TreeSet::new));
    }

    /** The words of {@code ^(cantrip:)?(a|b)$}. */
    private static Set<String> choices(final String pattern) {
        assertTrue(pattern.startsWith("^(cantrip:)?(") && pattern.endsWith(")$"), pattern);
        return new TreeSet<>(Arrays.asList(pattern.substring("^(cantrip:)?(".length(), pattern.length() - 2).split("\\|")));
    }

    private static <T> Set<String> sorted(final Iterable<T> all) {
        return StreamSupport.stream(all.spliterator(), false).map(String::valueOf).collect(Collectors.toCollection(TreeSet::new));
    }

    /** A schema's own words with every {@code $ref} followed, the nearest first. */
    private static JsonObject settled(final JsonObject at) {
        final JsonObject out = at.deepCopy();
        if (at.has("$ref")) {
            final String[] ref = at.get("$ref").getAsString().split("#", 2);
            JsonElement to = ref[0].isEmpty() ? schema("pieces") : schema(ref[0].replace(".schema.json", ""));
            for (final String step : ref[1].substring(1).split("/")) to = to.getAsJsonObject().get(step);
            settled(to.getAsJsonObject()).entrySet().forEach(e -> { if (!out.has(e.getKey())) out.add(e.getKey(), e.getValue()); });
        }
        return out;
    }

    // ---- pieces ----

    @Test
    void theSchemaHoldsEveryPieceAndNoOther() {
        for (final PieceKind kind : PieceKind.values()) {
            final Set<String> code = TestEnv.PIECES.entrySet().stream().filter(e -> e.getValue().kind() == kind).map(e -> e.getKey().toString()).collect(Collectors.toCollection(TreeSet::new));
            assertEquals(code, words(PIECES.getAsJsonObject(kind.name().toLowerCase(java.util.Locale.ROOT)).get("enum")), kind + " pieces");
        }
        final Set<String> pulses = new TreeSet<>();
        Builtins.NOT_IN_PULSES.forEach(id -> pulses.addAll(List.of(id.toString(), id.getPath())));
        assertEquals(pulses, words(PIECES.getAsJsonObject("pulseCall").getAsJsonObject("properties").getAsJsonObject("piece").getAsJsonObject("not").get("enum")), "what a pulse may not hold");
        final JsonArray own = PIECES.getAsJsonObject("own").getAsJsonArray("allOf");
        assertEquals(TestEnv.PIECES.size() + 1, own.size(), "one branch for each piece, and the one that knows them all");
        assertEquals(TestEnv.PIECES.size() * 2, own.get(0).getAsJsonObject().getAsJsonObject("then").getAsJsonObject("properties").getAsJsonObject("piece").getAsJsonArray("enum").size());
    }

    /** What a piece or a behaviour answers to these settings: nothing if it reads them. */
    private static Optional<String> refusal(final ResourceLocation piece, final JsonObject settings) {
        final EffectPiece<?> p = TestEnv.PIECES.get(piece);
        final DataResult<?> r = p != null ? p.read(settings, TestEnv.READ_ENV) : TestEnv.BEHAVIOURS.get(piece).read(settings, TestEnv.READ_ENV);
        return r.error().map(e -> e.message());
    }

    /** What the settings a piece cannot do without may be. */
    private static JsonObject least(final JsonObject def) {
        final JsonObject o = new JsonObject();
        if (def.has("required")) {
            for (final String key : words(def.get("required"))) {
                if (key.equals("outcome")) o.add(key, TestEnv.json("{\"type\":\"heddle:command\",\"command\":\"say hi\"}"));
                else o.addProperty(key, "cantrip:thing");
            }
        }
        return o;
    }

    private static JsonObject with(final JsonObject o, final String key, final JsonElement value) {
        final JsonObject out = o.deepCopy();
        out.add(key, value);
        return out;
    }

    @Test
    void eachPieceReadsWhatItsSchemaSays() {
        for (final Map.Entry<ResourceLocation, EffectPiece<?>> e : TestEnv.PIECES.entrySet()) {
            final ResourceLocation id = e.getKey();
            final EffectPiece<?> piece = e.getValue();
            final JsonObject def = PIECES.getAsJsonObject(id.getPath());
            final JsonObject properties = def.getAsJsonObject("properties");
            assertFalse(def.get("additionalProperties").getAsBoolean(), id + " is closed");

            final Set<String> settings = new TreeSet<>(properties.keySet());
            settings.remove("piece");
            for (final String list : piece.children()) assertTrue(settings.remove(list), id + " has the list " + list);
            assertEquals(read(id), settings, id + "'s settings");

            assertEquals(piece.openSettings().isEmpty() ? Set.of() : new TreeSet<>(piece.openSettings()), keysOf(id.getPath() + "_open"), "what a pair may change of " + id);
            assertEquals(piece.openChildren().isEmpty() ? Set.of() : new TreeSet<>(piece.openChildren()), keysOf(id.getPath() + "_adds"), "what a pair may add to " + id);

            final JsonObject least = least(def);
            assertEquals(Optional.empty(), refusal(id, least), id + " reads with what its schema requires");
            for (final String key : least.keySet()) {
                final JsonObject without = least.deepCopy();
                without.remove(key);
                assertTrue(refusal(id, without).isPresent(), id + " needs " + key);
            }
            for (final String key : settings) setting(id, key, settled(properties.getAsJsonObject(key)), least);
        }
    }

    /** The settings a piece or a behaviour names when it is given one it does not know. */
    private static Set<String> read(final ResourceLocation id) {
        final String unknown = refusal(id, TestEnv.json("{\"no_such_setting\":1}")).orElseThrow();
        final int from = unknown.indexOf(" reads ");
        assertTrue(from > 0, id + " says what it reads: " + unknown);
        final String reads = unknown.substring(from + " reads ".length(), unknown.lastIndexOf(')'));
        return reads.isEmpty() ? Set.of() : new TreeSet<>(Arrays.asList(reads.split(", ")));
    }

    @Test
    void eachBehaviourReadsWhatItsSchemaSays() {
        final JsonObject species = defs("species");
        final JsonObject any = species.getAsJsonObject("behaviour");
        final Set<String> common = any.getAsJsonObject("properties").keySet();
        final Set<String> own = TestEnv.BEHAVIOURS.keySet().stream().filter(id -> id.getNamespace().equals("cantrip")).map(ResourceLocation::toString).collect(Collectors.toCollection(TreeSet::new));
        final JsonArray branches = any.getAsJsonArray("allOf");
        for (final String key : List.of("behaviour", "behavior")) {
            assertEquals(own, words(branches.get(0).getAsJsonObject().getAsJsonObject("then").getAsJsonObject("properties").getAsJsonObject(key).get("enum")), key);
        }
        assertEquals(own.size() + 1, branches.size(), "one branch for each behaviour, and the one that knows them all");
        for (final Map.Entry<ResourceLocation, SpeciesBehaviour<?>> e : TestEnv.BEHAVIOURS.entrySet()) {
            final ResourceLocation id = e.getKey();
            if (!own.contains(id.toString())) continue;
            final JsonObject def = species.getAsJsonObject(id.getPath());
            assertFalse(def.get("additionalProperties").getAsBoolean(), id + " is closed");
            final JsonObject properties = def.getAsJsonObject("properties");
            final Set<String> settings = new TreeSet<>(properties.keySet());
            assertTrue(settings.removeAll(common) && settings.size() == properties.size() - common.size(), id + " takes the keys of every behaviour");
            assertEquals(read(id), settings, id + "'s settings");
            // How far a creature blinks at least goes up to how far at most, so that stands at its own limit.
            final JsonObject least = settings.contains("least") ? with(new JsonObject(), "range", properties.getAsJsonObject("range").get("maximum")) : new JsonObject();
            for (final String key : settings) setting(id, key, settled(properties.getAsJsonObject(key)), least);
        }
    }

    private static Set<String> keysOf(final String def) {
        return PIECES.has(def) ? new TreeSet<>(PIECES.getAsJsonObject(def).getAsJsonObject("properties").keySet()) : Set.of();
    }

    /** One setting at its limits, past them, and as something else. */
    private static void setting(final ResourceLocation id, final String key, final JsonObject s, final JsonObject least) {
        final String what = id + "." + key + " ";
        if (s.has("anyOf")) {
            for (final JsonElement form : s.getAsJsonArray("anyOf")) setting(id, key, settled(form.getAsJsonObject()), least);
        } else if (s.has("const")) {
            reads(true, id, what, key, s.get("const"), least);
            reads(false, id, what, key, new JsonPrimitive("no_such_word"), least);
        } else if (s.has("enum")) {
            for (final JsonElement word : s.getAsJsonArray("enum")) reads(true, id, what, key, word, least);
            reads(false, id, what, key, new JsonPrimitive("no_such_word"), least);
        } else if (s.has("type") && Set.of("integer", "number").contains(s.get("type").getAsString())) {
            final boolean whole = s.get("type").getAsString().equals("integer");
            final double min = s.get("minimum").getAsDouble();
            final double max = s.get("maximum").getAsDouble();
            final double step = whole ? 1 : 0.001;
            for (final double in : new double[] {min, max}) reads(true, id, what, key, new JsonPrimitive(in), least);
            for (final double out : new double[] {min - step, max + step}) reads(false, id, what, key, new JsonPrimitive(out), least);
            reads(!whole, id, what, key, new JsonPrimitive(min + 0.5), least);
            reads(false, id, what, key, new JsonPrimitive("1"), least);
        } else if (s.has("type") && s.get("type").getAsString().equals("boolean")) {
            reads(true, id, what, key, new JsonPrimitive(true), least);
            reads(false, id, what, key, new JsonPrimitive(1), least);
        } else if (s.has("type") && s.get("type").getAsString().equals("array")) {
            final JsonArray all = s.getAsJsonObject("items").getAsJsonArray("enum");
            reads(true, id, what, key, all, least);
            reads(false, id, what, key, new JsonArray(), least);
            final JsonArray twice = new JsonArray();
            twice.add(all.get(0));
            twice.add(all.get(0));
            reads(!s.get("uniqueItems").getAsBoolean(), id, what, key, twice, least);
        } else if (s.has("pattern") && s.get("pattern").getAsString().equals("^[a-z0-9_]{1,64}$")) {
            reads(true, id, what, key, new JsonPrimitive("a_word"), least);
            for (final String no : List.of("", "A Word", "a_mod:a_word", "w".repeat(65))) reads(false, id, what, key, new JsonPrimitive(no), least);
        } else if (s.has("pattern")) {
            reads(true, id, what, key, new JsonPrimitive("a_mod:a_thing"), least);
            reads(true, id, what, key, new JsonPrimitive("a_thing"), least);
            reads(false, id, what, key, new JsonPrimitive("A Thing"), least);
        } else {
            assertEquals("outcome", key, what + "has a form this test does not know");
        }
    }

    private static void reads(final boolean yes, final ResourceLocation id, final String what, final String key, final JsonElement value, final JsonObject least) {
        final Optional<String> no = refusal(id, with(least, key, value));
        assertEquals(yes, no.isEmpty(), what + value + ": the schema says " + (yes ? "it reads" : "it is refused") + ", and the piece " + no.map(m -> "refuses it: " + m).orElse("reads it"));
    }

    // ---- stats, events, keys ----

    @Test
    void theSchemaHoldsEveryStatWithItsRoundingAndFloor() {
        final JsonObject stats = PIECES.getAsJsonObject("stats").getAsJsonObject("properties");
        assertEquals(sorted(StatDef.all().keySet()), new TreeSet<>(stats.keySet()));
        for (final StatDef stat : StatDef.all().values()) {
            final JsonObject s = stats.getAsJsonObject(stat.id().toString());
            assertEquals(stat.whole() ? "integer" : "number", s.get("type").getAsString(), stat.id() + " is whole");
            assertEquals(Optional.ofNullable(stat.floor()).map(f -> f.doubleValue()), Optional.ofNullable(s.get("minimum")).map(JsonElement::getAsDouble), stat.id() + "'s floor");
        }
        final Set<String> bare = StatDef.all().keySet().stream().map(ResourceLocation::getPath).collect(Collectors.toCollection(TreeSet::new));
        assertEquals(bare, choices(defs("common").getAsJsonObject("statId").get("pattern").getAsString()));
    }

    @Test
    void theSchemaHoldsEveryEventAndItsReasons() {
        final JsonObject on = defs("common").getAsJsonObject("trigger").getAsJsonObject("properties").getAsJsonObject("on");
        assertEquals(lower(Model.EventKind.values()), choices(on.get("pattern").getAsString()));
        final Map<String, Set<String>> said = new HashMap<>();
        for (final JsonElement rule : defs("common").getAsJsonObject("reasons").getAsJsonArray("allOf")) {
            final JsonObject match = rule.getAsJsonObject().getAsJsonObject("then").getAsJsonObject("properties").getAsJsonObject("match");
            final JsonObject events = rule.getAsJsonObject().getAsJsonObject("if").getAsJsonObject("properties").getAsJsonObject("on");
            if (match.has("not")) {
                assertEquals(DataReader.REASONS.size() * 2, events.getAsJsonObject("not").getAsJsonArray("enum").size(), "every other event has no reason");
                continue;
            }
            for (final String event : words(events.get("enum"))) if (!event.contains(":")) said.put(event, words(match.getAsJsonObject("properties").getAsJsonObject("reason").get("enum")));
        }
        final Map<String, Set<String>> code = new HashMap<>();
        DataReader.REASONS.forEach((k, v) -> code.put(k.name().toLowerCase(java.util.Locale.ROOT), new TreeSet<>(v)));
        assertEquals(code, said);
    }

    private static Set<String> lower(final Enum<?>[] values) {
        return Arrays.stream(values).map(v -> v.name().toLowerCase(java.util.Locale.ROOT)).collect(Collectors.toCollection(TreeSet::new));
    }

    @Test
    void eachKindsSchemaHasTheKeysItsReaderKnows() {
        for (final String kind : DataReader.KINDS) {
            final Set<String> said = new TreeSet<>(schema(kind).getAsJsonObject("properties").keySet());
            for (final String key : DataReader.KEYS.get(kind)) if (key.contains("our")) assertTrue(said.remove(key.replace("our", "or")), kind + " takes the other spelling of " + key + " too");
            assertEquals(new TreeSet<>(DataReader.KEYS.get(kind)), said, kind);
        }
        assertEquals(new TreeSet<>(DataReader.KINDS), new TreeSet<>(DataReader.KEYS.keySet()));
    }
}
