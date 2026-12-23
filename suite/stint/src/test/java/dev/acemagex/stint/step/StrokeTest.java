package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.acemagex.stint.api.StrokeEnd;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** 0.16.0: the one stroke of a trace: whose reports are its own, its two times, and what its state keeps. The server's part is in {@code StrokeRows}. */
class StrokeTest {

    private static final UUID SMITH = new UUID(1, 2);
    private static final UUID OTHER = new UUID(1, 3);

    @Test
    void onlyItsOwnPlayersReportsOfItsNumberAreItsOwn() {
        final Stroke s = Stroke.pressed(SMITH, 7, 100);
        assertTrue(s.goes(SMITH, 7));
        assertFalse(s.goes(SMITH, 8), "a second press");
        assertFalse(s.goes(OTHER, 7), "every client counts its own strokes from one");
        assertFalse(s.ended(StrokeEnd.RELEASED).goes(SMITH, 7), "it is over");
    }

    @Test
    void itIsLateFromItsLastTickOn() {
        final Stroke s = Stroke.pressed(SMITH, 1, 100);
        assertFalse(s.late(119, 20));
        assertTrue(s.late(120, 20));
        assertFalse(s.seen(119).late(119, 20), "being on the line moves nothing");
        assertTrue(s.seen(119).late(120, 20));
    }

    @Test
    void aSlipIsNotLookingAway() {
        final Stroke s = Stroke.pressed(SMITH, 1, 100);
        assertFalse(s.away(100 + Stroke.AWAY - 1));
        assertTrue(s.away(100 + Stroke.AWAY));
        assertFalse(s.seen(110).away(110 + Stroke.AWAY - 1));
    }

    @Test
    void theStateKeepsItAndAnOlderOneReadsAsBefore() {
        final TraceStep.State old = new TraceStep.State(List.of(0.5, 1.0, 2.0), List.of(1), List.of((byte) 3), new long[] {9}, 4, 3, 1, 0, 0.2,
                List.of(0.0, 0.0, 0.0), 1, List.of(1.0, 1.0, 1.0));
        final JsonObject plain = TraceStep.State.CODEC.encodeStart(JsonOps.INSTANCE, old).getOrThrow().getAsJsonObject();
        assertFalse(plain.has("stroke"), "a trace of many strokes is stored as it was before 0.16.0: " + plain);
        assertEquals(Optional.empty(), TraceStep.State.CODEC.parse(JsonOps.INSTANCE, plain).getOrThrow().stroke());
        for (final Stroke s : List.of(Stroke.pressed(SMITH, 7, 100).seen(104), Stroke.pressed(SMITH, 7, 100).ended(StrokeEnd.OUT_OF_TIME))) {
            final TraceStep.State back = TraceStep.State.CODEC.parse(JsonOps.INSTANCE, TraceStep.State.CODEC.encodeStart(JsonOps.INSTANCE, old.with(s)).getOrThrow()).getOrThrow();
            assertEquals(Optional.of(s), back.stroke());
            assertEquals(old.points(), back.points());
            assertEquals(Optional.of(s), back.moved(new Vec3i(2, -1, 5)).stroke(), "it goes along with a piece that is moved");
            assertEquals(OptionalLong.of(100), back.view().began());
            assertEquals(s.end(), back.view().end());
        }
    }

    /** Every way it is cut short has a word, and the language file has every word. */
    @Test
    void whatCutItShortHasItsWord() throws Exception {
        final String lang;
        try (InputStream in = StrokeTest.class.getResourceAsStream("/assets/stint/lang/en_us.json")) {
            lang = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        for (final StrokeEnd e : StrokeEnd.values()) {
            assertEquals(e == StrokeEnd.COVERED || e == StrokeEnd.LEFT, e.word().isEmpty(), e.name());
            e.word().ifPresent(w -> assertTrue(lang.contains("\"" + ((TranslatableContents) w.getContents()).getKey() + "\""), e.name()));
        }
    }
}
