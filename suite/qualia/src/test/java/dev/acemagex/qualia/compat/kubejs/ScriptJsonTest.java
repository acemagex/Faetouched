package dev.acemagex.qualia.compat.kubejs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import java.util.List;
import org.junit.jupiter.api.Test;

/** How the script binding turns a script value into the JSON a file would hold (B-114, Q5). */
class ScriptJsonTest {

    @Test
    void aBooleanStaysABoolean() {
        final JsonElement t = QualiaScript.json(Boolean.TRUE);
        assertTrue(t.isJsonPrimitive() && t.getAsJsonPrimitive().isBoolean(), "true became " + t);
        assertEquals("[false,1,\"a\"]", QualiaScript.json(List.of(false, 1, "a")).toString(), "inside a list too");
    }

    @Test
    void numbersAndTextAsBefore() {
        assertEquals("5", QualiaScript.json(5).toString());
        assertEquals("2.5", QualiaScript.json(2.5).toString());
        assertEquals("\"fair\"", QualiaScript.json("fair").toString());
    }
}
