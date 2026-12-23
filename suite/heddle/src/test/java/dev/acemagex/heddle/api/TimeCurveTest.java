package dev.acemagex.heddle.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

/** 0.23.0: curves over the two clocks. */
class TimeCurveTest {

    /** Iron at 1,200 degrees in a room of 20. */
    private static final CurveShape COOLING = new CurveShape.Approach(1200, 20, 600);
    private static final CurveShape STEPS = new CurveShape.Points(List.of(
            new CurveShape.Point(100, 0), new CurveShape.Point(200, 10), new CurveShape.Point(300, 0, Ease.IN_CUBIC)));
    /** Its value is the ticks that have passed, exactly: a power of two loses nothing. */
    private static final CurveShape COUNTING = new CurveShape.Points(List.of(new CurveShape.Point(0, 0), new CurveShape.Point(0x1p40, 0x1p40)));

    // ---------- the shapes ----------

    @Test
    void anApproachSlowsDownTowardsItsEnd() {
        assertEquals(1200, COOLING.at(0));
        assertEquals(1200, COOLING.at(-50), "nothing happens before it begins");
        assertEquals(20 + 1180 / Math.E, COOLING.at(600), 1.0E-9);
        assertTrue(COOLING.at(6000) > 20);
        assertEquals(20, COOLING.at(1.0E9));
        final CurveShape warming = new CurveShape.Approach(20, 1200, 600);
        assertEquals(1220, COOLING.at(777) + warming.at(777), 1.0E-9, "up is down turned over");
    }

    @Test
    void anApproachBegunAnewFromItsValueRunsOnAsBefore() {
        final CurveShape again = new CurveShape.Approach(COOLING.at(250), 20, 600);
        for (int t = 0; t < 3000; t += 37) assertEquals(COOLING.at(250 + t), again.at(t), 1.0E-9);
    }

    @Test
    void pointsAreJoinedByTheirEases() {
        assertEquals(0, STEPS.at(-5));
        assertEquals(0, STEPS.at(100));
        assertEquals(2.5, STEPS.at(125), 1.0E-12);
        assertEquals(10, STEPS.at(200));
        assertEquals(10 - 10 * 0.125, STEPS.at(250), 1.0E-12, "the ease is the later point's");
        assertEquals(0, STEPS.at(300));
        assertEquals(0, STEPS.at(1.0E9));
        final CurveShape one = new CurveShape.Points(List.of(new CurveShape.Point(40, 7)));
        assertEquals(7, one.at(0));
        assertEquals(7, one.at(40));
        assertEquals(7, one.at(41));
        assertEquals(9, new CurveShape.Points(List.of(new CurveShape.Point(0, 4), new CurveShape.Point(10, 9))).at(11), "level after the last");
    }

    @Test
    void aShapeThatMeansNothingIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new CurveShape.Approach(1, 2, 0));
        assertThrows(IllegalArgumentException.class, () -> new CurveShape.Approach(1, 2, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new CurveShape.Approach(1, 2, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> new CurveShape.Approach(Double.NaN, 2, 1));
        assertThrows(IllegalArgumentException.class, () -> new CurveShape.Approach(1, Double.NEGATIVE_INFINITY, 1));
        assertThrows(IllegalArgumentException.class, () -> new CurveShape.Approach(1.0E308, -1.0E308, 600), "too far apart to subtract");
        assertThrows(IllegalArgumentException.class, () -> new CurveShape.Points(List.of(new CurveShape.Point(0, 1.0E308), new CurveShape.Point(10, -1.0E308))));
        assertThrows(IllegalArgumentException.class, () -> new CurveShape.Points(List.of()));
        assertThrows(IllegalArgumentException.class, () -> new CurveShape.Points(List.of(new CurveShape.Point(5, 1), new CurveShape.Point(5, 2))));
        assertThrows(IllegalArgumentException.class, () -> new CurveShape.Point(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> new CurveShape.Point(Double.NaN, 0));
        assertThrows(IllegalArgumentException.class, () -> new CurveShape.Point(0, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> new CurveShape.Points(many(CurveShape.Points.MOST + 1)));
        assertEquals(CurveShape.Points.MOST, new CurveShape.Points(many(CurveShape.Points.MOST)).points().size());
        assertThrows(IllegalArgumentException.class, () -> new TimeCurve(TimeClock.GAME, 0, -1, COOLING));
    }

    private static List<CurveShape.Point> many(final int n) {
        final List<CurveShape.Point> out = new ArrayList<>();
        for (int i = 0; i < n; i++) out.add(new CurveShape.Point(i, i));
        return out;
    }

    // ---------- the clocks ----------

    @Test
    void aCurveIsWorkedOutFromItsClock() {
        final TimeCurve c = TimeCurve.from(TimeClock.GAME, 5000, COOLING);
        assertEquals(1200, c.value(5000));
        assertEquals(COOLING.at(600), c.value(5600));
        assertEquals(COOLING.at(600.25), c.value(5600, 0.25F), "a frame between two ticks");
        assertEquals(1200, c.value(4990), "a client whose clock is a little behind sees its beginning");
        final TimeCurve half = new TimeCurve(TimeClock.GAME, 5000, 40, COUNTING);
        assertEquals(40, half.value(4999, 0.75F), "and no trembling there");
        assertEquals(40.75, half.value(5000, 0.75F));
    }

    /** A float holds whole ticks up to 2^24, about ten days of play; after that the clock would go in steps. */
    @Test
    void anOldWorldIsDrawnAsSmoothlyAsANewOne() {
        final TimeCurve c = TimeCurve.from(TimeClock.GAME, 100_000_001L, COUNTING);
        assertEquals(2, c.value(100_000_003L, 0));
        assertEquals(2.25, c.value(100_000_003L, 0.25F));
        assertEquals(2.75, c.value(100_000_003L, 0.75F));
    }

    @Test
    void theFarEndsOfTheClockAreNoTrouble() {
        assertEquals(Long.MAX_VALUE, TimeClock.elapsed(Long.MIN_VALUE, 5));
        assertEquals(0, TimeClock.elapsed(Long.MAX_VALUE, Long.MIN_VALUE + 10));
        final TimeCurve old = new TimeCurve(TimeClock.GAME, 0, Long.MAX_VALUE, COOLING);
        assertEquals(20, old.value(10));
        assertEquals(old.value(10), old.settled(10).value(10));
        final TimeCurve early = new TimeCurve(TimeClock.GAME, Long.MIN_VALUE, 3, COOLING);
        assertEquals(early.value(10), early.settled(10).value(10));
    }

    @Test
    void settlingOnAClockThatRunsForwardsChangesNoValue() {
        final TimeCurve never = TimeCurve.from(TimeClock.GAME, 5000, COOLING);
        TimeCurve often = never;
        for (long now = 5000; now < 9000; now += 7) {
            often = often.settled(now);
            assertEquals(never.value(now), often.value(now));
            assertEquals(never.value(now + 90), often.value(now + 90));
        }
    }

    @Test
    void whatWasNotSettledIsLostWhenTheDayIsSetBack() {
        final TimeCurve c = new TimeCurve(TimeClock.DAY, 50_000, 700, COUNTING);
        assertEquals(48_700, c.value(98_000));
        assertEquals(700, c.value(1000), "as it was when last settled, and no less");
        assertEquals(3700, c.value(53_000));
    }

    @Test
    void aDaySetBackTakesNothingFromASettledCurveWhichGoesOn() {
        final TimeCurve c = TimeCurve.from(TimeClock.DAY, 30_000, COUNTING);
        final TimeCurve before = c.settled(34_000);
        assertEquals(4000, before.value(34_000));
        // the command sets the morning again
        assertEquals(4000, before.value(24_000));
        assertEquals(4000, before.value(33_999), "it stands still while the clock is behind");
        final TimeCurve after = before.settled(24_000);
        assertEquals(4000, after.value(24_000));
        assertEquals(4100, after.value(24_100));
        assertEquals(10_000, after.value(30_000));
    }

    @Test
    void aDayCounterThatStartsOverIsADaySetBack() {
        final long most = 2_147_328_000L;
        final TimeCurve c = TimeCurve.from(TimeClock.DAY, most - 100, COUNTING).settled(most - 1);
        assertEquals(99, c.value(0));
        assertEquals(149, c.settled(0).value(50));
    }

    @Test
    void sleepAndASlowDayCountWhatTheDaySays() {
        TimeCurve c = TimeCurve.from(TimeClock.DAY, 0, COUNTING);
        long day = 0;
        // half speed: every other tick; then a night asleep, up to 55 a tick
        for (int t = 0; t < 1000; t++) {
            if (t % 2 == 0) day++;
            c = c.settled(day);
        }
        for (int t = 0; t < 200; t++) {
            day += 1 + t % 55;
            if (t % 3 == 0) c = c.settled(day);
        }
        assertEquals(day, c.value(day));
    }

    @Test
    void elapsedIsNeverLessThanNone() {
        assertEquals(40, TimeClock.elapsed(60, 100));
        assertEquals(0, TimeClock.elapsed(100, 60));
    }

    /** Math.pow may differ in its last bit from one machine to the next; a product may not. */
    @Test
    void theEasesAreProducts() {
        for (int i = 0; i <= 1000; i++) {
            final double t = i / 1000.0, u = 1 - t, v = -2 * t + 2;
            assertEquals(1 - u * u * u, Ease.OUT_CUBIC.apply(t));
            assertEquals(t < 0.5 ? 4 * (t * t * t) : 1 - v * v * v / 2, Ease.IN_OUT_CUBIC.apply(t));
        }
    }

    // ---------- saved and sent ----------

    private static List<TimeCurve> some() {
        return List.of(TimeCurve.from(TimeClock.GAME, 123_456_789_012L, COOLING), new TimeCurve(TimeClock.DAY, 24_000, 77, STEPS),
                new TimeCurve(TimeClock.DAY, 0, 0, new CurveShape.Approach(-0.1, 1.0 / 3, 1.0E-3)));
    }

    @Test
    void aSavedCurveIsTheSame() {
        for (final TimeCurve c : some()) {
            assertEquals(c, TimeCurve.CODEC.parse(NbtOps.INSTANCE, TimeCurve.CODEC.encodeStart(NbtOps.INSTANCE, c).getOrThrow()).getOrThrow());
            assertEquals(c, TimeCurve.CODEC.parse(JsonOps.INSTANCE, TimeCurve.CODEC.encodeStart(JsonOps.INSTANCE, c).getOrThrow()).getOrThrow());
        }
    }

    /** What a client works out from the sent form is what the server does, to the last bit. */
    @Test
    void bothSidesSeeTheSameValue() {
        for (final TimeCurve c : some()) {
            final ByteBuf b = Unpooled.buffer();
            TimeCurve.STREAM_CODEC.encode(b, c);
            final TimeCurve sent = TimeCurve.STREAM_CODEC.decode(b);
            assertEquals(0, b.readableBytes());
            assertEquals(c, sent);
            for (int t = -10; t < 2000; t++) assertEquals(Double.doubleToRawLongBits(c.value(c.at() + t, 0.35F)), Double.doubleToRawLongBits(sent.value(sent.at() + t, 0.35F)));
        }
    }

    @Test
    void theStoredFormIsTheDocumentedOne() {
        assertEquals(TimeCurve.from(TimeClock.GAME, 5000, COOLING), read(TimeCurve.CODEC,
                "{'clock':'game','at':5000,'shape':{'type':'approach','from':1200,'to':20,'slow':600}}"));
        assertEquals(new TimeCurve(TimeClock.DAY, 24_000, 77, STEPS), read(TimeCurve.CODEC,
                "{'clock':'day','at':24000,'done':77,'shape':{'type':'points','points':[{'after':100,'value':0},{'after':200,'value':10},{'after':300,'value':0,'ease':'in_cubic'}]}}"));
    }

    private static <T> T read(final Codec<T> codec, final String json) {
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(json.replace('\'', '"'))).getOrThrow();
    }

    @Test
    void aBadSavedCurveIsAnErrorAndNotAnException() {
        for (final String bad : List.of(
                "{'clock':'moon','at':5000,'shape':{'type':'approach','from':1200,'to':20,'slow':600}}",
                "{'clock':'game','at':5000,'shape':{'type':'approach','from':1200,'to':20,'slow':0}}",
                "{'clock':'game','at':5000,'done':-1,'shape':{'type':'approach','from':1200,'to':20,'slow':600}}",
                "{'clock':'game','at':5000,'shape':{'type':'spline','points':[{'after':0,'value':1}]}}",
                "{'clock':'game','at':5000,'shape':{'type':'points','points':[]}}",
                "{'clock':'game','at':5000,'shape':{'type':'points','points':[{'after':9,'value':0},{'after':3,'value':0}]}}",
                "{'clock':'game','at':5000,'shape':{'type':'approach','from':1e308,'to':-1e308,'slow':600}}",
                "{'clock':'game','at':5000}")) {
            assertTrue(TimeCurve.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(bad.replace('\'', '"'))).error().isPresent(), bad);
        }
        assertTrue(CurveShape.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"type\":\"approach\",\"from\":1,\"to\":2,\"slow\":-1}")).error().isPresent());
        assertFalse(CurveShape.CODEC.encodeStart(JsonOps.INSTANCE, STEPS).error().isPresent());
    }

    @Test
    void aBadSentCurveEndsTheMessage() {
        final ByteBuf unknown = Unpooled.buffer().writeByte(9);
        assertThrows(IllegalArgumentException.class, () -> CurveShape.STREAM_CODEC.decode(unknown));
        final ByteBuf many = Unpooled.buffer().writeByte(1).writeByte(CurveShape.Points.MOST + 1);
        assertThrows(IllegalArgumentException.class, () -> CurveShape.STREAM_CODEC.decode(many));
    }
}
