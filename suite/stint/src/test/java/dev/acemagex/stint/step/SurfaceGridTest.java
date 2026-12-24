package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.AnchorFrame;
import dev.acemagex.heddle.api.AnchorFrames;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.ShapeHit;
import dev.acemagex.stint.api.TraceSurface;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 0.17.0: a surface to trace on, picked by its cells: what the client's ray hits, the server places at the same point. */
class SurfaceGridTest {

    private static final Vec3 MIDDLE = new Vec3(100.5, 64.75, -20.1875);

    private static Vec3 out(final Direction d) {
        return new Vec3(d.getStepX(), d.getStepY(), d.getStepZ());
    }

    private static AnchorFrame.Frame placed(final PickVolume v) {
        return AnchorFrames.posed(AnchorFrames.of((Anchor.Face) v.at()), v.pose().offset(), v.pose().rotation());
    }

    @Test
    void whatARayHitsIsWhereTheServerPlacesIt() {
        for (final Direction side : Direction.values()) {
            final TraceSurface s = new TraceSurface(MIDDLE, side, 3.5, 1.25);
            final PickVolume v = SurfaceGrid.volume(s, PickInput.hold(PickButton.USE));
            final AnchorFrame.Frame frame = placed(v);
            for (final double[] uv : new double[][] {{0.01, 0.01}, {-1.7, -0.6}, {1.7, 0.6}, {1.2, -0.3}}) {
                final Vec3 aim = s.point(uv[0], uv[1]);
                final Vec3 from = AnchorFrames.worldToModel(frame, v.pose().scale(), v.pose().pivot(), aim.add(out(side).scale(2)));
                final Vec3 to = AnchorFrames.worldToModel(frame, v.pose().scale(), v.pose().pivot(), aim.subtract(out(side)));
                final ShapeHit hit = v.shape().clip(from, to).orElseThrow(() -> new AssertionError(side + ": the ray missed"));
                final Vec3 at = SurfaceGrid.at(s, hit.part()).orElseThrow();
                assertTrue(at.distanceTo(aim) <= Math.sqrt(2) / 2 / SurfaceGrid.RESOLUTION + 1e-4, side + ": " + at + " for " + aim);
                assertEquals(0, at.subtract(aim).dot(out(side)), 1e-4, side + ": it lies on the surface");
                assertEquals(0, frame.origin().add(AnchorFrames.directionToWorld(frame, hit.point())).subtract(aim).dot(out(side)), 1e-3, side + ": so does what the ray hits");
                assertTrue(SurfaceGrid.world(s, hit.point()).distanceTo(aim) < 1e-3, side + ": the client's own point");
            }
        }
    }

    @Test
    void nothingBesideItIsHitAndNoOtherCellIsPlaced() {
        final TraceSurface s = new TraceSurface(MIDDLE, Direction.NORTH, 1, 0.5);
        final PickVolume v = SurfaceGrid.volume(s, PickInput.hold(PickButton.USE));
        final AnchorFrame.Frame frame = placed(v);
        final Vec3 beside = s.point(0.6, 0);
        assertTrue(v.shape().clip(AnchorFrames.worldToModel(frame, 1, Vec3.ZERO, beside.add(0, 0, -2)), AnchorFrames.worldToModel(frame, 1, Vec3.ZERO, beside.add(0, 0, 1))).isEmpty());
        assertTrue(SurfaceGrid.at(s, -1).isEmpty());
        assertTrue(SurfaceGrid.at(s, 32 * 16).isEmpty());
        assertTrue(SurfaceGrid.at(s, 32 * 16 - 1).isPresent());
    }

    @Test
    void aTraceTellsTheOneSideItsPathsLieOn() {
        final TraceStep step = new TraceStep(id -> java.util.Optional.empty());
        assertEquals(java.util.Map.of("face", 3.0), step.numbers(null, lying((byte) 3, (byte) 3)));
        assertEquals(java.util.Map.of(), step.numbers(null, lying((byte) 3, (byte) 4)), "round a corner");
        assertEquals(java.util.Map.of(), step.numbers(null, lying((byte) 6)), "on no side it knows");
        assertEquals(java.util.Map.of(), step.numbers(null, TraceStep.State.NONE), "not begun");
    }

    @Test
    void pathsMayBeDrawnAgainUntilSomeOfThemIsTraced() {
        assertTrue(TraceStep.untouched(TraceStep.State.NONE));
        final TraceStep.State s = new TraceStep.State(java.util.List.of(), java.util.List.of(), java.util.List.of(), new long[] {0, 4}, 3, 1, 0, 0, 0, java.util.List.of(), 0, java.util.List.of(), java.util.Optional.empty());
        assertFalse(TraceStep.untouched(s));
    }

    private static TraceStep.State lying(final Byte... sides) {
        return new TraceStep.State(java.util.List.of(), java.util.List.of(), java.util.List.of(sides), new long[0], 0, 0, -1, -1, 0, java.util.List.of(), -1, java.util.List.of(), java.util.Optional.empty());
    }

    @Test
    void aSurfaceHasASize() {
        assertThrows(IllegalArgumentException.class, () -> new TraceSurface(MIDDLE, Direction.UP, 4.5, 1));
        assertThrows(IllegalArgumentException.class, () -> new TraceSurface(MIDDLE, Direction.UP, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new TraceSurface(MIDDLE, Direction.UP, Double.NaN, 1));
    }
}
