package dev.acemagex.cantrip.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.data.DataReader;
import dev.acemagex.cantrip.data.Definitions;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * The visualizer's magic editor shows what a staff put together from chosen parts comes to. {@code editor/staves.json}
 * holds what it said of every spell with every glyph over the slice's frames and woods, and of some parts with numbers
 * that do not come out even; the pipeline must come to the same spells ({@code node visualizer/src/magic-editor/record.ts}
 * writes the file).
 */
class EditorStavesTest {

    private static final Map<ResolvedSpell.Design, String> STATES = Map.of(ResolvedSpell.Design.NO_GLYPH, "no_glyph", ResolvedSpell.Design.DESIGNED, "designed",
            ResolvedSpell.Design.NOTHING_DESIGNED, "sleeping");

    private static JsonObject recorded() {
        try (InputStream in = Objects.requireNonNull(EditorStavesTest.class.getResourceAsStream("/editor/staves.json"))) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (final IOException e) {
            throw new AssertionError(e);
        }
    }

    private static Optional<ResourceLocation> id(final JsonObject from, final String key) {
        return Optional.ofNullable(from.get(key)).map(e -> ResourceLocation.parse(e.getAsString()));
    }

    private static JsonArray ids(final List<ResourceLocation> all) {
        final JsonArray out = new JsonArray();
        all.forEach(x -> out.add(x.toString()));
        return out;
    }

    /** A tree as the editor records one: each piece, its settings as written, its lists that hold something. */
    private static JsonObject tree(final Model.PieceCall call) {
        final JsonObject out = new JsonObject();
        out.addProperty("piece", call.piece().toString());
        final JsonObject settings = call.settings().deepCopy();
        settings.remove("piece");
        final JsonObject lists = new JsonObject();
        for (final Map.Entry<String, List<Model.PieceCall>> e : new TreeMap<>(call.children()).entrySet()) {
            settings.remove(e.getKey());
            final JsonArray list = new JsonArray();
            e.getValue().forEach(c -> list.add(tree(c)));
            lists.add(e.getKey(), list);
        }
        out.add("settings", settings);
        out.add("lists", lists);
        return out;
    }

    private static JsonObject face(final ResolvedSpell r) {
        final JsonObject out = new JsonObject();
        out.addProperty("state", STATES.get(r.design()));
        out.add("tags", ids(r.tags()));
        out.add("damage_types", ids(r.damageTypes()));
        final JsonObject stats = new JsonObject();
        for (final Map.Entry<ResourceLocation, BigDecimal> e : r.stats().entrySet()) stats.addProperty(e.getKey().toString(), e.getValue().doubleValue());
        out.add("stats", stats);
        out.add("cast", tree(r.cast()));
        out.addProperty("triggers", r.pairTriggers().size());
        out.add("held", r.held().<JsonElement>map(h -> new com.google.gson.JsonPrimitive(h.name().toLowerCase(Locale.ROOT))).orElse(JsonNull.INSTANCE));
        out.addProperty("recharge", r.recharge().toString());
        return out;
    }

    /** Numbers by their value: 2 and 2.0 are one number. */
    private static JsonElement even(final JsonElement e) {
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) return new com.google.gson.JsonPrimitive(e.getAsBigDecimal().doubleValue());
        if (e.isJsonArray()) {
            final JsonArray out = new JsonArray();
            e.getAsJsonArray().forEach(x -> out.add(even(x)));
            return out;
        }
        if (!e.isJsonObject()) return e;
        final JsonObject out = new JsonObject();
        e.getAsJsonObject().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(x -> out.add(x.getKey(), even(x.getValue())));
        return out;
    }

    @Test
    void aStaffComesToWhatTheEditorShows() {
        final JsonObject file = recorded();
        final var files = TestEnv.sliceFiles();
        for (final JsonElement e : file.getAsJsonArray("over")) {
            final JsonArray a = e.getAsJsonArray();
            files.get(a.get(0).getAsString()).put(ResourceLocation.parse(a.get(1).getAsString()), a.get(2));
        }
        final DataReader.Result read = DataReader.read(files, TestEnv.env());
        assertEquals(List.of(), read.log());
        final Definitions defs = read.definitions();
        final Pipeline pipeline = new Pipeline(TestEnv.REREAD, new Harness.Host(), new Instruments());
        final List<String> apart = new ArrayList<>();
        final Set<ResolvedSpell.Design> seen = EnumSet.noneOf(ResolvedSpell.Design.class);
        long version = 0;
        for (final JsonElement e : file.getAsJsonArray("staves")) {
            final JsonObject row = e.getAsJsonObject();
            final JsonObject staff = row.getAsJsonObject("staff");
            final List<Loadout.Face> faces = new ArrayList<>();
            for (final JsonElement f : staff.getAsJsonArray("faces")) faces.add(new Loadout.Face(id(f.getAsJsonObject(), "spell"), id(f.getAsJsonObject(), "glyph"), Optional.empty()));
            final Loadout loadout = new Loadout(++version, id(staff, "frame"), id(staff, "wood"), id(staff, "enchantment"), faces, List.of(), List.of());
            for (int slot = 0; slot < Loadout.FACES; slot++) {
                final Optional<ResolvedSpell> r = pipeline.resolve(defs, new UUID(0, 1), loadout, slot, List.of(), 0, TestEnv::context);
                r.ifPresent(x -> seen.add(x.design()));
                final JsonElement cantrip = r.<JsonElement>map(EditorStavesTest::face).orElse(JsonNull.INSTANCE);
                final JsonElement editor = row.getAsJsonArray("faces").get(slot);
                if (!even(cantrip).equals(even(editor))) apart.add(staff + " face " + (slot + 1) + "\n    the editor: " + even(editor) + "\n    Cantrip:    " + even(cantrip));
            }
            final JsonObject resistances = new JsonObject();
            loadout.frame().map(defs.frames()::get).ifPresent(f -> f.resistances().forEach((k, v) -> add(resistances, k, v)));
            loadout.wood().map(defs.woods()::get).ifPresent(w -> w.resistances().forEach((k, v) -> add(resistances, k, v)));
            if (!even(resistances).equals(even(row.get("resistances")))) apart.add(staff + "\n    the editor: " + row.get("resistances") + "\n    Cantrip:    " + resistances);
        }
        assertEquals("", String.join("\n", apart.subList(0, Math.min(apart.size(), 20))), apart.size() + " of the editor's faces are not Cantrip's");
        assertEquals(EnumSet.allOf(ResolvedSpell.Design.class), seen, "a face without a glyph, one with a design and one whose glyph sleeps");
        assertTrue(version > 50, version + " staves");
    }

    private static void add(final JsonObject to, final ResourceLocation element, final int percent) {
        to.addProperty(element.toString(), percent + (to.has(element.toString()) ? to.get(element.toString()).getAsInt() : 0));
    }
}
