package dev.acemagex.stint.pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.heddle.api.CellMask;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** B-197 (docs/data-formats-carving-and-patterns.md): a pattern's file there and back, what is refused, and where it may be written. */
class PatternFileTest {

    private static final Size LOG = Size.LOG;

    private static CellMask shaft() {
        final IntArrayList c = new IntArrayList();
        for (int y = 2; y < 26; y++) for (int x = 7; x < 9; x++) for (int z = 7; z < 9; z++) c.add(LOG.index(x, y, z));
        for (int y = 28; y < 31; y++) c.add(LOG.index(3, y, 12));
        return LOG.mask(c);
    }

    private static PatternFile back(final PatternFile f) {
        return PatternFile.read(JsonParser.parseString(f.text()));
    }

    @Test
    void aFileReadsBackAsItWasWritten() {
        final PatternFile f = new PatternFile(shaft(), Map.of());
        assertEquals(f, back(f));
        final JsonObject o = f.write();
        assertEquals(2, o.getAsJsonArray("layers").size(), "equal layers joined, empty ones left out");
        assertEquals("[2,26]", o.getAsJsonArray("layers").get(0).getAsJsonObject().get("y").toString());
        assertEquals("...#............", o.getAsJsonArray("layers").get(1).getAsJsonObject().getAsJsonArray("rows").get(12).getAsString(), "a row is one z, its cells x from 0");
    }

    @Test
    void aFullANoisyAndASmallOneReadBack() {
        final IntArrayList all = new IntArrayList();
        for (int i = 0; i < LOG.cells(); i++) all.add(i);
        assertEquals(LOG.cells(), back(new PatternFile(LOG.mask(all), Map.of())).cells().count());
        final Random r = new Random(197);
        final IntArrayList some = new IntArrayList();
        for (int i = 0; i < LOG.cells(); i++) if (r.nextInt(3) == 0) some.add(i);
        final PatternFile noisy = new PatternFile(LOG.mask(some), Map.of());
        assertEquals(noisy, back(noisy));
        final PatternFile small = new PatternFile(LOG.mask(IntList.of(0, 8191)), Map.of());
        assertEquals(small, back(small));
    }

    @Test
    void anotherModsKeyIsKeptWordForWord() {
        final JsonObject o = new PatternFile(shaft(), Map.of()).write();
        o.add("cantrip:stave", JsonParser.parseString("{ \"school\": \"cantrip:fire\", \"slots\": 3, \"none\": null, \"odd\": [1, null, {\"a\": true}] }"));
        final PatternFile f = PatternFile.read(o);
        assertEquals(o, f.write());
        assertEquals(f, back(f));
        assertTrue(f.text().contains("\"none\": null"), "a null is a value too");
    }

    private static void refused(final String says, final Consumer<JsonObject> breakIt) {
        final JsonObject o = new PatternFile(shaft(), Map.of()).write();
        PatternFile.read(o);
        breakIt.accept(o);
        final String why = assertThrows(IllegalArgumentException.class, () -> PatternFile.read(o)).getMessage();
        assertTrue(why.contains(says), why);
    }

    @Test
    void whatIsWrongIsRefusedAndSaid() {
        refused("format 2", o -> o.addProperty("format", 2));
        refused("\"format\" is a whole number", o -> o.addProperty("format", 4294967297L));
        refused("\"format\" is required", o -> o.remove("format"));
        refused("\"resolution\" is 16", o -> o.addProperty("resolution", 32));
        refused("\"size\" is [16, 32, 16]", o -> o.add("size", JsonParser.parseString("[16, 16, 16]")));
        refused("no key \"school\"", o -> o.addProperty("school", "fire"));
        refused("\"layers\" is a list", o -> o.remove("layers"));
        refused("no cell", o -> o.add("layers", JsonParser.parseString("[]")));
        refused("runs upward from 26", o -> layer(o, 1).add("y", JsonParser.parseString("[28, 33]")));
        refused("runs upward", o -> layer(o, 1).add("y", JsonParser.parseString("[25, 27]")));
        refused("runs upward", o -> layer(o, 0).add("y", JsonParser.parseString("[5, 5]")));
        refused("whole number", o -> layer(o, 0).add("y", JsonParser.parseString("[1.5, 5]")));
        refused("has 16 rows", o -> layer(o, 0).getAsJsonArray("rows").remove(3));
        refused("a text of 16 cells", o -> layer(o, 0).getAsJsonArray("rows").set(3, JsonParser.parseString("\"....\"")));
        refused("a text of 16 cells", o -> layer(o, 0).getAsJsonArray("rows").set(3, JsonParser.parseString("7")));
        refused("holds only", o -> layer(o, 0).getAsJsonArray("rows").set(3, JsonParser.parseString("\"...........X....\"")));
        refused("no key \"z\"", o -> layer(o, 0).addProperty("z", 1));
        assertThrows(IllegalArgumentException.class, () -> PatternFile.read(JsonParser.parseString("[]")));
        assertThrows(IllegalArgumentException.class, () -> PatternFile.read(null));
    }

    private static JsonObject layer(final JsonObject o, final int i) {
        return o.getAsJsonArray("layers").get(i).getAsJsonObject();
    }

    @Test
    void piecesAreCountedByFaces() {
        assertEquals(2, PatternFile.pieces(shaft()));
        assertEquals(2, PatternFile.pieces(LOG.mask(IntList.of(LOG.index(1, 1, 1), LOG.index(2, 2, 1)))), "an edge does not join");
        assertEquals(1, PatternFile.pieces(LOG.mask(IntList.of(LOG.index(1, 1, 1), LOG.index(2, 1, 1), LOG.index(2, 2, 1)))));
    }

    // ---- where it is written ---------------------------------------------------------------------------------------

    @Test
    void anIdNamesAFileUnderTheFolder(@TempDir final Path dir) throws IOException {
        final Path f = PatternFolder.file(dir, ResourceLocation.parse("pack:staves/ember_1"));
        assertEquals(dir.resolve("pack/stint/pattern/staves/ember_1.json").toAbsolutePath().normalize(), f);
        PatternFolder.write(f, "one");
        PatternFolder.write(f, "two");
        assertEquals("two", Files.readString(f));
        try (var left = Files.list(f.getParent())) {
            assertEquals(1, left.count(), "no part file is left");
        }
    }

    @Test
    void anUnsafeIdNamesNoFile(@TempDir final Path dir) {
        for (final String id : new String[] {"pack:../x", "pack:a/../../../x", "..:x", "pack:./x", "pack:/x", "pack:x/", "pack:a//b", "pack:a.b", ".:x", "pack:con",
                "pack:nul", "pack:lpt9/x", "aux:x", "pack:" + "a".repeat(65), "pack:a/b/c/d/e/f/g/h/i"}) {
            final ResourceLocation r = ResourceLocation.parse(id);
            assertThrows(IllegalArgumentException.class, () -> PatternFolder.file(dir, r), id);
        }
        assertFalse(Files.exists(dir.resolve("pack")), "nothing is made");
    }
}
