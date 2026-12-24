package dev.acemagex.pollard.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import dev.acemagex.pollard.fell.SawStep;
import dev.acemagex.stint.api.ActSource;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** A hold of the saw that ends otherwise than by being let go: never more than sawn to the creak, so whoever goes on still has the choice. */
class HoldTest {

    private static final int WHOLE = Saw.whole(8);
    private static final long PRESSED = 1000;

    private SawStep.State state = new SawStep.State(10, WHOLE, PRESSED, Direction.NORTH, -1);

    /** What the step asks of the engine, with nobody there. */
    @SuppressWarnings("unchecked")
    private StepContext<SawStep.Settings, SawStep.State> at(final long now) {
        return (StepContext<SawStep.Settings, SawStep.State>) Proxy.newProxyInstance(HoldTest.class.getClassLoader(), new Class<?>[] {StepContext.class}, (self, method, args) -> {
            switch (method.getName()) {
                case "now": return now;
                case "player": return Optional.empty();
                case "touch": return null;
                case "state":
                    if (args == null) return state;
                    state = (SawStep.State) args[0];
                    return null;
                default: throw new AssertionError("nothing is asked of the engine but " + method.getName());
            }
        });
    }

    private void isStill(final int done, final String why) {
        assertEquals(done, state.done(), why);
        assertEquals(-1, state.start(), why + ": nobody saws");
    }

    @Test
    void whoeverGoesLeavesWhatTheySawed() {
        new SawStep().left(at(PRESSED + 7));
        isStill(17, "7 ticks more than before");
    }

    @Test
    void goneInTheCreakItIsSawnToTheCreakAndNoFurther() {
        new SawStep().left(at(PRESSED + WHOLE - 11));
        isStill(WHOLE - Saw.CREAKS, "a tick before the hinge is gone");
        assertEquals(Saw.CREAKS, new Saw(state.done(), WHOLE, 0).gone(), "whoever goes on has the whole creak to let go in");
    }

    @Test
    void aHoldBrokenOffIsNoLettingGo() {
        final SawStep step = new SawStep();
        step.act(new StepAct<>(at(PRESSED + WHOLE - 20), SawStep.Hold.BROKEN_OFF, ActSource.SERVER));
        isStill(WHOLE - Saw.CREAKS, "in the creak, where letting go would have made the cut");
    }

    /** What an outcome reads of it: the tool it was cut with only once it is cut, and also after a save. */
    @Test
    void whatItWasCutWithIsToldOnceItIsCut() {
        final SawStep step = new SawStep();
        assertEquals(Set.of(Worked.HINGE), step.numbers(null, state).keySet());
        final SawStep.State cut = new SawStep.State(WHOLE, WHOLE, -1, Direction.NORTH, 0);
        assertEquals(Map.of(Worked.HINGE, 0.0, Worked.FORTUNE, 0.0), step.numbers(null, cut), "an axe with no Fortune is told as well");
        final Tag saved = step.state().codec().encodeStart(NbtOps.INSTANCE, cut).getOrThrow();
        assertEquals(cut, step.state().codec().parse(NbtOps.INSTANCE, saved).getOrThrow());
    }

    /** The server stopped in the middle of a hold: when it runs again the creak is long due, and nobody is there. */
    @Test
    void aHoldThatOutlivedItsServerCountsForNothing() {
        new SawStep().choreographyEnded(at(PRESSED + 1_000_000), ResourceLocation.fromNamespaceAndPath("pollard", "saw/creaks"));
        isStill(10, "what was sawn before that hold");
        assertFalse(state.done() >= WHOLE - Saw.CREAKS);
    }
}
