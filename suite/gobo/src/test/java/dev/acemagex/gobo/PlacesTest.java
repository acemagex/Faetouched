package dev.acemagex.gobo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Which file answers to which ID, and which namespace may be told to LDLib2. */
class PlacesTest {

    @TempDir
    Path tmp;
    private Path first;
    private Path second;
    private Places places;

    @BeforeEach
    void setUp() {
        first = tmp.resolve("pack/assets");
        second = tmp.resolve("other/assets");
        places = new Places(List.of(first, second), "heddle_effects", ".spellfx");
    }

    private static ResourceLocation id(final String id) {
        return ResourceLocation.parse(id);
    }

    private static Path put(final Path file) throws IOException {
        Files.createDirectories(file.getParent());
        return Files.writeString(file, "{}");
    }

    @Test
    void aFileAndItsIdNameEachOther() {
        final Path file = places.file(id("test:fire/spark"));
        assertEquals(first.resolve("test/heddle_effects/fire/spark.spellfx").toAbsolutePath().normalize(), file);
        assertEquals(id("test:fire/spark"), places.id(file).getOrThrow());
        // the same file by a longer way
        assertEquals(id("test:fire/spark"), places.id(first.resolve("test/x/../heddle_effects/fire/spark.spellfx")).getOrThrow());
    }

    @Test
    void aFileIsFoundInEveryFolderAndANewOneGoesToTheFirst() throws IOException {
        put(second.resolve("test/heddle_effects/old.spellfx"));
        assertEquals(second.resolve("test/heddle_effects/old.spellfx").toAbsolutePath().normalize(), places.file(id("test:old")));
        assertTrue(places.file(id("test:new")).startsWith(first.toAbsolutePath().normalize()));
    }

    @Test
    void aFileThatTheGameNeverReadsSaysWhy() {
        for (final String at : new String[] {"test/textures/a.spellfx", "test/heddle_effects/a.json", "heddle_effects/a.spellfx", "test/heddle_effects"}) {
            assertEquals(Places.OUTSIDE, places.id(first.resolve(at)).error().orElseThrow().message(), at);
        }
        assertEquals(Places.OUTSIDE, places.id(tmp.resolve("test/heddle_effects/a.spellfx")).error().orElseThrow().message());
        for (final String at : new String[] {"test/heddle_effects/My Spell.spellfx", "Test/heddle_effects/a.spellfx", "test/heddle_effects/.spellfx"}) {
            assertEquals(Places.NAME, places.id(first.resolve(at)).error().orElseThrow().message(), at);
        }
    }

    @Test
    void allListsEverySpellFileOnceInOrder() throws IOException {
        assertEquals(List.of(), places.all());
        put(first.resolve("test/heddle_effects/b.spellfx"));
        put(first.resolve("test/heddle_effects/deep/a.spellfx"));
        put(first.resolve("test/heddle_effects/other.json"));
        put(first.resolve("test/heddle_effects/Not An Id.spellfx"));
        put(first.resolve("test/textures/c.spellfx"));
        put(second.resolve("test/heddle_effects/b.spellfx"));
        put(second.resolve("away/heddle_effects/z.spellfx"));
        assertEquals(List.of(id("test:b"), id("test:deep/a"), id("away:z")).stream().sorted().toList(), places.all());
        assertEquals(Set.of("test"), places.namespaces(first));
        assertEquals(Set.of(), places.namespaces(tmp.resolve("nowhere")));
    }

    @Test
    void aNamespaceIsAHomeOnlyWhereNothingIsHidden() throws IOException {
        final Path theirs = tmp.resolve("ldlib2/assets");
        assertTrue(Places.mayBeHome("test", Set.of("gobo"), theirs));
        assertFalse(Places.mayBeHome("minecraft", Set.of("gobo"), theirs));
        assertFalse(Places.mayBeHome("gobo", Set.of("gobo"), theirs));
        assertFalse(Places.mayBeHome("No Namespace", Set.of(), theirs));
        // a folder that LDLib2 made and nobody used hides nothing; a file in it would be
        Files.createDirectories(theirs.resolve("test/deep"));
        assertTrue(Places.mayBeHome("test", Set.of("gobo"), theirs));
        put(theirs.resolve("test/deep/a.png"));
        assertFalse(Places.mayBeHome("test", Set.of("gobo"), theirs));
        assertTrue(Places.mayBeHome("other", Set.of("gobo"), theirs));
    }
}
