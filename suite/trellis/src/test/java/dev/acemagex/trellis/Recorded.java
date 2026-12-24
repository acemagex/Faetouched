package dev.acemagex.trellis;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.trellis.core.data.TrellisReaders;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Cases with what the mod made of them, one file a subject in {@code src/test/resources/preview/}. The pack's plant editor
 * has the garden's rules a second time, in the browser: its check ({@code tools/test-editors.js}) plays the same cases
 * and must come to the same lines. Here they are held against the mod, so a rule that changes is seen on both sides.
 *
 * <p>After a change that is meant, record them again: {@code gradlew :trellis:test -PtrellisRecord}. A case that says
 * {@code since} waits for that version of the mod.
 */
public final class Recorded {

    private static final Path FOLDER = Path.of(System.getProperty("trellis.preview"));
    private static final boolean RECORD = Boolean.getBoolean("trellis.record");
    /** What fits on a line of the file. */
    private static final int LINE = 150;

    private Recorded() {
    }

    /** Plays every case of a file and holds the answers against the ones kept in it, or keeps the new ones. */
    public static void hold(final String name, final Function<JsonObject, JsonElement> play) {
        final Path path = FOLDER.resolve(name + ".json");
        final JsonObject file = JsonParser.parseString(text(path)).getAsJsonObject();
        for (final JsonElement e : file.getAsJsonArray("cases")) {
            final JsonObject c = e.getAsJsonObject();
            final String title = name + ": " + c.get("name").getAsString();
            if (c.has("since") && newer(c.get("since").getAsString())) {
                System.out.println("trellis preview: \"" + title + "\" waits for " + c.get("since").getAsString());
                continue;
            }
            final JsonElement now = play.apply(c);
            if (RECORD) c.add("expect", now);
            else assertEquals(c.has("expect") ? print(c.get("expect"), "") : "nothing recorded", print(now, ""), title
                    + ": the mod plays this otherwise than recorded. If that is meant, record it again (-PtrellisRecord), then"
                    + " make visualizer/src/garden-editor/ follow until node tools/test-editors.js passes");
        }
        if (!RECORD) return;
        try {
            Files.writeString(path, print(file, "") + "\n", StandardCharsets.UTF_8);
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static String text(final Path path) {
        try {
            return Files.readString(path, StandardCharsets.UTF_8);
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static Path folder() {
        return FOLDER;
    }

    /** Whether a version is above the mod's own. */
    private static boolean newer(final String version) {
        final String[] a = version.split("\\.");
        final String[] b = System.getProperty("trellis.version").split("\\.");
        for (int i = 0; i < 3; i++) {
            final int d = Integer.compare(Integer.parseInt(a[i]), Integer.parseInt(b[i]));
            if (d != 0) return d > 0;
        }
        return false;
    }

    /**
     * The starting data with a case's changes: {@code drop} takes out a file ({@code species/dewcap}) or a key of one
     * ({@code species/dewcap.wilt}), {@code files} puts whole files in, {@code change} sets single keys; {@code items} are
     * the items the game has (left out: every one).
     */
    public static TrellisReaders.Loaded read(final JsonObject c) {
        final TrellisReaders.Files f = TestData.files();
        if (c.has("drop")) {
            for (final JsonElement d : c.getAsJsonArray("drop")) {
                final String[] at = d.getAsString().split("\\.");
                if (at.length == 1) kind(f, at[0]).remove(id(at[0]));
                else kind(f, at[0]).get(id(at[0])).getAsJsonObject().remove(at[1]);
            }
        }
        if (c.has("files")) for (final Map.Entry<String, JsonElement> e : c.getAsJsonObject("files").entrySet()) kind(f, e.getKey()).put(id(e.getKey()), e.getValue());
        if (c.has("change")) {
            for (final Map.Entry<String, JsonElement> e : c.getAsJsonObject("change").entrySet()) {
                final JsonObject file = kind(f, e.getKey()).get(id(e.getKey())).getAsJsonObject();
                for (final Map.Entry<String, JsonElement> k : e.getValue().getAsJsonObject().entrySet()) file.add(k.getKey(), k.getValue());
            }
        }
        if (!c.has("items")) return TrellisReaders.read(f);
        final List<String> items = c.getAsJsonArray("items").asList().stream().map(JsonElement::getAsString).toList();
        return TrellisReaders.read(f, items::contains);
    }

    private static String id(final String at) {
        return TestData.id(at.substring(at.indexOf('/') + 1));
    }

    private static Map<String, JsonElement> kind(final TrellisReaders.Files f, final String at) {
        return switch (at.substring(0, at.indexOf('/'))) {
            case "species" -> f.species();
            case "pairs" -> f.pairs();
            case "pest" -> f.pests();
            case "weed" -> f.weeds();
            case "tier" -> f.tiers();
            case "settings" -> f.settings();
            default -> throw new IllegalArgumentException(at);
        };
    }

    /** A number as the browser writes it: the shortest digits that are this double and no other, never with an exponent. */
    public static String number(final double v) {
        return v == 0 ? "0" : new BigDecimal(Double.toString(v)).stripTrailingZeros().toPlainString();
    }

    /** JSON with short lists and objects on one line. */
    private static String print(final JsonElement e, final String indent) {
        final String whole = e.toString();
        if (whole.length() + indent.length() <= LINE && !(e.isJsonObject() && e.getAsJsonObject().has("cases"))) return whole;
        final String in = indent + "  ";
        final StringBuilder out = new StringBuilder();
        if (e instanceof JsonArray a) {
            for (final JsonElement x : a) out.append(out.isEmpty() ? "[\n" : ",\n").append(in).append(print(x, in));
            return out.append('\n').append(indent).append(']').toString();
        }
        if (!e.isJsonObject()) return whole;
        for (final Map.Entry<String, JsonElement> x : e.getAsJsonObject().entrySet()) {
            out.append(out.isEmpty() ? "{\n" : ",\n").append(in).append('"').append(x.getKey()).append("\": ").append(print(x.getValue(), in));
        }
        return out.append('\n').append(indent).append('}').toString();
    }
}
