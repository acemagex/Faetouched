package dev.acemagex.stint.replay;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.acemagex.stint.api.Measure;
import dev.acemagex.stint.link.LinkStep;
import dev.acemagex.stint.step.CarveStep;
import dev.acemagex.stint.step.TraceStep;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 0.32.0: work is done at a rate of its own, whatever its player's hand did meanwhile, and inside the time it has. The golem rows do it in a world. */
class TimingTest {

    private static final ResourceLocation CRAFT = ResourceLocation.parse("test:craft");
    private static final Pace SLOW = new Pace(TraceStep.ID, Optional.empty(), 40, 10);

    private static TraceStep.Settings trace(final OptionalInt within) {
        return new TraceStep.Settings(CRAFT, null, 0.06, 0.95, null, within);
    }

    /** Half a block down in steps of this size. */
    private static List<TraceStep.Act> line(final int stroke, final int samples) {
        final List<TraceStep.Act> out = new ArrayList<>();
        for (int i = 0; i <= samples; i++) out.add(new TraceStep.Sample(stroke, new Vec3(0, 1 - 0.5 * i / samples, 0)));
        return out;
    }

    private static int[] gaps(final List<TraceStep.Act> acts, final OptionalInt within, final int next, final OptionalLong left) {
        return Timing.gaps(new TraceForm().measure(trace(within), acts), SLOW, within, next, left);
    }

    private static int sum(final int[] gaps) {
        return Arrays.stream(gaps).sum();
    }

    @Test
    void aLineTakesAsLongHoweverItWasDrawn() {
        // half a block: 10 ticks to set to, 20 to draw
        final int[] quick = gaps(line(1, 5), OptionalInt.empty(), 0, OptionalLong.empty());
        assertEquals(10, quick[0]);
        assertEquals(30, sum(quick));
        // in many samples, at less than a tick each: none is lost or added in the rounding
        assertEquals(30, sum(gaps(line(1, 61), OptionalInt.empty(), 0, OptionalLong.empty())));
        // the hand stood still for 100 ticks in the middle, and off the line for a while
        final List<TraceStep.Act> dawdled = new ArrayList<>(line(1, 5));
        dawdled.addAll(3, Collections.nCopies(100, dawdled.get(2)));
        dawdled.addAll(3, Collections.nCopies(3, new TraceStep.Missed(1)));
        assertEquals(30, sum(gaps(dawdled, OptionalInt.empty(), 0, OptionalLong.empty())));
        // a second stroke: the hand sets to again
        final List<TraceStep.Act> two = new ArrayList<>(line(1, 5));
        two.addAll(line(2, 5));
        final int[] both = gaps(two, OptionalInt.empty(), 0, OptionalLong.empty());
        assertEquals(60, sum(both));
        assertEquals(10, both[6]);
    }

    @Test
    void aStrokeIsDoneWellInsideItsTime() {
        final List<TraceStep.Act> acts = new ArrayList<>(line(1, 10));
        acts.add(0, new TraceStep.Pressed(1));
        final int[] free = gaps(acts, OptionalInt.of(100), 0, OptionalLong.empty());
        assertEquals(10, free[0]);
        assertEquals(20, sum(free) - free[0]);
        // 16 ticks for a line that takes 20: it is drawn in 12
        final int[] tight = gaps(acts, OptionalInt.of(16), 0, OptionalLong.empty());
        assertEquals(10, tight[0]);
        assertEquals(12, sum(tight) - tight[0]);
    }

    @Test
    void aStepIsDoneWellInsideWhatIsLeftOfItsTime() {
        final List<TraceStep.Act> acts = line(1, 10);
        assertEquals(30, sum(gaps(acts, OptionalInt.empty(), 0, OptionalLong.of(1_000))));
        assertEquals(15, sum(gaps(acts, OptionalInt.empty(), 0, OptionalLong.of(20))));
        // half drawn, and 8 ticks left: the other half in 6
        final int[] late = gaps(acts, OptionalInt.empty(), 6, OptionalLong.of(8));
        assertEquals(6, sum(Arrays.copyOfRange(late, 6, late.length)), 1);
        assertEquals(0, sum(Arrays.copyOfRange(gaps(acts, OptionalInt.empty(), 6, OptionalLong.of(-3)), 7, 11)));
    }

    /** A stroke that ended because its player looked away ends so again: the server counts the ticks between the first miss and the last. */
    @Test
    void whoLookedAwayLooksAwayForAsLongAsThatTakes() {
        final List<TraceStep.Act> acts = new ArrayList<>(line(1, 5));
        acts.addAll(Collections.nCopies(3, new TraceStep.Missed(1)));
        assertEquals(List.of(0, 0, 4), new TraceForm().measure(trace(OptionalInt.of(60)), acts).subList(6, 9).stream().map(Measure::waits).toList());
        final int[] gaps = gaps(acts, OptionalInt.of(60), 0, OptionalLong.empty());
        assertEquals(4, gaps[7] + gaps[8]);
        // and in the middle of the work, where another stroke followed
        acts.addAll(line(2, 5));
        assertEquals(4, gaps(acts, OptionalInt.of(60), 0, OptionalLong.empty())[8]);
    }

    @Test
    void linksAreCountedByHowManyAreNewlyClosed() {
        final var form = new LinkStep().recorded().orElseThrow();
        assertEquals(List.of(2.0, 0.0, 3.0), form.measure(null, List.of(new LinkStep.To(2), new LinkStep.To(2), new LinkStep.To(5))).stream().map(Measure::work).toList());
    }

    private static Pace read(final String json) {
        return Pace.read(JsonParser.parseString(json));
    }

    private static void refused(final String says, final String json) {
        final String why = assertThrows(IllegalArgumentException.class, () -> read(json)).getMessage();
        assertTrue(why.contains(says), why);
    }

    @Test
    void aPaceFileIsReadOrSaysWhatIsWrong() {
        assertEquals(new Pace(TraceStep.ID, Optional.of(CRAFT), 2.5, 7), read("{ \"format\": 1, \"step\": \"stint:trace\", \"sequence\": \"test:craft\", \"ticks\": 2.5, \"between\": 7 }"));
        assertEquals(new Pace(TraceStep.ID, Optional.empty(), 3, 0), read("{ \"format\": 1, \"step\": \"stint:trace\", \"ticks\": 3 }"));
        refused("no key \"speed\"", "{ \"format\": 1, \"step\": \"stint:trace\", \"ticks\": 3, \"speed\": 2 }");
        refused("format 2", "{ \"format\": 2, \"step\": \"stint:trace\", \"ticks\": 3 }");
        refused("\"step\"", "{ \"format\": 1, \"step\": \"trace\", \"ticks\": 3 }");
        refused("\"ticks\"", "{ \"format\": 1, \"step\": \"stint:trace\", \"ticks\": 0 }");
        refused("\"ticks\"", "{ \"format\": 1, \"step\": \"stint:trace\" }");
        refused("\"between\"", "{ \"format\": 1, \"step\": \"stint:trace\", \"ticks\": 3, \"between\": 1.5 }");
    }

    @Test
    void aCraftsOwnPaceGoesBeforeItsKindOfWorks() {
        final Pace all = new Pace(TraceStep.ID, Optional.empty(), 40, 10);
        final Pace own = new Pace(TraceStep.ID, Optional.of(CRAFT), 20, 10);
        final ResourceLocation other = ResourceLocation.parse("test:other");
        assertEquals(own, PaceFiles.among(List.of(all, own), TraceStep.ID, CRAFT));
        assertEquals(all, PaceFiles.among(List.of(own, all), TraceStep.ID, other));
        assertEquals(Pace.plain(CarveStep.ID), PaceFiles.among(List.of(own, all), CarveStep.ID, CRAFT));
    }

    @Test
    void theShippedFilesAreReadAndEachIsForItsOwnStep() throws IOException {
        final Path folder = Path.of(System.getProperty("stint.sources")).resolveSibling("resources").resolve("data/stint/stint/pace");
        for (final var e : java.util.Map.of("trace", TraceStep.ID, "carve", CarveStep.ID, "link", LinkStep.ID).entrySet()) {
            assertEquals(e.getValue(), read(Files.readString(folder.resolve(e.getKey() + ".json"))).step());
        }
    }
}
