package dev.acemagex.pollard.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepView;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What a tree's stint makes of its lean. */
class WorkedTest {

    private static final ResourceLocation TRACE = ResourceLocation.parse("stint:trace");
    private static final double NORTH = Direction.NORTH.get3DDataValue();
    private static final OptionalInt NO_CUT = OptionalInt.empty();

    private static StepView step(final ResourceLocation type, final OptionalDouble score, final Map<String, Double> numbers) {
        return (StepView) Proxy.newProxyInstance(WorkedTest.class.getClassLoader(), new Class<?>[] {StepView.class}, (self, method, args) -> switch (method.getName()) {
            case "type" -> type;
            case "score" -> score;
            case "numbers" -> numbers;
            default -> throw new AssertionError("nobody asks a step for its " + method.getName());
        });
    }

    private static Worked worked(final StepView... steps) {
        return Worked.of((RecordView) Proxy.newProxyInstance(WorkedTest.class.getClassLoader(), new Class<?>[] {RecordView.class}, (self, method, args) -> {
            if (method.getName().equals("steps")) return List.of(steps);
            throw new AssertionError("nobody asks a record for its " + method.getName());
        }));
    }

    private static StepView mark() {
        return step(ResourceLocation.parse("stint:mark"), OptionalDouble.of(1), Map.of());
    }

    private static StepView notch(final double trueness) {
        // the score also counts what was left uncut, which says nothing of how well the notch holds
        return step(TRACE, OptionalDouble.of(0.9 * trueness), Map.of("face", NORTH, "accuracy", trueness));
    }

    private static StepView saw(final double hinge) {
        return step(Worked.SAW, OptionalDouble.empty(), Map.of(Worked.HINGE, hinge));
    }

    @Test
    void itIsReadFromTheStepsThatTellOfIt() {
        assertEquals(new Worked(Optional.empty(), 0, 1, NO_CUT), worked(mark()));
        assertEquals(new Worked(Optional.of(Direction.NORTH), 0, 1, NO_CUT), worked(mark(), step(TRACE, OptionalDouble.empty(), Map.of("face", NORTH))));
        assertEquals(new Worked(Optional.of(Direction.NORTH), 0.8, 0.25, NO_CUT), worked(mark(), notch(0.8), saw(0.25)));
        assertEquals(new Worked(Optional.of(Direction.NORTH), 0.8, 1, NO_CUT), worked(mark(), notch(0.8), step(Worked.SAW, OptionalDouble.empty(), Map.of())), "a back cut not begun");
        assertEquals(OptionalInt.of(3), worked(mark(), step(Worked.SAW, OptionalDouble.of(1), Map.of(Worked.HINGE, 0.2, Worked.FORTUNE, 3.0))).fortune());
        // paths that lie on no one side, or on the ground, are no notch
        assertEquals(new Worked(Optional.empty(), 0, 1, NO_CUT), worked(step(TRACE, OptionalDouble.of(1), Map.of())));
        assertEquals(Optional.empty(), worked(step(TRACE, OptionalDouble.of(1), Map.of("face", 1.0))).notch());
    }

    @Test
    void theHingeSteersTheFallAndWithoutItTheLeanDoes() {
        final Lean east = new Lean(5, 1, 0);
        assertEquals(Direction.EAST, worked(mark(), notch(0), saw(0.1)).falls(east), "a rough notch does not hold 5 degrees");
        assertEquals(Direction.NORTH, worked(mark(), notch(1), saw(0.1)).falls(east), "a true one does");
        assertEquals(Direction.EAST, worked(mark(), notch(1), saw(0)).falls(east), "with no hinge nothing does");
        assertEquals(Direction.EAST, worked(mark()).falls(east), "nor without a notch");
    }

    @Test
    void wedgesAreForATreeThatLeansAwayAndStillHasItsHinge() {
        final Lean south = new Lean(6, 0, 1);
        assertEquals(4, worked(mark(), notch(1), saw(0.1)).wedges(south));
        assertEquals(0, worked(mark(), notch(1), saw(0)).wedges(south));
        assertEquals(0, worked(mark()).wedges(south));
        assertEquals(0, worked(mark(), notch(1), saw(0.1)).wedges(new Lean(6, 0, -1)));
    }

    /** A hinge that let the tree down over a notch makes sound wood, a notch true to its lines clear wood; and nothing else does. */
    @Test
    void theHingeAndTheNotchMakeTheWood() {
        assertEquals(Soundness.CLEAR, Soundness.of(worked(mark(), notch(1), saw(0.1))));
        assertEquals(Soundness.CLEAR, Soundness.of(worked(mark(), notch(Soundness.TRUE), saw(0.01))));
        assertEquals(Soundness.SOUND, Soundness.of(worked(mark(), notch(Soundness.TRUE - 0.01), saw(0.1))));
        assertEquals(Soundness.SOUND, Soundness.of(worked(mark(), notch(0), saw(0.1))));
        assertEquals(Soundness.PLAIN, Soundness.of(worked(mark(), notch(1), saw(0))), "sawn right through");
        assertEquals(Soundness.PLAIN, Soundness.of(worked(mark(), saw(0.1))), "no notch");
        assertEquals(Soundness.PLAIN, Soundness.of(Worked.NOTHING), "felled by a command");
    }
}
