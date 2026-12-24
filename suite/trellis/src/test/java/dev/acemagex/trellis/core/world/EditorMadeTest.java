package dev.acemagex.trellis.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.trellis.TestData;
import dev.acemagex.trellis.Twin;
import dev.acemagex.trellis.core.data.TrellisReaders;
import dev.acemagex.trellis.core.rules.Defs.Species;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * A plant made in the plant editor, in {@code testing/editor-made/} under the paths the editor saves to, loads as it was
 * meant. tools/test-garden-twin.js makes the same plant with the editor's own functions and compares every byte.
 */
class EditorMadeTest {

    private static final Path PACK = Twin.folder().resolveSibling("editor-made").resolve("minecraft/kubejs");
    private static final String ID = "mypack:herbs/editor_example";

    private static JsonObject json(final String file) throws IOException {
        return JsonParser.parseString(Files.readString(PACK.resolve(file), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void aPlantMadeInTheEditorLoads() throws IOException {
        final TrellisReaders.Files f = TestData.files();
        f.species().put(ID, json("data/mypack/trellis/species/herbs/editor_example.json"));
        f.pairs().put("mypack:crossbreeds", json("data/mypack/trellis/pairs/crossbreeds.json"));
        final TrellisReaders.Loaded l = TrellisReaders.read(f, "minecraft:glow_berries"::equals);
        assertEquals(List.of(), l.refused());
        assertEquals(List.of(), l.warnings());
        assertEquals(new Species(ID, 2, 1, 4, 50, 12.5, 0.5, 40, 9, 45, "example", "minecraft:glow_berries"), l.data().species(ID).orElseThrow());
        assertEquals(ID, l.data().pairs().child(TestData.id("thimbleroot"), TestData.id("dewcap")).orElseThrow());
        assertEquals("Editor Example", json("assets/mypack/lang/en_us.json").get(Names.key("species", ID)).getAsString());
    }
}
