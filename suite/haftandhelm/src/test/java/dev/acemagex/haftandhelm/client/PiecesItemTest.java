package dev.acemagex.haftandhelm.client;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/** What the loader makes of a model file that is wrong: the game then names the file, and draws none of it. */
class PiecesItemTest {

    private static Object read(final String json) {
        return PiecesItem.loader(null).read(JsonParser.parseString(json).getAsJsonObject(), null);
    }

    @Test
    void itAsksWhichPlacesAreDrawn() {
        assertNotNull(read("{\"draws\": [\"haft\", \"head\"]}"));
        for (final String bad : new String[] {"{}", "{\"draws\": []}", "{\"draws\": \"haft\"}", "{\"draws\": [[]]}", "{\"draws\": [\"haft\", \"haft\"]}"}) {
            assertThrows(JsonParseException.class, () -> read(bad), bad);
        }
    }
}
