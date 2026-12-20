package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

/** 0.16.1 (B-192): the x-ray guide's wireframe, its own shape's edges with flat joins left out. */
class GuideWireframeTest {

    /** The guide shell of a staff two cells tall, one across: every face of the two cells but the two between them. */
    private static int[] twoTall() {
        final int[] out = new int[10];
        int n = 0;
        for (int y = 0; y < 2; y++) {
            for (int d = 0; d < 6; d++) {
                if (y == 0 && d == 1 || y == 1 && d == 0) continue;   // up from the lower cell, down from the upper: hidden
                out[n++] = CellMesher.pack(5, y + 3, 7, d, CellMesher.FLAG_GUIDE);
            }
        }
        return out;
    }

    @Test
    void aStaffTwoCellsTallIsItsBoxsEdges() {
        // a 1 x 2 x 1 box: 4 long edges of two segments and 8 short ones, the 4 joins round its middle left out
        assertEquals(16, GuideWireframe.of(twoTall()).size());
        // the control: with flat joins drawn, the 4 joins come back
        final java.util.Set<dev.acemagex.heddle.api.BlockFace> faces = new java.util.LinkedHashSet<>();
        for (final int f : twoTall()) faces.add(new dev.acemagex.heddle.api.BlockFace(
                new net.minecraft.core.BlockPos(CellMesher.x(f), CellMesher.y(f), CellMesher.z(f)), net.minecraft.core.Direction.from3DDataValue(CellMesher.dir(f))));
        assertEquals(20, FaceEdges.edges(faces, true).size());
        // the edges lie on the cells' own corners, in cell units
        final FaceEdges.Edge e = GuideWireframe.of(twoTall()).get(0);
        assertEquals(true, e.x() >= 5 && e.x() <= 6 && e.y() >= 3 && e.y() <= 5 && e.z() >= 7 && e.z() <= 8, "on the cells: " + e);
    }

    @Test
    void theEdgesAreKeptForOneMesh() {
        final GuideWireframe w = new GuideWireframe();
        final int[] mesh = twoTall();
        assertSame(w.edges(mesh), w.edges(mesh), "the same mesh: worked out once");
        assertEquals(16, w.edges(twoTall()).size(), "a new mesh: worked out again");
    }

    @Test
    void theLinesAreALighterShadeOfTheGuide() {
        assertEquals(0xF3D79F, GuideWireframe.lineRgb(0xE8B040), "the trial's gold, halfway to white");
        assertEquals(0xFFFFFF, GuideWireframe.lineRgb(0xFFFFFF));
        assertEquals(0x7F7F7F, GuideWireframe.lineRgb(0x000000));
    }
}
