package dev.acemagex.anneal.strike;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

/** The strike step's one setting. */
class StrikeSettingsTest {

    private static DataResult<StrikeStep.Settings> read(final String json) {
        return StrikeStep.Settings.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    @Test
    void theIntervalIsAWholeNumberInItsRange() {
        assertEquals(5, read("{}").getOrThrow().interval());
        assertEquals(8, read("{\"interval\": 8}").getOrThrow().interval());
        for (final String wrong : new String[] {"5.5", "0", "101", "\"5\""}) assertTrue(read("{\"interval\": " + wrong + "}").isError(), wrong);
    }
}
