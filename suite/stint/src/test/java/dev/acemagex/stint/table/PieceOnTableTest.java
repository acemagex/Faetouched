package dev.acemagex.stint.table;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.BodyLook;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.stint.api.TraceSurface;
import dev.acemagex.stint.step.SurfaceGrid;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** How a piece lies, which side is worked, and where that side is in the world. */
class PieceOnTableTest {

    private static final Vec3 MIDDLE = new Vec3(100.5, 65.25, -20.5);

    /** Every way a piece can lie, by turning it. */
    private static Set<Lie> all() {
        final Set<Lie> seen = new HashSet<>(Set.of(Resting.laid(Direction.NORTH)));
        List<Lie> edge = List.copyOf(seen);
        while (!edge.isEmpty()) {
            edge = edge.stream().flatMap(l -> Direction.Plane.HORIZONTAL.stream().map(d -> Resting.rolled(l, d))).distinct().filter(seen::add).toList();
        }
        return seen;
    }

    private static PieceShape shape() {
        return new PieceShape(CellGrid.full(16, 2, 32, 4).mask(), BodyLook.STRIPPED_OAK, new PieceShape.Region(0.125, 1, 0.25), Optional.of(new PieceShape.Region(0.125, 0.25, 0)));
    }

    @Test
    void quarterTurnsReachEveryWayItCanLie() {
        assertEquals(24, all().size());
    }

    @Test
    void itIsDrawnAsItLies() {
        for (final Lie l : all()) for (final Direction d : Direction.values()) {
            final Vector3f drawn = l.rotation().transform(new Vector3f(d.getStepX(), d.getStepY(), d.getStepZ()));
            final Direction at = l.inWorld(d);
            assertEquals(0, drawn.distance(at.getStepX(), at.getStepY(), at.getStepZ()), 1e-5, l + " " + d);
            assertEquals(0, l.inWorld(new Vec3(d.getStepX(), d.getStepY(), d.getStepZ())).distanceTo(new Vec3(drawn)), 1e-5, l + " " + d);
        }
    }

    @Test
    void theSidesComeInOrder() {
        for (final Direction from : Direction.Plane.HORIZONTAL) {
            final Lie laid = Resting.laid(from);
            final Direction right = Way.RIGHT.from(from);
            assertEquals(from.getCounterClockWise(), right, "who stands in the " + from + " has that at their right");
            assertEquals(right, laid.inWorld(Direction.UP), "its head lies to the right");
            Lie l = laid;
            for (int n = 1; n <= 4; n++) {
                assertEquals(n, Resting.worked(l), "rolled away from who stands in the " + from);
                assertEquals(right, l.inWorld(Direction.UP), "it rolls about its length");
                l = Resting.rolled(l, Way.UP.from(from));
            }
            assertEquals(laid, l, "four turns are none");
            for (final Way w : Way.values()) {
                final Direction to = w.from(from);
                assertEquals(to, Resting.rolled(laid, to).inWorld(laid.inPiece(Direction.UP)), "the upper side goes " + w);
                assertEquals(laid, Resting.rolled(Resting.rolled(laid, to), to.getOpposite()));
            }
            assertEquals(5, Resting.worked(Resting.rolled(laid, Way.LEFT.from(from))), "rolled left its head comes up");
            assertEquals(6, Resting.worked(Resting.rolled(laid, Way.RIGHT.from(from))), "rolled right its foot comes up");
        }
    }

    @Test
    void itIsRolledOnlyToASideWithSomethingToTrace() {
        final PieceShape both = shape();
        final PieceShape round = new PieceShape(both.cells(), both.look(), both.around(), Optional.empty());
        final Lie laid = Resting.laid(Direction.SOUTH);
        assertEquals(List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST), Resting.ways(both, laid));
        assertEquals(List.of(Direction.NORTH, Direction.SOUTH), Resting.ways(round, laid), "never onto its end");
        assertEquals(0.125, both.reach(laid, Direction.UP), 1e-9, "its first side is 4 cells from the one under it");
        assertEquals(1, both.reach(laid, Direction.WEST), 1e-9);
    }

    @Test
    void aSideLiesOnTheWood() {
        final PieceShape s = shape();
        final double[] depth = {0.125, 0.0625, 0.125, 0.0625, 1, 1};
        for (int n = 1; n <= Lie.COUNT; n++) {
            final PieceShape.Side side = s.side(n).orElseThrow();
            final Direction d = side.normal();
            assertEquals(depth[n - 1], side.centre().dot(new Vec3(d.getStepX(), d.getStepY(), d.getStepZ())), 1e-9, "side " + n);
            assertEquals(n <= 4 ? 0.25 : 0, d.getAxis().isVertical() ? 0 : side.centre().y, 1e-9, "side " + n + " keeps its part's height");
        }
        assertTrue(new PieceShape(s.cells(), s.look(), s.around(), Optional.empty()).side(5).isEmpty(), "no ends to trace on");
    }

    @Test
    void whatIsPickedIsWhereTheLineIsHoweverItLies() {
        final PieceShape s = shape();
        for (final Lie l : all()) for (int n = 1; n <= Lie.COUNT; n++) {
            final PieceShape.Side side = s.side(n).orElseThrow();
            final Front front = new Front(n, side, l, MIDDLE);
            final TraceSurface on = front.surface();
            for (final double[] at : new double[][] {{0, 0}, {side.width() / 2 - 0.01, side.height() / 2 - 0.01}, {0.01 - side.width() / 2, 0.05}}) {
                final Vec3 line = front.at(at[0], at[1]);
                double least = Double.MAX_VALUE;
                for (int i = 0; SurfaceGrid.at(on, i).isPresent(); i++) least = Math.min(least, SurfaceGrid.at(on, i).get().distanceTo(line));
                assertTrue(least < 0.01, l + ", side " + n + " at " + at[0] + ", " + at[1] + ": the nearest cell is " + least + " away");
            }
        }
    }

    @Test
    void aPatternIsCutToItsCells() {
        final CellGrid log = CellGrid.empty(16, 16, 32, 16);
        final it.unimi.dsi.fastutil.ints.IntArrayList on = new it.unimi.dsi.fastutil.ints.IntArrayList();
        for (int y = 2; y < 30; y++) for (int x = 7; x < 9; x++) for (int z = 7; z < 9; z++) on.add(log.index(x, y, z));
        on.add(log.index(6, 10, 7));
        log.add(on);
        final var cut = PieceFile.cut(log.mask());
        assertEquals(List.of(3, 28, 2), List.of(cut.nx(), cut.ny(), cut.nz()));
        assertTrue(cut.has(0, 8, 0) && !cut.has(0, 9, 0) && cut.has(1, 0, 0) && cut.has(2, 27, 1));
    }
}
