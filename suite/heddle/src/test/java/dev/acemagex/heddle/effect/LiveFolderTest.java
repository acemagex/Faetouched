package dev.acemagex.heddle.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Heddle 0.26.0: effect files looked at while the game runs. */
class LiveFolderTest {

    private static final ResourceLocation BOLT = ResourceLocation.parse("x:fire/bolt");

    @TempDir
    Path root;
    private long time = 1_000_000_000_000L;

    private Path write(final String path, final String text) throws IOException {
        final Path f = root.resolve(path);
        Files.createDirectories(f.getParent());
        Files.writeString(f, text);
        Files.setLastModifiedTime(f, FileTime.fromMillis(time += 1000));   // two writes within a clock's step would look like one
        return f;
    }

    @Test
    void aSavedFileIsSeenOnce() throws IOException {
        write("x/heddle_effects/fire/bolt.json", "{ \"a\": 1 }");
        write("x/heddle_layers/sparks.json", "{ \"b\": 1 }");
        write("x/heddle_effects/notes.txt", "not one of ours");
        write("x/textures/a.json", "{}");
        final LiveFolder f = new LiveFolder(root);
        final LiveFolder.Change first = f.look();
        assertEquals(Set.of(BOLT), first.effects().keySet());
        assertEquals(Set.of(ResourceLocation.parse("x:sparks")), first.layers().keySet());
        assertTrue(f.look().none(), "nothing new");
        write("x/heddle_effects/fire/bolt.json", "{ \"a\": 2 }");   // the same size: its time tells
        assertEquals("{\"a\":2}", f.look().effects().get(BOLT).orElseThrow().toString());
    }

    @Test
    void aFileTakenAwayIsGone() throws IOException {
        final Path bolt = write("x/heddle_effects/fire/bolt.json", "{}");
        final LiveFolder f = new LiveFolder(root);
        f.look();
        Files.delete(bolt);
        assertEquals(Optional.empty(), f.look().effects().get(BOLT));
        assertTrue(f.look().none());
    }

    @Test
    void aHalfWrittenFileIsNoFault() throws IOException {
        final LiveFolder f = new LiveFolder(root);
        write("x/heddle_effects/fire/bolt.json", "{ \"a\": ");
        assertTrue(f.look().none(), "it may still be being written");
        write("x/heddle_effects/fire/bolt.json", "{ \"a\": 1 }");
        final LiveFolder.Change c = f.look();
        assertTrue(c.broken().isEmpty());
        assertEquals(Set.of(BOLT), c.effects().keySet());
    }

    @Test
    void aBrokenFileIsToldOnce() throws IOException {
        final LiveFolder f = new LiveFolder(root);
        write("x/heddle_effects/fire/bolt.json", "{ \"a\": ");
        f.look();
        final LiveFolder.Change c = f.look();
        assertEquals(Set.of("x/heddle_effects/fire/bolt.json"), c.broken().keySet());
        assertTrue(c.effects().isEmpty(), "what was there stays");
        assertTrue(f.look().none());
        write("x/heddle_effects/fire/bolt.json", "");
        f.look();
        assertTrue(f.look().broken().values().iterator().next().contains("empty"));
    }

    @Test
    void whatAReloadWouldRefuseIsRefusedHere() throws IOException {
        for (final String s : new String[] {"{ \"a\": 1 } // a remark", "{ a: 1 }", "{ \"a\": 1, }", "{ 'a': 1 }"}) {
            if (s.contains("//")) write("x/heddle_effects/fire/bolt.json", "{ // a remark" + (char) 10 + " \"a\": 1 }");
            else write("x/heddle_effects/fire/bolt.json", s);
            final LiveFolder f = new LiveFolder(root);
            assertTrue(f.look().effects().isEmpty(), s);
            final String why = f.look().broken().get("x/heddle_effects/fire/bolt.json");
            assertTrue(why != null && why.contains("line") && !why.contains("JsonReader"), s + ": " + why);
        }
    }

    @Test
    void aNameNoEffectCanHaveIsToldOnce() throws IOException {
        write("x/heddle_effects/Bolt.json", "{}");
        final LiveFolder f = new LiveFolder(root);
        assertTrue(f.look().broken().get("x/heddle_effects/Bolt.json").contains("small letters"));
        assertTrue(f.look().none());
        Files.delete(root.resolve("x/heddle_effects/Bolt.json"));
        assertTrue(f.look().none());
    }

    @Test
    void lettersInAnotherCodingAreNoFault() throws IOException {
        final Path f = write("x/heddle_effects/fire/bolt.json", "{}");
        Files.write(f, "{ \"note\": \"f\u00FCr\" }".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
        assertEquals(Set.of(BOLT), new LiveFolder(root).look().effects().keySet());
    }

    @Test
    void aMarkBeforeTheTextIsNoFault() throws IOException {
        write("x/heddle_effects/fire/bolt.json", (char) 0xFEFF + "{ \"a\": 1 }");
        assertEquals(Set.of(BOLT), new LiveFolder(root).look().effects().keySet());
    }

    @Test
    void aSpellFileIsReadBesideALayeredOneOfItsName() throws IOException {
        write("x/heddle_effects/fire/bolt.json", "{}");
        final Path spell = write("x/heddle_effects/fire/bolt.spellfx", "{ data: { fx: { } }, meta: { version_num: 10 } }");
        final LiveFolder f = new LiveFolder(root);
        final LiveFolder.Change first = f.look();
        assertEquals(Set.of(BOLT), first.effects().keySet());
        assertEquals(10, first.spells().get(BOLT).orElseThrow().getCompound("meta").getInt("version_num"));
        assertTrue(f.look().none());
        Files.delete(spell);
        final LiveFolder.Change gone = f.look();
        assertTrue(gone.spells().get(BOLT).isEmpty());
        assertTrue(gone.effects().isEmpty(), "the layered file is still there");
    }

    @Test
    void aSpellFileHalfWrittenIsToldOnlyWhenItStaysSo() throws IOException {
        write("x/heddle_effects/fire/bolt.spellfx", "{ data: { fx: ");
        final LiveFolder f = new LiveFolder(root);
        assertTrue(f.look().none());
        assertTrue(f.look().broken().get("x/heddle_effects/fire/bolt.spellfx").contains("no saved project"));
        assertTrue(f.look().none());
    }

    @Test
    void noFolderIsNothing() throws IOException {
        assertTrue(new LiveFolder(root.resolve("not/there")).look().none());
    }
}
