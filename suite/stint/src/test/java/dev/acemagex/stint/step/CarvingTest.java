package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.CellChip;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.scene.CarveCube;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

/**
 * 0.7.0 (docs/api-sketch-0.7.md, 3.4 and 3.5): carving's pure rules. The cube is checked case by case against Heddle's
 * test handler ({@code CarveCube}: tests may name Heddle's internals, the jars may not), so the two copies of the rule
 * agree cell for cell; and the guide, ruin and "free".
 */
class CarvingTest {

    @Test
    void theCubeAgreesWithHeddlesTestHandlerOnEveryFaceSizeAndLean() {
        final CellGrid g = CellGrid.full(16, 16, 16, 16);
        g.remove(IntList.of(g.index(5, 5, 5), g.index(9, 9, 9)));
        int compared = 0;
        for (final Direction face : Direction.values()) {
            for (int size = 1; size <= 3; size++) {
                for (final double a : new double[] {0.2, 0.8}) {
                    for (final double b : new double[] {0.3, 0.7}) {
                        for (final int[] at : new int[][] {{0, 0, 0}, {8, 8, 8}, {15, 15, 15}, {5, 6, 5}, {9, 8, 9}}) {
                            final int ours = Carving.tag(size, a, b);
                            assertEquals(CarveCube.tag(size, a, b), ours, "the tags agree");
                            final CellChip chip = new CellChip(g.index(at[0], at[1], at[2]), face, ours);
                            assertEquals(CarveCube.cells(g, chip), Carving.cells(g, chip), face + " size " + size);
                            assertEquals(CarveCube.box(g, chip), Carving.box(g, chip));
                            compared++;
                        }
                    }
                }
            }
        }
        assertEquals(6 * 3 * 4 * 5, compared);
    }

    @Test
    void aCubeGoesIntoTheMaterialAndTakesBuriedCells() {
        final CellGrid g = CellGrid.full(16, 16, 16, 16);
        final CellChip north = new CellChip(g.index(8, 8, 0), Direction.NORTH, Carving.tag(3, 0.5, 0.5));
        assertEquals(27, Carving.cells(g, north).size());
        assertEquals(new AABB(7, 7, 0, 10, 10, 3), Carving.box(g, north));
        final CellChip east = new CellChip(g.index(15, 8, 8), Direction.EAST, Carving.tag(2, 0.8, 0.8));
        assertEquals(new AABB(14, 8, 8, 16, 10, 10), Carving.box(g, east));
        assertEquals(8, Carving.cells(g, east).size());
    }

    @Test
    void aPlaneTakesTheWholeLayerAsHeddlesDoesAndACellOutsideNothing() {
        final CellGrid g = CellGrid.full(16, 16, 16, 16);
        g.remove(IntList.of(g.index(3, 8, 0), g.index(9, 2, 5)));
        for (final Direction face : Direction.values()) {
            for (final int[] at : new int[][] {{8, 8, 0}, {0, 15, 7}, {9, 2, 4}}) {
                final CellChip c = new CellChip(g.index(at[0], at[1], at[2]), face, Carving.planeTag());
                assertEquals(CarveCube.cells(g, c), Carving.cells(g, c), "the plane " + face);
                assertEquals(CarveCube.box(g, c), Carving.box(g, c), "the plane's box " + face);
            }
        }
        // a partly carved layer (its box shrinks to the layer's solid cells) and an empty one (the whole grid's width)
        final CellGrid sparse = CellGrid.empty(16, 16, 16, 16);
        sparse.add(IntList.of(sparse.index(3, 4, 5), sparse.index(9, 4, 11), sparse.index(6, 4, 7), sparse.index(2, 9, 2)));
        for (final Direction face : Direction.values()) {
            for (final int[] at : new int[][] {{3, 4, 5}, {0, 0, 0}, {15, 15, 15}}) {
                final CellChip c = new CellChip(sparse.index(at[0], at[1], at[2]), face, Carving.planeTag());
                assertEquals(CarveCube.cells(sparse, c), Carving.cells(sparse, c), "a sparse plane " + face);
                assertEquals(CarveCube.box(sparse, c), Carving.box(sparse, c), "a sparse plane's box " + face);
            }
        }
        assertEquals(new AABB(3, 4, 5, 10, 5, 12), Carving.box(sparse, new CellChip(sparse.index(3, 4, 5), Direction.UP, Carving.planeTag())),
                "the y = 4 layer's box: its three cells' bounds, one cell thick");
        assertEquals(new AABB(0, 0, 0, 16, 1, 16), Carving.box(sparse, new CellChip(sparse.index(0, 0, 0), Direction.DOWN, Carving.planeTag())),
                "an empty layer's box: the whole grid's width");
        final CellChip north = new CellChip(g.index(8, 8, 0), Direction.NORTH, Carving.planeTag());
        assertEquals(16 * 16 - 1, Carving.cells(g, north).size(), "the z = 0 layer less its one empty cell");
        assertTrue(Carving.cells(g, new CellChip(16 * 16 * 16, Direction.NORTH, 1)).isEmpty());
    }

    @Test
    void theGuideIsItsHalfOpenBoxesClippedPlusExtraCells() {
        final CellMask m = Carving.guide(16, 16, 16, 16, List.of(new int[] {7, 1, 7, 9, 3, 9}, new int[] {14, 14, 14, 20, 20, 20}), IntList.of());
        assertEquals(2 * 2 * 2 + 2 * 2 * 2, m.count());
        assertTrue(m.has(7, 1, 7) && m.has(8, 2, 8) && !m.has(9, 1, 7) && !m.has(7, 3, 7));
        assertTrue(m.has(15, 15, 15));
        final CellMask blocks = Carving.guide(1, 3, 1, 1, List.of(), IntList.of(2, 99));
        assertEquals(1, blocks.count(), "an extra cell outside the grid is dropped");
    }

    @Test
    void anyGuideCellInAChangeIsARuin() {
        final CellMask guide = Carving.guide(16, 16, 16, 16, List.of(new int[] {7, 0, 7, 9, 16, 9}), IntList.of());
        final CellGrid g = CellGrid.full(16, 16, 16, 16);
        assertEquals(0, Carving.guideHits(guide, IntList.of(g.index(0, 0, 0), g.index(6, 5, 7))));
        assertEquals(1, Carving.guideHits(guide, IntList.of(g.index(0, 0, 0), g.index(7, 5, 7))));
        assertEquals(guide.count(), Carving.guideLeft(g, guide));
    }

    @Test
    void freeWhenNoOtherCellSharesAFaceWithTheGuide() {
        final CellMask guide = Carving.guide(16, 16, 16, 16, List.of(new int[] {7, 0, 7, 9, 16, 9}), IntList.of());
        final CellGrid g = CellGrid.full(16, 16, 16, 16);
        assertFalse(Carving.free(g, guide));
        // everything but the guide gone: free
        final IntArrayList wood = new IntArrayList();
        for (int i = 0; i < g.size(); i++) if (!guide.has(i)) wood.add(i);
        final CellGrid bare = CellGrid.full(16, 16, 16, 16);
        bare.remove(wood);
        assertTrue(Carving.free(bare, guide));
        // one cell touching the guide by a face: not free
        final CellGrid one = CellGrid.full(16, 16, 16, 16);
        final IntArrayList allBut = new IntArrayList(wood);
        allBut.rem(one.index(6, 4, 7));
        one.remove(allBut);
        assertFalse(Carving.free(one, guide));
        // one cell touching it only by an edge (diagonally): free
        final CellGrid diag = CellGrid.full(16, 16, 16, 16);
        final IntArrayList allButDiag = new IntArrayList(wood);
        allButDiag.rem(diag.index(6, 4, 6));
        diag.remove(allButDiag);
        assertTrue(Carving.free(diag, guide));
    }

    @Test
    void theDragRuleTakesTheNextNewFaceNotTheOneItUncovered() {
        final CarveDrag.Pair a = new CarveDrag.Pair(10, Direction.NORTH);
        final CarveDrag.Pair revealed = new CarveDrag.Pair(26, Direction.NORTH);
        final CarveDrag.Pair b = new CarveDrag.Pair(11, Direction.NORTH);
        final CarveDrag still = new CarveDrag();
        assertTrue(still.press(a));
        still.chipped(revealed);
        for (int i = 0; i < 20; i++) assertFalse(still.frame(revealed, false), "a still crosshair on the uncovered face");
        for (int i = 0; i < 20; i++) assertFalse(still.frame(revealed, true), "jiggling on the uncovered face");
        assertTrue(still.frame(b, true), "a new face");
        still.chipped(new CarveDrag.Pair(27, Direction.NORTH));
        assertTrue(still.frame(revealed, true), "answer 93 A: back on the uncovered face, it may be chipped");
        // 0.12.2 (B-204): a face uncovered earlier in the stroke is skipped the first time the crosshair comes to it, and taken the next
        final CarveDrag leaning = new CarveDrag();
        assertTrue(leaning.press(a));
        leaning.chipped(revealed);
        final CarveDrag.Pair beside = new CarveDrag.Pair(27, Direction.NORTH);
        assertFalse(leaning.frame(beside, true, false, true), "uncovered, and never looked at");
        assertFalse(leaning.frame(beside, true, false, true), "nor while the crosshair stays");
        assertTrue(leaning.frame(b, true, false, false), "a face that was always bare");
        leaning.chipped(null);
        assertTrue(leaning.frame(beside, true, false, true), "left and come back to: 93 A");
        assertTrue(leaning.press(a));
        assertFalse(leaning.frame(beside, true, false, true), "a new stroke starts afresh");
        final CellGrid start = CellGrid.full(16, 4, 4, 4);
        assertTrue(CarveFrames.uncovered(start, new CarveDrag.Pair(start.index(1, 1, 1), Direction.NORTH)));
        assertFalse(CarveFrames.uncovered(start, new CarveDrag.Pair(start.index(1, 1, 0), Direction.NORTH)), "the piece's own outside");
        final CarveDrag riding = new CarveDrag();
        riding.press(null);
        assertFalse(riding.frame(a, false));
        assertFalse(riding.frame(b, false), "the body moved under a still crosshair");
    }
}
