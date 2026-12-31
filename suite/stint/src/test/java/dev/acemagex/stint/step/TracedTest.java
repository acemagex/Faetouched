package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.acemagex.stint.api.TracePoint;
import dev.acemagex.stint.api.Traced;
import dev.acemagex.stint.api.Traced.Stretch;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 0.30.0: what is traced, told apart from where it lies, and a trace that begins with it. */
class TracedTest {

    private static final double TOLERANCE = 0.06;

    /** Two paths from here: one of a block and a corner, one of 0.75: 17 stations and 13. */
    private static List<List<TracePoint>> paths(final double x) {
        return List.of(List.of(point(x, 0), point(x + 0.5, 0), point(x + 0.5, 0.5)), List.of(point(x, 1), point(x + 0.75, 1)));
    }

    private static TracePoint point(final double x, final double y) {
        return new TracePoint(new Vec3(x, y, 0), Vec3.ZERO);
    }

    private static TraceStep.State laid(final double x, final Traced before) {
        return TraceStep.State.laid(Line.Flat.of(paths(x)), Optional.empty(), before, TOLERANCE);
    }

    @Test
    void whatIsToldLiesTheSameOnPathsElsewhere() {
        final Tracing.Layout layout = Tracing.layout(laid(0, Traced.NONE).paths(), TOLERANCE);
        final BitSet covered = new BitSet();
        covered.set(0, 4);
        covered.set(9, 11);
        covered.set(layout.total() - 1);
        final Traced told = new Traced(Tracing.told(layout, covered), 10, 9);
        assertEquals(3, told.stretches().size(), "a gap parts two stretches: " + told);
        assertEquals(new Stretch(0, 0, 4 * TOLERANCE), told.stretches().get(0));
        assertEquals(0.75, told.stretches().get(2).to(), 1e-9, "the last station ends with its path");

        final TraceStep.State there = laid(200, told);
        assertEquals(covered, BitSet.valueOf(there.covered()));
        assertEquals(told, there.traced(TOLERANCE));
        assertEquals(told, there.moved(new Vec3i(0, 5, 0)).traced(TOLERANCE), "nor does a piece put down elsewhere change it");
        assertEquals((double) covered.cardinality() / layout.total(), there.given(), 1e-9);

        final TraceStep.State saved = TraceStep.State.CODEC.parse(JsonOps.INSTANCE, TraceStep.State.CODEC.encodeStart(JsonOps.INSTANCE, there).getOrThrow()).getOrThrow();
        assertEquals(there.given(), saved.given(), 1e-9, "a restart keeps what it began with");
        assertEquals(told, saved.traced(TOLERANCE));
    }

    @Test
    void otherStationsThanItWasToldByDoNoHarm() {
        final Traced half = new Traced(List.of(new Stretch(0, 0, 0.5)), 5, 5);
        for (final double tolerance : new double[] {0.03, 0.06, 0.1, 0.25}) {
            final Tracing.Layout layout = Tracing.layout(laid(0, Traced.NONE).paths(), tolerance);
            assertEquals(0.5, Tracing.covered(layout, half.stretches()).cardinality() * tolerance, tolerance, "at " + tolerance);
        }
    }

    @Test
    void aStretchOfAPathThatIsGoneIsLeftOut() {
        assertEquals(0, laid(0, new Traced(List.of(new Stretch(2, 0, 1)), 5, 5)).given());
        assertEquals(1.0 / 30, laid(0, new Traced(List.of(new Stretch(0, 0.96, 50)), 5, 5)).given(), 1e-9, "one past its path's end ends with it");
    }

    @Test
    void itsNumbersSayWhatItBeganWith() {
        final TraceStep step = new TraceStep(id -> Optional.empty());
        final TraceStep.Settings settings = new TraceStep.Settings(ResourceLocation.parse("mypack:seam"), "", TOLERANCE, 0.95, TraceStep.Look.DEFAULT, OptionalInt.empty());
        final Map<String, Double> numbers = step.numbers(settings, laid(0, new Traced(List.of(new Stretch(0, 0, 0.6)), 10, 5)));
        assertEquals(10.0 / 30, numbers.get(TraceStep.GIVEN), 1e-9);
        assertEquals(0.5, numbers.get("accuracy"), 1e-9, "what went astray before still counts");
        assertFalse(step.numbers(settings, laid(0, Traced.NONE)).containsKey(TraceStep.GIVEN), "one begun afresh does not tell it");
    }

    @Test
    void itIsSavedAndABadFileIsRefused() {
        final Traced t = new Traced(List.of(new Stretch(0, 0, 0.24), new Stretch(1, 0.1, 0.7)), 12, 11);
        assertEquals(t, Traced.CODEC.parse(JsonOps.INSTANCE, Traced.CODEC.encodeStart(JsonOps.INSTANCE, t).getOrThrow()).getOrThrow());
        assertEquals(Traced.NONE, Traced.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
        for (final String bad : List.of("{\"stretches\":[0,1],\"samples\":1,\"on\":1}", "{\"stretches\":[0,1,0.5],\"samples\":1,\"on\":1}", "{\"stretches\":[-1,0,1],\"samples\":1,\"on\":1}",
                "{\"stretches\":[0,0,1]}", "{\"samples\":1,\"on\":2}")) {
            assertTrue(Traced.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(bad)).isError(), bad);
        }
        assertThrows(IllegalArgumentException.class, () -> new Stretch(0, Double.NaN, 1));
    }
}
