package dev.acemagex.nock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** No picture is a purple square: every model and picture of Nock's own that a model names is a file, and the code gives every property a picture goes by. */
class ModelFilesTest {

    private static final Path ASSETS = Path.of(System.getProperty("nock.data")).resolveSibling("assets/nock");

    @Test
    void allTheyNameIsThere() throws IOException {
        final String client = Files.readString(Path.of(System.getProperty("nock.sources")).resolve("dev/acemagex/nock/client/NockClient.java"));
        final Set<String> missing = new TreeSet<>();
        int own = 0;
        try (Stream<Path> models = Files.walk(ASSETS.resolve("models"))) {
            for (final Path f : models.filter(p -> p.toString().endsWith(".json")).toList()) {
                final JsonObject model = JsonParser.parseString(Files.readString(f)).getAsJsonObject();
                if (model.has("parent")) own += file(missing, "models/", model.get("parent"), ".json");
                if (model.has("textures")) for (final JsonElement t : model.getAsJsonObject("textures").asMap().values()) own += file(missing, "textures/", t, ".png");
                if (!model.has("overrides")) continue;
                for (final JsonElement o : model.getAsJsonArray("overrides")) {
                    own += file(missing, "models/", o.getAsJsonObject().get("model"), ".json");
                    for (final String property : o.getAsJsonObject().getAsJsonObject("predicate").keySet()) {
                        if (property.startsWith("nock:") && !client.contains("Nock.id(\"" + property.substring(5) + "\")")) missing.add(property);
                    }
                }
            }
        }
        assertEquals(Set.of(), missing);
        assertTrue(own > 0, "it found none to look for");
    }

    /** 1 where the name is one of Nock's own, whose file must be there. */
    private static int file(final Set<String> missing, final String folder, final JsonElement name, final String ending) {
        if (!name.getAsString().startsWith("nock:")) return 0;
        final String path = folder + name.getAsString().substring(5) + ending;
        if (!Files.isRegularFile(ASSETS.resolve(path))) missing.add(path);
        return 1;
    }
}
