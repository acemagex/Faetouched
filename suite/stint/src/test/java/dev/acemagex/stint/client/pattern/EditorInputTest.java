package dev.acemagex.stint.client.pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.junit.jupiter.api.Test;

/**
 * B-197: every key of the pattern editor has its conflict context. The game asks each key on a pressed button for it, so
 * one without crashes the client at that key, in any world; a field declared above the one it needs left all eight so.
 */
class EditorInputTest {

    @Test
    void everyKeyHasAContextThatTheGamesKeysDoNotStop() {
        assertEquals(8, EditorInput.INSTANCE.keys().size());
        for (final KeyMapping k : EditorInput.INSTANCE.keys()) {
            assertNotNull(k.getKeyConflictContext(), k.getName());
            assertTrue(k.getKeyConflictContext().conflicts(KeyConflictContext.IN_GAME), k.getName() + " works with sneak held");
        }
    }
}
