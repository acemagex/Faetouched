package dev.acemagex.knack.behaviour.strike;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/**
 * B-157: a strike mode whose tool is gone for good ends after tool_gone_seconds with nothing carrying it (the author's
 * answer of 2026-12-12). The watch's count, looked at once a second (20 ticks) as the server does, and the setting.
 */
class ToolGoneTest {

    private static final long TEN_SECONDS = 200;

    @Test
    void theModeEndsAfterTheTimeWithNothingCarryingIt() {
        final ToolGone.Watch w = new ToolGone.Watch();
        assertFalse(w.look(1000, false, TEN_SECONDS), "the first look starts the count");
        for (long t = 1020; t < 1200; t += 20) assertFalse(w.look(t, false, TEN_SECONDS), "inside the time, at " + t);
        assertTrue(w.look(1200, false, TEN_SECONDS), "ten seconds after the first look with nothing carrying it");
    }

    @Test
    void aToolBackInsideTheTimeForgetsTheCount() {
        // the control: the same looks, with the tool back once at 1100, never end the mode at 1200
        final ToolGone.Watch w = new ToolGone.Watch();
        w.look(1000, false, TEN_SECONDS);
        assertFalse(w.look(1100, true, TEN_SECONDS));
        assertFalse(w.counting(), "the count is forgotten");
        assertFalse(w.look(1120, false, TEN_SECONDS), "the next loss starts it afresh");
        assertFalse(w.look(1200, false, TEN_SECONDS), "and 1200 is not ten seconds after it");
        assertTrue(w.look(1320, false, TEN_SECONDS));
    }

    @Test
    void zeroNeverEndsIt() {
        final ToolGone.Watch w = new ToolGone.Watch();
        for (long t = 0; t < 100_000; t += 20) assertFalse(w.look(t, false, 0));
    }

    @Test
    void aClockThatWentBackStartsTheCountAgain() {
        final ToolGone.Watch w = new ToolGone.Watch();
        w.look(5000, false, TEN_SECONDS);
        assertFalse(w.look(100, false, TEN_SECONDS), "an earlier clock is not ten seconds later");
        assertTrue(w.look(300, false, TEN_SECONDS));
    }

    @Test
    void theSettingDefaultsToNeverAndIsBounded() {
        // 0 by default: a file without the key means what it meant before 0.3.2 (the pack's Tempo names 10)
        assertEquals(0, TimedStrike.read(new JsonObject()).getOrThrow().toolGoneSeconds());
        assertEquals(10, TimedStrike.read(JsonParser.parseString("{\"tool_gone_seconds\": 10}").getAsJsonObject()).getOrThrow().toolGoneSeconds());
        assertEquals(0, TimedStrike.read(JsonParser.parseString("{\"tool_gone_seconds\": 0}").getAsJsonObject()).getOrThrow().toolGoneSeconds());
        assertTrue(TimedStrike.read(JsonParser.parseString("{\"tool_gone_seconds\": 601}").getAsJsonObject()).error().isPresent());
        assertTrue(TimedStrike.read(JsonParser.parseString("{\"tool_gone_seconds\": 2.5}").getAsJsonObject()).error().isPresent(), "whole seconds");
    }
}
