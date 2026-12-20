package dev.acemagex.stint.pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.CellChip;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.stint.pattern.PatternAim.Layer;
import dev.acemagex.stint.step.Carving;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** B-197 (docs/api-sketch-patterns.md, sections 3 and 4.2): the editor's shapes, and where a ray through the log lands. */
class PatternShapesTest {

    private static final Size LOG = Size.LOG;
    private static final CellMask EMPTY = LOG.mask(IntList.of());

    private static int at(final int x, final int y, final int z) {
        return LOG.index(x, y, z);
    }

    private static CellMask holding(final int... cells) {
        return LOG.mask(IntList.of(cells));
    }

    @Test
    void theIndexIsHeddles() {
        final CellGrid g = CellGrid.empty(16, 16, 32, 16);
        for (int i = 0; i < g.size(); i++) {
            assertEquals(new Vec3i(g.x(i), g.y(i), g.z(i)), LOG.at(i));
            assertEquals(i, LOG.index(LOG.at(i)));
        }
        assertEquals(-1, LOG.index(0, 32, 0));
        assertEquals(-1, LOG.index(-1, 0, 0));
    }

    @Test
    void aTakenCubeIsCarvingsOnEveryFaceSizeAndLean() {
        final CellGrid g = CellGrid.full(16, 16, 32, 16);
        int compared = 0;
        for (final Direction face : Direction.values()) {
            for (int n = 1; n <= 3; n++) {
                for (final double a : new double[] {0.2, 0.8}) {
                    for (final double b : new double[] {0.3, 0.7}) {
                        for (final int[] c : new int[][] {{0, 0, 0}, {8, 20, 8}, {15, 31, 15}}) {
                            final double[] p = {c[0] + 0.5, c[1] + 0.5, c[2] + 0.5};
                            final int[] across = PatternShapes.across(face.getAxis());
                            p[across[0]] = c[across[0]] + a;
                            p[across[1]] = c[across[1]] + b;
                            final IntList ours = PatternShapes.cube(LOG, new Vec3i(c[0], c[1], c[2]), face.getOpposite(), n, new Vec3(p[0], p[1], p[2]));
                            assertEquals(Carving.cells(g, new CellChip(g.index(c[0], c[1], c[2]), face, Carving.tag(n, a, b))), ours, face + " " + n);
                            compared++;
                        }
                    }
                }
            }
        }
        assertEquals(6 * 3 * 4 * 3, compared);
    }

    @Test
    void anAddedCubeStandsOutFromTheFaceAndIsClippedToTheLog() {
        final IntList up = PatternShapes.cube(LOG, new Vec3i(8, 10, 8), Direction.UP, 3, new Vec3(8.5, 10, 8.5));
        assertEquals(27, up.size());
        assertTrue(up.contains(at(8, 12, 8)) && up.contains(at(7, 10, 7)) && !up.contains(at(8, 9, 8)));
        assertEquals(9, PatternShapes.cube(LOG, new Vec3i(8, 31, 8), Direction.UP, 3, new Vec3(8.5, 31, 8.5)).size());
        assertEquals(0, PatternShapes.cube(LOG, new Vec3i(8, 32, 8), Direction.UP, 3, new Vec3(8.5, 32, 8.5)).size());
    }

    @Test
    void aLineHasOneCellAStepAndIsTheSameFromEitherEnd() {
        final int from = at(8, 16, 8);
        for (final int[] to : new int[][] {{8, 16, 8}, {15, 16, 8}, {8, 0, 8}, {3, 31, 12}, {0, 10, 15}, {15, 20, 1}, {11, 19, 11}, {9, 31, 7}}) {
            final int end = at(to[0], to[1], to[2]);
            final IntList l = PatternShapes.line(LOG, from, end);
            final int longest = Math.max(Math.abs(to[0] - 8), Math.max(Math.abs(to[1] - 16), Math.abs(to[2] - 8)));
            assertEquals(longest + 1, l.size());
            assertTrue(l.contains(from) && l.contains(end));
            assertEquals(new IntOpenHashSet(l), new IntOpenHashSet(PatternShapes.line(LOG, end, from)));
            for (int i = 1; i < l.size(); i++) {
                final Vec3i step = LOG.at(l.getInt(i)).subtract(LOG.at(l.getInt(i - 1)));
                assertTrue(Math.abs(step.getX()) <= 1 && Math.abs(step.getY()) <= 1 && Math.abs(step.getZ()) <= 1, "no gap");
            }
        }
        // a tie: halfway between two cells, the same whichever end is first
        assertEquals(new IntOpenHashSet(PatternShapes.line(LOG, at(0, 0, 0), at(2, 1, 0))), new IntOpenHashSet(PatternShapes.line(LOG, at(2, 1, 0), at(0, 0, 0))));
    }

    @Test
    void aPlaneIsTheRectangleOfTheFirstPointsLayer() {
        final IntList p = PatternShapes.plane(LOG, at(2, 5, 9), at(6, 20, 3), Direction.Axis.Z);
        assertEquals(5 * 16, p.size());
        for (int i = 0; i < p.size(); i++) assertEquals(9, LOG.at(p.getInt(i)).getZ());
        assertEquals(16 * 16, PatternShapes.plane(LOG, at(0, 7, 15), at(15, 31, 0), Direction.Axis.Y).size());
        assertEquals(16 * 32, PatternShapes.plane(LOG, at(4, 31, 15), at(4, 0, 0), Direction.Axis.X).size());
    }

    @Test
    void scrollingStepsThroughTheShapesAndRound() {
        assertEquals(PatternShapes.Shape.CUBE_2, PatternShapes.Shape.CELL.next(1));
        assertEquals(PatternShapes.Shape.PUSH, PatternShapes.Shape.CELL.next(-1));
        assertEquals(PatternShapes.Shape.CELL, PatternShapes.Shape.PUSH.next(1));
    }

    // ---- the aim ---------------------------------------------------------------------------------------------------

    @Test
    void aRayThatMeetsNoCellLandsOnTheInsideOfTheFarWall() {
        final PatternAim a = PatternAim.cast(EMPTY, new Vec3(8.5, 10.5, 40), new Vec3(8.5, 10.5, -60), Optional.empty()).orElseThrow();
        assertTrue(a.backstop());
        assertEquals(at(8, 10, 0), a.cell());
        assertEquals(Direction.SOUTH, a.face(), "the side toward the player");
        assertEquals(new Vec3i(8, 10, 0), a.addAt(LOG), "a cell added there is the wall's own");
        // standing inside the log, looking down
        final PatternAim down = PatternAim.cast(EMPTY, new Vec3(3.5, 20, 3.5), new Vec3(3.5, -20, 3.5), Optional.empty()).orElseThrow();
        assertEquals(at(3, 0, 3), down.cell());
        assertEquals(Direction.UP, down.face());
        assertTrue(PatternAim.cast(EMPTY, new Vec3(40, 10, 40), new Vec3(40, 10, -60), Optional.empty()).isEmpty());
        assertTrue(PatternAim.cast(EMPTY, new Vec3(8, 10, 8), new Vec3(8, 12, 8), Optional.empty()).isEmpty(), "a ray that ends inside meets nothing");
    }

    @Test
    void everyWallCatchesARayFromTheOtherSide() {
        for (final Direction d : Direction.values()) {
            final Vec3 centre = new Vec3(8.5, 16.5, 8.5);
            final Vec3 way = Vec3.atLowerCornerOf(d.getNormal());
            final PatternAim a = PatternAim.cast(EMPTY, centre.subtract(way.scale(50)), centre.add(way.scale(50)), Optional.empty()).orElseThrow();
            assertEquals(d.getOpposite(), a.face());
            final Vec3i c = LOG.at(a.cell());
            final int along = d.getAxis().choose(c.getX(), c.getY(), c.getZ());
            assertEquals(d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? LOG.along(d.getAxis().ordinal()) - 1 : 0, along);
        }
    }

    @Test
    void aSolidCellIsMetFirstAndAddingGoesInFrontOfIt() {
        final PatternAim a = PatternAim.cast(holding(at(8, 10, 5)), new Vec3(8.5, 10.5, 40), new Vec3(8.5, 10.5, -60), Optional.empty()).orElseThrow();
        assertFalse(a.backstop());
        assertEquals(at(8, 10, 5), a.cell());
        assertEquals(6, a.point().z, 1e-6, "in cells");
        assertEquals(new Vec3i(8, 10, 6), a.addAt(LOG));
    }

    @Test
    void aLayerCatchesTheRayUnlessACellStandsBeforeIt() {
        final Vec3 from = new Vec3(8.5, 10.5, 40);
        final Vec3 to = new Vec3(8.5, 10.5, -60);
        final Optional<Layer> seven = Optional.of(new Layer(Direction.Axis.Z, 7));
        final PatternAim open = PatternAim.cast(EMPTY, from, to, seven).orElseThrow();
        assertEquals(at(8, 10, 7), open.cell());
        assertTrue(open.backstop());
        assertEquals(at(8, 10, 12), PatternAim.cast(holding(at(8, 10, 12)), from, to, seven).orElseThrow().cell(), "before the layer");
        assertEquals(at(8, 10, 7), PatternAim.cast(holding(at(8, 10, 2)), from, to, seven).orElseThrow().cell(), "behind it");
        final PatternAim held = PatternAim.cast(holding(at(8, 10, 7)), from, to, seven).orElseThrow();
        assertFalse(held.backstop(), "a cell of the layer itself is a cell, so adding goes in front of it");
        assertTrue(PatternAim.cast(EMPTY, new Vec3(8.5, 10.5, 6), to, seven).isEmpty(), "past the layer already");
        assertEquals(at(8, 10, 7), PatternAim.onLayer(LOG, from, to, seven.get()).orElseThrow());
        assertEquals(new Layer(Direction.Axis.Z, 15), seven.get().moved(LOG, 40));
        assertEquals(new Layer(Direction.Axis.Z, 0), seven.get().moved(LOG, -40));
    }

    @Test
    void theBoxIsCrossedOrMissed() {
        assertEquals(0.24, PatternAim.enters(LOG, new Vec3(8, 8, 40), new Vec3(8, 8, -60)).orElseThrow(), 1e-9);
        assertEquals(0, PatternAim.enters(LOG, new Vec3(8, 8, 8), new Vec3(8, 8, -60)).orElseThrow(), 1e-9);
        assertTrue(PatternAim.enters(LOG, new Vec3(8, 33, 40), new Vec3(8, 33, -60)).isEmpty());
        assertTrue(PatternAim.enters(LOG, new Vec3(8, 8, 40), new Vec3(8, 8, 20)).isEmpty(), "too short to reach it");
    }

    @Test
    void masksHoldWhatTheyAreGiven() {
        final IntList cells = new IntArrayList(new int[] {3, 70, 8191});
        assertEquals(cells, Size.cells(LOG.mask(cells)));
        assertEquals(IntList.of(70), Size.held(LOG.mask(cells), IntList.of(1, 70, -1)));
    }
}
