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
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 0.16.0: the one stroke of a trace: whose reports are its own, its two times, and what its state keeps. The server's part is in {@code StrokeRows}. */
class StrokeTest {

    private static final UUID SMITH = new UUID(1, 2);
    private static final UUID OTHER = new UUID(1, 3);

    private static final int WITHIN = 20;

    private static Optional<Stroke.Heard> hear(final Stroke s, final UUID who, final TraceStep.Act act, final long now) {
        return Stroke.hear(Optional.of(s), who, act, now, WITHIN);
    }

    private static TraceStep.Sample sample(final int stroke) {
        return new TraceStep.Sample(stroke, Vec3.ZERO);
    }

    /** The stroke after its own player's act, which it must have heard. */
    private static Stroke after(final Stroke s, final TraceStep.Act act, final long now) {
        return hear(s, SMITH, act, now).orElseThrow(() -> new AssertionError(act + " at " + now + " was nothing to " + s)).stroke();
    }

    @Test
    void onlyAPressBeginsIt() {
        for (final TraceStep.Act act : List.of(sample(1), new TraceStep.Missed(1), new TraceStep.Over(1, StrokeEnd.RELEASED))) {
            assertEquals(Optional.empty(), Stroke.hear(Optional.empty(), SMITH, act, 100, WITHIN), "a button already down: " + act);
        }
        final Stroke.Heard h = Stroke.hear(Optional.empty(), SMITH, new TraceStep.Pressed(7), 100, WITHIN).orElseThrow();
        assertEquals(new Stroke(SMITH, 7, 100, Optional.empty(), Optional.empty(), true), h.stroke());
        assertFalse(h.counts());
        final Stroke.Heard on = hear(h.stroke(), SMITH, sample(7), 101).orElseThrow();
        assertEquals(h.stroke(), on.stroke());
        assertTrue(on.counts());
    }

    @Test
    void onlyItsOwnPlayersReportsOfItsNumberAreItsOwn() {
        final Stroke s = Stroke.pressed(SMITH, 7, 100);
        for (final TraceStep.Act act : List.of(sample(7), new TraceStep.Missed(7), new TraceStep.Pressed(7), new TraceStep.Over(7, StrokeEnd.RELEASED))) {
            assertTrue(hear(s, SMITH, act, 101).isPresent());
            assertEquals(Optional.empty(), hear(s, OTHER, act, 101), "every client counts its own strokes from one: " + act);
            assertEquals(Optional.empty(), hear(s.ended(StrokeEnd.RELEASED), SMITH, act, 101), "it is over: " + act);
        }
        assertEquals(Optional.empty(), hear(s, SMITH, sample(8), 101), "a second press");
    }

    @Test
    void itEndsAsItsPlayerEndsIt() {
        final Stroke.Heard h = hear(Stroke.pressed(SMITH, 1, 100), SMITH, new TraceStep.Over(1, StrokeEnd.INTERRUPTED), 105).orElseThrow();
        assertEquals(Optional.of(StrokeEnd.INTERRUPTED), h.stroke().end());
        assertFalse(h.counts());
    }

    /** The engine looks at a deadline once a tick, and once a second when many wait: what comes after it never counts. */
    @Test
    void nothingCountsFromItsLastTickOn() {
        final Stroke s = Stroke.pressed(SMITH, 1, 100);
        for (final TraceStep.Act act : List.of(sample(1), new TraceStep.Missed(1), new TraceStep.Over(1, StrokeEnd.RELEASED))) {
            assertFalse(hear(s, SMITH, act, 119).orElseThrow().stroke().end().equals(Optional.of(StrokeEnd.OUT_OF_TIME)), "a tick to go: " + act);
            final Stroke.Heard late = hear(s, SMITH, act, 120).orElseThrow();
            assertEquals(Optional.of(StrokeEnd.OUT_OF_TIME), late.stroke().end(), act.toString());
            assertFalse(late.counts(), act.toString());
        }
    }

    @Test
    void aSlipIsNotLookingAway() {
        final TraceStep.Missed miss = new TraceStep.Missed(1);
        Stroke s = after(Stroke.pressed(SMITH, 1, 100), miss, 102);
        assertFalse(hear(s, SMITH, miss, 103).orElseThrow().counts());
        s = after(s, miss, 102 + Stroke.AWAY - 1);
        assertEquals(Optional.empty(), s.end(), "a tick short of it");
        assertEquals(Optional.of(StrokeEnd.LOOKED_AWAY), after(s, miss, 102 + Stroke.AWAY).end(), "counted from the first miss");
        // the line seen in between: from the next miss on
        s = after(after(s, sample(1), 106), miss, 107);
        assertEquals(Optional.empty(), after(s, miss, 107 + Stroke.AWAY - 1).end());
        assertEquals(Optional.of(StrokeEnd.LOOKED_AWAY), after(s, miss, 107 + Stroke.AWAY).end());
    }

    /** A surface's cell out of reach is known for a miss only once the step looks: the line seen again in that report makes up for it, as for a ray that hit nothing. */
    @Test
    void aCellOutOfReachIsASlipLikeAnyOther() {
        final TraceStep.Sample far = TraceStep.Sample.on(1, 40);
        assertEquals(Optional.empty(), TraceStep.nowhere(far.again(true)), "the line is seen again in the same report");
        assertEquals(Optional.of(new TraceStep.Missed(1)), TraceStep.nowhere(far.again(false)));
        assertEquals(Optional.of(new TraceStep.Missed(1)), TraceStep.nowhere(far), "the last of its report");
        assertEquals(far.cell(), far.again(true).cell());
    }

    /** Reports come two or three samples at a time, and late when the client or the line stutters. */
    @Test
    void aMissAfterALongSilenceIsStillOneSlip() {
        final Stroke s = after(Stroke.pressed(SMITH, 1, 100), new TraceStep.Missed(1), 100 + 3 * Stroke.AWAY);
        assertEquals(Optional.empty(), s.end());
        assertEquals(Optional.empty(), after(s, sample(1), 100 + 3 * Stroke.AWAY).off());
    }

    @Test
    void afterARestartNobodyIsBehindIt() {
        final Stroke s = Stroke.pressed(SMITH, 1, 100);
        assertTrue(s.drawnBy(SMITH));
        assertFalse(s.drawnBy(OTHER));
        assertFalse(Stroke.CODEC.parse(JsonOps.INSTANCE, Stroke.CODEC.encodeStart(JsonOps.INSTANCE, s).getOrThrow()).getOrThrow().drawnBy(SMITH));
    }

    @Test
    void theStateKeepsItAndAnOlderOneReadsAsBefore() {
        final TraceStep.State old = new TraceStep.State(List.of(0.5, 1.0, 2.0), List.of(1), List.of((byte) 3), new long[] {9}, 4, 3, 1, 0, 0.2,
                List.of(0.0, 0.0, 0.0), 1, List.of(1.0, 1.0, 1.0));
        final JsonObject plain = TraceStep.State.CODEC.encodeStart(JsonOps.INSTANCE, old).getOrThrow().getAsJsonObject();
        assertFalse(plain.has("stroke"), "a trace of many strokes is stored as it was before 0.16.0: " + plain);
        assertEquals(Optional.empty(), TraceStep.State.CODEC.parse(JsonOps.INSTANCE, plain).getOrThrow().stroke());
        for (final Stroke s : List.of(new Stroke(SMITH, 7, 100, Optional.of(104L), Optional.empty(), false), new Stroke(SMITH, 7, 100, Optional.empty(), Optional.of(StrokeEnd.OUT_OF_TIME), false))) {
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
            assertEquals(e == StrokeEnd.COVERED, e.word().isEmpty(), e.name());
            e.word().ifPresent(w -> assertTrue(lang.contains("\"" + ((TranslatableContents) w.getContents()).getKey() + "\""), e.name()));
        }
    }
}
