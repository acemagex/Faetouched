package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 0.25.0: with {@code cue_draw = "own"} props are drawn through Heddle's own buffer source. An enchanted item writes into
 * its glint's buffer and its own type's at once, and in a source with one shared buffer the second asked for ends the
 * first, so the item threw "Not building!" and was left out. A render type cannot be made in a plain test (it needs the
 * game's registries), so the compiled class is read, as {@link SeenThroughTest} does.
 */
class OwnSourceTest {

    /** Whether a class file names a word as it stands: a whole entry of its table of names, not a part of a longer one. */
    private static boolean names(final Class<?> type, final String word) throws Exception {
        try (InputStream in = type.getResourceAsStream(type.getSimpleName() + ".class")) {
            final String entry = "" + (char) 1 + (char) 0 + (char) word.length() + word;
            return new String(in.readAllBytes(), StandardCharsets.ISO_8859_1).contains(entry);
        }
    }

    /** An enchanted item asks for its glint's buffer first, and a glint drawn before its item finds no depth to lie on. */
    @Test
    void glintsAreDrawnAfterTheirItems() throws Exception {
        assertEquals(List.of("sword", "stone", "glint", "shield glint"), DrawOrder.last(List.of("glint", "sword", "shield glint", "stone"), List.of("shield glint", "glint")));
        assertEquals(List.of("stone"), DrawOrder.last(List.of("stone"), List.of("glint")));
        assertTrue(names(SceneDraw.class, "dev/acemagex/heddle/client/DrawOrder"), "the scenes' draw does not ask for that order");
    }

    @Test
    void everyGlintHasABufferOfItsOwn() throws Exception {
        assertTrue(names(SceneDraw.class, "immediateWithBuffers"), "the source props are drawn through has no buffers beside the shared one");
        for (final String glint : new String[] {"armorEntityGlint", "glint", "glintTranslucent", "entityGlint", "entityGlintDirect"}) {
            assertTrue(names(SceneDraw.class, glint), glint);
        }
        // control: a part of a longer name is not taken for a name
        assertFalse(names(SceneDraw.class, "immediateWith"));
    }
}
