package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** 0.13.0's mesher (the second trial's, moved into Heddle): the bench's face counts, the guide's skin, the winding. */
class CellMesherTest {

    private record Box(int nx, int ny, int nz, Solid solid, Solid guide) implements CellMesher.Cells {
        @Override
        public boolean solid(final int x, final int y, final int z) {
            return x >= 0 && y >= 0 && z >= 0 && x < nx && y < ny && z < nz && solid.at(x, y, z);
        }

        @Override
        public boolean guide(final int x, final int y, final int z) {
            return x >= 0 && y >= 0 && z >= 0 && x < nx && y < ny && z < nz && guide.at(x, y, z);
        }
    }

    private interface Solid {
        boolean at(int x, int y, int z);
    }

    private static final Solid ALL = (x, y, z) -> true;
    private static final Solid NONE = (x, y, z) -> false;

    @Test
    void theBenchsCounts() {
        assertEquals(1_536, CellMesher.mesh(new Box(16, 16, 16, ALL, NONE)).surface().length, "a whole block");
        assertEquals(2_560, CellMesher.mesh(new Box(16, 32, 16, ALL, NONE)).surface().length, "a whole log");
        // the worst surface a log can have: every other cell, each with all six faces open
        final Box checker = new Box(16, 32, 16, (x, y, z) -> (x + y + z) % 2 == 0, NONE);
        assertEquals(4_096 * 6, CellMesher.mesh(checker).surface().length);
    }

    @Test
    void theGuidesSkinIsItsOuterFacesOnly() {
        // a 2x2x2 guide inside a 4x4x4 body: its skin is 6 faces x 4 cells = 24, none of them on the surface
        final Solid inner = (x, y, z) -> x >= 1 && x <= 2 && y >= 1 && y <= 2 && z >= 1 && z <= 2;
        final CellMesher.Mesh m = CellMesher.mesh(new Box(4, 4, 4, ALL, inner));
        assertEquals(24, m.guide().length);
        assertEquals(96, m.surface().length);
        int behind = 0;
        for (final int f : m.surface()) if ((CellMesher.flags(f) & CellMesher.FLAG_BEHIND) != 0) behind++;
        assertEquals(6 * 4, behind, "on each side the four faces over the guide are warmed for tint");
        // once a guide cell is uncovered it shows on the surface as the guide's
        final Solid carved = (x, y, z) -> !(x == 0 && y == 1 && z == 1);
        final CellMesher.Mesh c = CellMesher.mesh(new Box(4, 4, 4, carved, inner));
        int guideOnSurface = 0;
        for (final int f : c.surface()) if ((CellMesher.flags(f) & CellMesher.FLAG_GUIDE) != 0) guideOnSurface++;
        assertEquals(1, guideOnSurface);
    }

    @Test
    void aGuideCellChippedAwayHasNoSkin() {
        final Solid inner = (x, y, z) -> x == 1 && y == 1 && z == 1;
        final Solid chipped = (x, y, z) -> !(x == 1 && y == 1 && z == 1);
        assertEquals(6, CellMesher.mesh(new Box(3, 3, 3, ALL, inner)).guide().length);
        assertEquals(0, CellMesher.mesh(new Box(3, 3, 3, chipped, inner)).guide().length);
    }

    @Test
    void directionsFollowTheGamesOrderAndFacesWindOutward() {
        for (int d = 0; d < 6; d++) {
            final Direction dir = Direction.from3DDataValue(d);
            final int[] o = CellMesher.DIRS[d];
            assertEquals(dir.getStepX(), o[0]);
            assertEquals(dir.getStepY(), o[1]);
            assertEquals(dir.getStepZ(), o[2]);
            final float[][] c = CellMesher.corners(CellMesher.pack(3, 4, 5, d, 0));
            final float[] e1 = sub(c[1], c[0]);
            final float[] e2 = sub(c[3], c[0]);
            final float[] n = {e1[1] * e2[2] - e1[2] * e2[1], e1[2] * e2[0] - e1[0] * e2[2], e1[0] * e2[1] - e1[1] * e2[0]};
            assertEquals(o[0], n[0], 1e-6, "face " + dir);
            assertEquals(o[1], n[1], 1e-6, "face " + dir);
            assertEquals(o[2], n[2], 1e-6, "face " + dir);
        }
    }

    @Test
    void packingKeepsEveryField() {
        final int f = CellMesher.pack(127, 64, 3, 5, 3);
        assertEquals(127, CellMesher.x(f));
        assertEquals(64, CellMesher.y(f));
        assertEquals(3, CellMesher.z(f));
        assertEquals(5, CellMesher.dir(f));
        assertEquals(3, CellMesher.flags(f));
        assertTrue(f >= 0);
    }

    private static float[] sub(final float[] a, final float[] b) {
        return new float[] {a[0] - b[0], a[1] - b[1], a[2] - b[2]};
    }
}
