package dev.acemagex.cotter.pipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The numbers of open pipe ends as they are read from a file. */
class PipeRulesTest {

    private static DataResult<PipeRules> read(final String json) {
        return PipeRules.read(JsonParser.parseString(json));
    }

    private static void refused(final String json, final String why) {
        final String said = read(json).error().orElseThrow(() -> new AssertionError("not refused: " + json)).message();
        assertTrue(said.contains(why), said);
    }

    @Test
    void theModsOwnFileIsWhatTheCodeStartsWith() throws IOException {
        assertEquals(PipeRules.SHIPPED, read(Files.readString(Path.of(System.getProperty("cotter.pipe_ends")))).getOrThrow());
    }

    @Test
    void bothNumbersAreRead() {
        assertEquals(new PipeRules(250, 2147483647), read("{ \"format\": 1, \"layer\": 250, \"waits\": 2147483647 }").getOrThrow());
        assertEquals(new PipeRules(125, 125), read("{ \"format\": 1, \"layer\": 125, \"waits\": 125 }").getOrThrow());
    }

    @Test
    void whatCouldNeverWorkIsRefused() {
        refused("{ \"format\": 1, \"layer\": 125, \"waits\": 124 }", "nothing would ever come out");
        refused("{ \"format\": 1, \"layer\": 0, \"waits\": 1000 }", "0");
        refused("{ \"format\": 1, \"layer\": 125 }", "waits");
        refused("{ \"format\": 1, \"layer\": 125, \"waits\": 1000, \"wait\": 5 }", "unknown key \"wait\"");
        refused("{ \"layer\": 125, \"waits\": 1000 }", "format");
        refused("[]", "not a JSON object");
    }
}
