package dev.acemagex.heddle.scene;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.CellChip;
import dev.acemagex.heddle.api.CellGrid;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

/** 0.13.0: the test handler's cube chips (the author's 2x2x2 and 3x3x3, buried cells included) and the placeholder staff. */
class CarveCubeTest {

    @Test
    void aCubeGoesNCellsIntoTheWoodFromTheFaceHit() {
        final CellGrid g = CellGrid.full(16, 16, 16, 16);
        // the -z face (north) of cell (8, 8, 0): 3x3x3 takes z 0..2, x 7..9, y 7..9
        final CellChip c3 = new CellChip(g.index(8, 8, 0), Direction.NORTH, CarveCube.tag(3, 0.5, 0.5));
        assertEquals(27, CarveCube.cells(g, c3).size());
        assertEquals(new AABB(7, 7, 0, 10, 10, 3), CarveCube.box(g, c3));
        // the +x face (east) of cell (15, 8, 8): into the wood is toward -x
        final CellChip east = new CellChip(g.index(15, 8, 8), Direction.EAST, CarveCube.tag(3, 0.5, 0.5));
        assertEquals(new AABB(13, 7, 7, 16, 10, 10), CarveCube.box(g, east));
        // size 1 takes the cell alone
        assertEquals(IntList.of(g.index(8, 8, 0)), CarveCube.cells(g, new CellChip(g.index(8, 8, 0), Direction.NORTH, CarveCube.tag(1, 0.2, 0.9))));
    }

    @Test
    void anEvenCubeLeansTowardTheCrosshairsSideOfTheCell() {
        final CellGrid g = CellGrid.full(16, 16, 16, 16);
        // north face: the other axes are x then y
        final CellChip low = new CellChip(g.index(8, 8, 0), Direction.NORTH, CarveCube.tag(2, 0.2, 0.2));
        final CellChip high = new CellChip(g.index(8, 8, 0), Direction.NORTH, CarveCube.tag(2, 0.8, 0.8));
        assertEquals(new AABB(7, 7, 0, 9, 9, 2), CarveCube.box(g, low));
        assertEquals(new AABB(8, 8, 0, 10, 10, 2), CarveCube.box(g, high));
        assertEquals(8, CarveCube.cells(g, high).size());
    }

    @Test
    void aCubeTakesOnlySolidCellsAndStopsAtTheGridsEdge() {
        final CellGrid g = CellGrid.full(16, 16, 16, 16);
        g.remove(IntList.of(g.index(1, 1, 1)));
        final CellChip corner = new CellChip(g.index(0, 0, 0), Direction.NORTH, CarveCube.tag(3, 0.5, 0.5));
        // x and y run -1..1, of which 0..1 are inside; z 0..2: 2 x 2 x 3 = 12, less the one empty cell
        assertEquals(11, CarveCube.cells(g, corner).size());
    }

    @Test
    void aPlaneTakesTheWholeLayerThroughTheAimedCell() {
        final CellGrid g = CellGrid.full(16, 16, 32, 16);
        // the top face (up) of (3, 31, 4): the layer y 31, 16 x 16
        final CellChip top = new CellChip(g.index(3, 31, 4), Direction.UP, CarveCube.PLANE);
        assertTrue(CarveCube.plane(top.tag()));
        assertEquals(256, CarveCube.cells(g, top).size());
        // the north face of (8, 8, 0): the layer z 0, 16 x 32, staff cells and all
        final CellChip front = new CellChip(g.index(8, 8, 0), Direction.NORTH, CarveCube.PLANE);
        assertEquals(512, CarveCube.cells(g, front).size());
        // the east face of (15, 2, 2) and the west face of (15, 2, 2) take the same layer x 15
        assertEquals(CarveCube.cells(g, new CellChip(g.index(15, 2, 2), Direction.EAST, CarveCube.PLANE)),
                CarveCube.cells(g, new CellChip(g.index(15, 2, 2), Direction.WEST, CarveCube.PLANE)));
        // the control: the same chip without the plane bit takes one cell
        assertEquals(1, CarveCube.cells(g, new CellChip(g.index(8, 8, 0), Direction.NORTH, CarveCube.tag(1, 0.5, 0.5))).size());
        // the staff is in the middle layers: a plane through it takes staff cells (ruin is the handler's)
        final CellGrid staff = CarveCube.staff(16, 16, 32, 16);
        final IntList mid = CarveCube.cells(g, new CellChip(g.index(8, 10, 0), Direction.WEST, CarveCube.PLANE));
        int lost = 0;
        for (int i = 0; i < mid.size(); i++) if (staff.solid(mid.getInt(i))) lost++;
        assertTrue(lost > 0, "a plane through x 8 takes the shaft");
    }

    @Test
    void aPlaneIsReplayedAsOneChipAndOneChangeEvenAtTheLargestLayer() {
        final dev.acemagex.heddle.api.CellWorld here = new dev.acemagex.heddle.api.CellWorld() {
            @Override
            public net.minecraft.world.phys.Vec3 toWorld(final net.minecraft.world.phys.Vec3 p) {
                return net.minecraft.world.phys.Vec3.ZERO;
            }

            @Override
            public double slack() {
                return 0;
            }
        };
        // the largest grid's widest layer: 128 x 128 = 16,384 cells, the change cap exactly
        final CellGrid g = CellGrid.full(32, 128, 4, 128);
        final CellChip top = new CellChip(g.index(5, 3, 5), Direction.UP, CarveCube.PLANE);
        final dev.acemagex.heddle.api.CellReplay.Replayed r = dev.acemagex.heddle.api.CellReplay.replay(g,
                TestCarve.sample(top.cell(), java.util.List.of(top)), here, net.minecraft.world.phys.Vec3.ZERO, 4.5, TestCarve.LIMITS,
                new dev.acemagex.heddle.api.CellReplay.StrokeTally(), c -> CarveCube.cells(g, c));
        assertTrue(r.refused().isEmpty(), "kept: " + r.refused());
        assertEquals(128 * 128, r.changes().removed().size());
        assertEquals(1, g.version(), "one change");
        assertEquals(128 * 128 * 3, g.solidCount());
        // the next layer down is now open on top: a second plane there is kept too
        final CellChip next = new CellChip(g.index(5, 2, 5), Direction.UP, CarveCube.PLANE);
        assertTrue(dev.acemagex.heddle.api.CellReplay.replay(g, TestCarve.sample(next.cell(), java.util.List.of(next)), here,
                net.minecraft.world.phys.Vec3.ZERO, 4.5, TestCarve.LIMITS, new dev.acemagex.heddle.api.CellReplay.StrokeTally(),
                c -> CarveCube.cells(g, c)).refused().isEmpty());
        // the control: a plane at a covered face is refused, and nothing goes
        final CellChip covered = new CellChip(g.index(5, 0, 5), Direction.UP, CarveCube.PLANE);
        final dev.acemagex.heddle.api.CellReplay.Replayed no = dev.acemagex.heddle.api.CellReplay.replay(g, TestCarve.sample(covered.cell(),
                java.util.List.of(covered)), here, net.minecraft.world.phys.Vec3.ZERO, 4.5, TestCarve.LIMITS,
                new dev.acemagex.heddle.api.CellReplay.StrokeTally(), c -> CarveCube.cells(g, c));
        assertEquals(dev.acemagex.heddle.api.CellReplay.Reason.FACE_COVERED, no.refused().get(0).reason());
        assertEquals(128 * 128 * 2, g.solidCount());
    }

    @Test
    void aPlanesBoxHugsTheLayersWood() {
        final CellGrid g = CellGrid.full(16, 16, 16, 16);
        final CellChip top = new CellChip(g.index(3, 15, 4), Direction.UP, CarveCube.PLANE);
        assertEquals(new AABB(0, 15, 0, 16, 16, 16), CarveCube.box(g, top));
        // carve the layer's edges away: the box shrinks to the wood left
        final it.unimi.dsi.fastutil.ints.IntArrayList edge = new it.unimi.dsi.fastutil.ints.IntArrayList();
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) if (x < 2 || x > 12 || z < 5) edge.add(g.index(x, 15, z));
        g.remove(edge);
        assertEquals(new AABB(2, 15, 5, 13, 16, 16), CarveCube.box(g, new CellChip(g.index(6, 15, 8), Direction.UP, CarveCube.PLANE)));
    }

    @Test
    void aRoughStartIsTheStaffsColumnAndOneCellRound() {
        final CellGrid staff = CarveCube.staff(16, 16, 32, 16);
        final CellGrid rough = CarveCube.rough(staff, 1);
        for (int i = 0; i < staff.size(); i++) if (staff.solid(i)) assertTrue(rough.solid(i), "every staff cell is in the rough start");
        assertTrue(rough.solidCount() < CellGrid.full(16, 16, 32, 16).solidCount() / 4, "most of the wood is gone");
        int x0 = 16;
        int x1 = -1;
        for (int x = 0; x < 16; x++) if (rough.solid(x, 10, 8)) {
            x0 = Math.min(x0, x);
            x1 = Math.max(x1, x);
        }
        int s0 = 16;
        int s1 = -1;
        for (int y = 0; y < 32; y++) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) if (staff.solid(x, y, z)) {
            s0 = Math.min(s0, x);
            s1 = Math.max(s1, x);
        }
        assertEquals(s0 - 1, x0, "one cell past the staff's widest");
        assertEquals(s1 + 1, x1);
    }

    @Test
    void theStaffIsTheTrialsPlaceholder() {
        final CellGrid staff = CarveCube.staff(16, 16, 32, 16);
        assertTrue(staff.solidCount() > 0);
        assertTrue(staff.solid(8, 10, 8), "the shaft runs up the middle");
        assertTrue(!staff.solid(0, 10, 0), "wood at the corner");
        assertTrue(!staff.solid(8, 31, 8), "a top row of wood over the knob");
    }
}
