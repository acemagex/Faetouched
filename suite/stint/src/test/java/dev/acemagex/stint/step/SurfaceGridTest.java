package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

/** 0.23.0: a surface to trace on, picked by its cells: what the client's ray hits, the server places at the same point. */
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
        for (final Direction side : Direction.values()) whatARayHits(side, new TraceSurface(MIDDLE, side, 3.5, 1.25), 1, SurfaceGrid.RESOLUTION);
    }

    /** 0.31.0: a staff's side is two cells of a log wide: its line is picked four times finer. */
    @Test
    void aNarrowSurfaceHasFinerCells() {
        for (final Direction side : Direction.values()) whatARayHits(side, new TraceSurface(MIDDLE, side, 0.125, 1), 0.03, 4 * SurfaceGrid.RESOLUTION);
        assertEquals(SurfaceGrid.RESOLUTION, SurfaceGrid.fineness(new TraceSurface(MIDDLE, Direction.UP, 0.5, 0.5)));
        assertEquals(8 * SurfaceGrid.RESOLUTION, SurfaceGrid.fineness(new TraceSurface(MIDDLE, Direction.UP, 0.125, 0.25)));
    }

    private static void whatARayHits(final Direction side, final TraceSurface s, final double part, final double fine) {
        final PickVolume v = SurfaceGrid.volume(s, PickInput.hold(PickButton.USE));
        final AnchorFrame.Frame frame = placed(v);
        for (final double[] uv : new double[][] {{0.01, 0.01}, {-1.7, -0.6}, {1.7, 0.6}, {1.2, -0.3}}) {
            final Vec3 aim = s.point(uv[0] * part, uv[1] * part);
            final Vec3 from = AnchorFrames.worldToModel(frame, v.pose().scale(), v.pose().pivot(), aim.add(out(side).scale(2)));
            final Vec3 to = AnchorFrames.worldToModel(frame, v.pose().scale(), v.pose().pivot(), aim.subtract(out(side)));
            final ShapeHit hit = v.shape().clip(from, to).orElseThrow(() -> new AssertionError(side + ": the ray missed"));
            final Vec3 at = SurfaceGrid.at(s, hit.part()).orElseThrow();
            assertTrue(at.distanceTo(aim) <= Math.sqrt(2) / 2 / fine + 1e-4, side + ": " + at + " for " + aim);
            assertEquals(0, at.subtract(aim).dot(out(side)), 1e-4, side + ": it lies on the surface");
            assertEquals(0, frame.origin().add(AnchorFrames.directionToWorld(frame, hit.point().scale(v.pose().scale()))).subtract(aim).dot(out(side)), 1e-3, side + ": so does what the ray hits");
            assertTrue(SurfaceGrid.world(s, hit.point()).distanceTo(aim) < 1e-3, side + ": the client's own point");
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
    void aSampleIsMeasuredToTheMiddleSoTheReachIsLongerByWhatLiesBesideIt() {
        for (final double[] size : new double[][] {{4, 4}, {3.5, 1.25}, {0.5, 0.25}}) {
            final TraceSurface s = new TraceSurface(MIDDLE, Direction.NORTH, size[0], size[1]);
            final Anchor.Face at = (Anchor.Face) SurfaceGrid.volume(s, PickInput.hold(PickButton.USE)).at();
            final double past = TracePicks.past(java.util.Map.of("wide", size[0], "high", size[1]));
            for (final int u : new int[] {-1, 1}) for (final int v : new int[] {-1, 1}) {
                final Vec3 corner = s.point(u * size[0] / 2, v * size[1] / 2);
                final Vec3 measured = new Vec3(Math.clamp(corner.x, at.pos().getX(), at.pos().getX() + 1), Math.clamp(corner.y, at.pos().getY(), at.pos().getY() + 1), corner.z);
                assertTrue(measured.distanceTo(corner) <= past + 1e-6, size[0] + " by " + size[1] + ": " + measured.distanceTo(corner) + " is past " + past);
            }
        }
        assertEquals(0, TracePicks.past(java.util.Map.of("face", 2.0)), "a trace on block faces is reached as ever");
    }

    @Test
    void aTraceTellsHowTrueItsStrokesAre() {
        final TraceStep.State s = new TraceStep.State(java.util.List.of(), java.util.List.of(), java.util.List.of((byte) 6), new long[0], 8, 6, -1, -1, 0, java.util.List.of(), -1, java.util.List.of());
        assertEquals(java.util.Map.of("accuracy", 0.75), new TraceStep(id -> java.util.Optional.empty()).numbers(null, s));
    }

    /** Two cuts a block wide, 20 samples astray: whoever then goes over the first line again and again is told no better than one clean pass would be, and whoever keeps to the lines is as true as ever. */
    @Test
    void goingOverALineAgainHidesNothing() {
        final double tolerance = 0.09;
        final TraceStep.Settings s = new TraceStep.Settings(null, null, tolerance, 0.9, null, java.util.OptionalInt.empty());
        final java.util.List<Double> points = java.util.List.of(0.0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0, 1.0, 0.0, 1.0, 1.0, 0.0);
        final int pass = 2 * (int) Math.floor(1 / (tolerance / 2)) + 2;
        double was = 0;
        for (final int on : new int[] {10, 36, pass, 2 * pass, 20 * pass}) {
            final double told = new TraceStep(id -> java.util.Optional.empty()).numbers(s, traced(points, on + 20, on)).get("accuracy");
            assertEquals(Math.min(on, pass) / (Math.min(on, pass) + 20.0), told, 1e-12, on + " on the lines");
            assertTrue(told >= was && told < 0.75, on + " on the lines: " + told);
            was = told;
            assertEquals(1.0, new TraceStep(id -> java.util.Optional.empty()).numbers(s, traced(points, on, on)).get("accuracy"));
        }
        assertEquals(0.0, new TraceStep(id -> java.util.Optional.empty()).numbers(s, traced(points, 5, 0)).get("accuracy"));
    }

    private static TraceStep.State traced(final java.util.List<Double> points, final int samples, final int on) {
        return new TraceStep.State(points, java.util.List.of(2, 2), java.util.List.of((byte) 2, (byte) 2), new long[0], samples, on, -1, -1, 0, java.util.List.of(), -1, java.util.List.of());
    }

    @Test
    void aTraceTellsHowLargeItsSurfaceIs() {
        final TraceStep.State s = new TraceStep.State(java.util.List.of(), java.util.List.of(), java.util.List.of((byte) 2), new long[0], 0, 0, -1, -1, 0, java.util.List.of(), -1, java.util.List.of(),
                java.util.Optional.empty(), java.util.Optional.of(new TraceSurface(MIDDLE, Direction.NORTH, 3.5, 1.25)));
        assertEquals(java.util.Map.of("face", 2.0, "wide", 3.5, "high", 1.25), new TraceStep(id -> java.util.Optional.empty()).numbers(null, s));
        assertEquals(s.surface(), s.with(Stroke.pressed(new java.util.UUID(1, 2), 1, 100)).surface(), "the one stroke of a trace leaves it its surface");
    }

    private static TraceStep.State lying(final Byte... sides) {
        return new TraceStep.State(java.util.List.of(), java.util.List.of(), java.util.List.of(sides), new long[0], 0, 0, -1, -1, 0, java.util.List.of(), -1, java.util.List.of());
    }

    @Test
    void aSurfaceHasASize() {
        assertThrows(IllegalArgumentException.class, () -> new TraceSurface(MIDDLE, Direction.UP, 4.5, 1));
        assertThrows(IllegalArgumentException.class, () -> new TraceSurface(MIDDLE, Direction.UP, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new TraceSurface(MIDDLE, Direction.UP, Double.NaN, 1));
    }
}
