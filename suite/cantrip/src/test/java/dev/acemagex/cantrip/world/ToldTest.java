package dev.acemagex.cantrip.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** How long a creature that another mod drives is told a word, and how that is saved with it. */
class ToldTest {

    @Test
    void aWordIsToldUntilItsTime() {
        final Map<String, Long> words = Told.with(Told.with(Map.of(), "dodge", 140), "hide", 160);
        assertEquals(List.of(), Told.over(words, 139));
        assertEquals(List.of("dodge"), Told.over(words, 140));
        assertEquals(List.of("dodge", "hide"), Told.over(words, 500), "one that was away comes back to words long over");
        assertEquals(Map.of("hide", 160L), Told.without(words, List.of("dodge")));
    }

    @Test
    void aSecondTellingOnlyEverLengthensIt() {
        final Map<String, Long> words = Told.with(Map.of(), "dodge", 140);
        assertEquals(Map.of("dodge", 150L), Told.with(words, "dodge", 150));
        assertEquals(words, Told.with(words, "dodge", 120));
    }

    @Test
    void aTimeOfAnotherWorldsClockIsUp() {
        assertEquals(List.of("dodge"), Told.over(Map.of("dodge", 5_000_000L), 200));
        assertEquals(List.of(), Told.over(Map.of("dodge", 200L + Told.LONGEST), 200), "the longest there is");
    }

    @Test
    void itIsSavedAsItsFormatSays() {
        final Map<String, Long> words = Map.of("dodge", 140L);
        final var saved = Told.CODEC.encodeStart(JsonOps.INSTANCE, words).getOrThrow();
        assertEquals(JsonParser.parseString("{\"format\": 1, \"words\": {\"dodge\": 140}}"), saved);
        assertEquals(words, Told.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
    }
}
