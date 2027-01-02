package dev.acemagex.effluvia.data;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

/**
 * The pack's own gas files, read as the game reads them but with every name taken for a real one, and what they are held
 * against.
 *
 * @param files  the files themselves, by kind and id
 * @param names  what they were read with
 * @param traces the folder of the recorded runs
 * @param tables the live script's tables at the time of those
 * @param prefix the pack's namespace and its colon, as the files give it
 */
public record PackFiles(DefinitionReader.Loaded loaded, Map<String, Map<String, JsonElement>> files, GameNames names, Path traces, JsonObject tables, String prefix) {

    public static PackFiles read() throws IOException {
        final Path traces = Path.of(System.getProperty("effluvia.traces"));
        assertTrue(Files.isDirectory(traces), "the recorded gas traces are missing: there is no folder " + traces
                + ". They are in the repository at prototypes/gases/traces/data, and a copy of suite/ needs them beside it");
        final String folder = System.getProperty("effluvia.pack");
        assertNotNull(folder, "the pack's gas files are missing: no folder in prototypes/gases/traces/data/pack holds an effluvia folder. A copy of suite/ needs prototypes/gases/traces/data beside it");
        final JsonObject tables = json(traces.resolve("tables.json")).getAsJsonObject();
        final Path pack = Path.of(folder);
        final String prefix = pack.getParent().getFileName() + ":";
        final Map<String, Map<String, JsonElement>> files = new HashMap<>();
        try (Stream<Path> all = Files.walk(pack)) {
            for (final Path p : all.filter(f -> f.toString().endsWith(".json")).toList()) {
                final String name = p.getFileName().toString();
                files.computeIfAbsent(p.getParent().getFileName().toString(), k -> new HashMap<>())
                        .put(prefix + name.substring(0, name.length() - ".json".length()), json(p));
            }
        }
        final Map<String, GameNames.Cloud> clouds = new HashMap<>();
        for (final JsonElement e : tables.getAsJsonArray("gases")) {
            final JsonObject g = e.getAsJsonObject();
            clouds.put(prefix + g.get("key").getAsString() + "_cloud", g.get("dir").getAsInt() > 0 ? GameNames.Cloud.RISING : GameNames.Cloud.SINKING);
        }
        final GameNames names = new AnyNames(clouds);
        return new PackFiles(DefinitionReader.read(files, Map.of(), names), files, names, traces, tables, prefix);
    }

    public static JsonElement json(final Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p));
    }

    private record AnyNames(Map<String, Cloud> clouds) implements GameNames {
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
        public boolean gives(final String block) {
            return true;
        }

        @Override
        public Cloud cloud(final String block) {
            return clouds.get(block);
        }
    }
}
