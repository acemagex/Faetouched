package dev.acemagex.trellis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * The cases shared with the plant editor's copy of these rules in the browser (visualizer/src/shared/garden/):
 * {@code testing/twin-cases/} holds the questions, its {@code recorded/} folder what the mod answered. Both sides compare
 * themselves with that recording, and only the mod's tests write it, when asked with TRELLIS_RECORD=1.
 */
public final class Twin {

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().serializeNulls().create();

    private Twin() {
    }

    public static Path folder() {
        return Path.of(System.getProperty("trellis.twins"));
    }

    /** The cases whose file name begins so, by name without the ending. */
    public static List<String> names(final String prefix) {
        try (Stream<Path> s = Files.list(folder())) {
            final List<String> out = s.map(p -> p.getFileName().toString()).filter(n -> n.startsWith(prefix) && n.endsWith(".json"))
                    .map(n -> n.substring(0, n.length() - 5)).sorted().toList();
            assertTrue(!out.isEmpty(), "no " + prefix + "*.json in " + folder());
            return out;
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static JsonObject read(final String name) {
        return parse(folder().resolve(name + ".json")).getAsJsonObject();
    }

    /** Compares an answer with its recording, or writes it down when that is asked for. */
    public static void check(final String name, final JsonObject answer) {
        final Path file = folder().resolve("recorded").resolve(name + ".json");
        if ("1".equals(System.getenv("TRELLIS_RECORD"))) {
            if (System.getenv("CI") != null) fail("TRELLIS_RECORD=1 on a build server would make every answer the right one");
            write(file, lines(answer));
            return;
        }
        assertTrue(Files.isRegularFile(file), name + " has no recording: run Trellis's tests once with TRELLIS_RECORD=1");
        same(name, parse(file), JsonParser.parseString(GSON.toJson(answer)));
    }

    /** Says where two answers part, not only that they do: a garden's frame is a long line. */
    private static void same(final String where, final JsonElement recorded, final JsonElement now) {
        if (recorded.equals(now)) return;
        if (recorded instanceof JsonObject r && now instanceof JsonObject n) {
            assertEquals(r.keySet(), n.keySet(), where + ": its fields");
            for (final String k : r.keySet()) same(where + "." + k, r.get(k), n.get(k));
        } else if (recorded instanceof JsonArray r && now instanceof JsonArray n) {
            assertEquals(r.size(), n.size(), where + ": how many, recorded " + r + ", now " + n);
            for (int i = 0; i < r.size(); i++) same(where + "[" + i + "]", r.get(i), n.get(i));
        }
        assertEquals(recorded, now, where);
    }

    private static JsonElement parse(final Path file) {
        try {
            return JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A field a line, and a list's items a line each, so that a change of the rules reads as one in a comparison. */
    private static String lines(final JsonObject o) {
        final StringBuilder out = new StringBuilder("{");
        String comma = "\n";
        for (final Map.Entry<String, JsonElement> e : o.entrySet()) {
            out.append(comma).append("  ").append(GSON.toJson(e.getKey())).append(": ");
            comma = ",\n";
            if (e.getValue() instanceof JsonArray a && !a.isEmpty()) {
                String next = "[\n";
                for (final JsonElement item : a) {
                    out.append(next).append("    ").append(GSON.toJson(item));
                    next = ",\n";
                }
                out.append("\n  ]");
            } else {
                out.append(GSON.toJson(e.getValue()));
            }
        }
        return out.append("\n}\n").toString();
    }

    private static void write(final Path file, final String text) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, text, StandardCharsets.UTF_8);
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
