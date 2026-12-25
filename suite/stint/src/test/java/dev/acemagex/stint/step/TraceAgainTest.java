package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.TracePathSource;
import dev.acemagex.stint.api.TracePoint;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 0.23.0: a trace whose source goes by where the player stands, taken up again: drawn afresh until some of it is traced, and what is traced never lost. */
class TraceAgainTest {

    private static final ResourceLocation SOURCE = ResourceLocation.parse("mypack:from_here");

    /** A source that gives a path this high up, or none. */
    private static final class FromHere implements TracePathSource {
        private final boolean again;
        private double up;
        private boolean none;

        private FromHere(final boolean again) {
            this.again = again;
        }

        @Override
        public DataResult<Object> settings(final JsonObject json) {
            return DataResult.success(this);
        }

        @Override
        public List<List<TracePoint>> paths(final StepContext<?, ?> ctx, final Object settings) {
            return none ? List.of() : List.of(List.of(new TracePoint(new Vec3(0, up, 0), Vec3.ZERO), new TracePoint(new Vec3(1, up, 0), Vec3.ZERO)));
        }

        @Override
        public boolean againUntilTraced(final Object settings) {
            return again;
        }

        @Override
        public boolean passesWithoutPaths(final Object settings) {
            return true;
        }
    }

    /** A trace of that source on one block, its context standing in for the engine's. */
    private static final class Traced {
        private final FromHere source;
        private final TraceStep step;
        private final StepContext<TraceStep.Settings, TraceStep.State> ctx;
        private TraceStep.State state = TraceStep.State.NONE;
        private boolean passed;

        @SuppressWarnings("unchecked")
        private Traced(final boolean again) {
            source = new FromHere(again);
            step = new TraceStep(id -> Optional.of(source));
            final Target target = new Target(TargetIdentity.of(SOURCE, Level.OVERWORLD, new TargetId.AtBlock(BlockPos.ZERO)), List.of(BlockPos.ZERO));
            final RecordView record = (RecordView) Proxy.newProxyInstance(RecordView.class.getClassLoader(), new Class<?>[] {RecordView.class}, (self, method, args) -> switch (method.getName()) {
                case "target" -> target;
                case "identity" -> target.identity();
                default -> throw new UnsupportedOperationException(method.getName());
            });
            final TraceStep.Settings settings = new TraceStep.Settings(SOURCE, source, 0.06, 0.9, TraceStep.Look.DEFAULT, OptionalInt.empty());
            ctx = (StepContext<TraceStep.Settings, TraceStep.State>) Proxy.newProxyInstance(StepContext.class.getClassLoader(), new Class<?>[] {StepContext.class}, (self, method, args) -> {
                switch (method.getName()) {
                    case "settings": return settings;
                    case "record": return record;
                    case "step": return "trace";
                    case "touch": return null;
                    case "passUnscored":
                        passed = true;
                        return null;
                    case "state":
                        if (args == null) return state;
                        state = (TraceStep.State) args[0];
                        return null;
                    default: throw new UnsupportedOperationException(method.getName());
                }
            });
            step.begin(ctx);
        }

        private double height() {
            return state.points().get(1);
        }

        private void takenUpFrom(final double up) {
            source.up = up;
            step.resumed(ctx);
        }

        private void traced(final long... covered) {
            state = new TraceStep.State(state.points(), state.counts(), state.faces(), covered, 3, 1, 0, 0, 0, List.of(), 0, List.of(), Optional.empty(), state.surface());
        }
    }

    @Test
    void itIsDrawnAfreshUntilSomeOfItIsTraced() {
        final Traced t = new Traced(true);
        t.takenUpFrom(0.5);
        assertEquals(0.5, t.height(), "nothing was traced");
        t.traced(0, 0);
        t.takenUpFrom(0.25);
        assertEquals(0.25, t.height(), "a stroke beside it traced nothing");
        t.traced(0, 4);
        final TraceStep.State before = t.state;
        t.takenUpFrom(0.75);
        assertSame(before, t.state, "what is traced stays, and the path with it");
    }

    @Test
    void aStrokeThatIsItsOnlyOneKeepsThePathsItBeganOn() {
        final TraceStep.State begun = new Traced(true).state;
        assertTrue(TraceStep.fresh(begun));
        assertFalse(TraceStep.fresh(begun.with(Stroke.pressed(new UUID(1, 2), 1, 100))), "it was pressed, though nothing is traced yet");
    }

    @Test
    void anyOtherSourcesPathsStayAsTheStepBegan() {
        final Traced t = new Traced(false);
        final TraceStep.State before = t.state;
        t.takenUpFrom(0.5);
        assertSame(before, t.state);
    }

    @Test
    void takenUpWhereThereIsNoneTheOldPathsStayAndNothingIsGivenAway() {
        final Traced t = new Traced(true);
        final TraceStep.State before = t.state;
        t.source.none = true;
        t.takenUpFrom(0.5);
        assertSame(before, t.state);
        assertEquals(false, t.passed, "it passed though its paths still lie there");
    }
}
