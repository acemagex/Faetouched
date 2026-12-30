package dev.acemagex.heddle.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

/**
 * 0.13.0's collision helper (knowledge/archive/suite-api-sketches/heddle/api-sketch-0.13.md, section 8): a whole block, a carved one, a grain, the
 * copy a client reads, and a small bench of building and colliding (printed, not asserted: its numbers go to the report).
 */
class CellShapesTest {

    @Test
    void aWholeBlockIsTheFullCubeAndAnEmptyOneIsNothing() {
        assertSame(Shapes.block(), CellShapes.blockShape(CellGrid.full(16, 16, 32, 16).mask(), 0, 1, 0));
        assertSame(Shapes.empty(), CellShapes.blockShape(CellGrid.empty(16, 16, 16, 16).mask(), 0, 0, 0), "the empty shape itself: vanilla and Lithium test it by identity");
        assertThrows(IllegalArgumentException.class, () -> CellShapes.blockShape(CellGrid.full(16, 16, 16, 16).mask(), Integer.MAX_VALUE / 8, 0, 0),
                "a huge block index is refused, not overflowed");
    }

    @Test
    void aCarvedColumnIsOpenWhereItWasCarvedAndSolidBeside() {
        final CellGrid g = CellGrid.full(16, 16, 16, 16);
        // a 2 x 16 x 2 column carved out at cells 7 and 8 across, top to bottom
        final IntArrayList col = new IntArrayList();
        for (int y = 0; y < 16; y++) for (int z = 7; z <= 8; z++) for (int x = 7; x <= 8; x++) col.add(g.index(x, y, z));
        g.remove(col);
        final VoxelShape s = CellShapes.blockShape(g.mask(), 0, 0, 0);
        final List<AABB> boxes = s.toAabbs();
        assertFalse(boxes.isEmpty());
        // nothing solid inside the column; solid just beside it
        assertFalse(intersects(boxes, new AABB(7.1 / 16, 0.1, 7.1 / 16, 8.9 / 16, 0.9, 8.9 / 16)), "the column is empty");
        assertTrue(intersects(boxes, new AABB(6.1 / 16, 0.1, 7.1 / 16, 6.9 / 16, 0.9, 7.9 / 16)), "the cell beside it is solid");
        // an entity's box falling down the column meets nothing; one beside it lands on the top
        assertEquals(-1.0, s.collide(Direction.Axis.Y, new AABB(7.2 / 16, 1.0, 7.2 / 16, 8.8 / 16, 1.5, 8.8 / 16), -1.0), 1e-9);
        assertEquals(0.0, s.collide(Direction.Axis.Y, new AABB(0.1, 1.0, 0.1, 0.4, 1.5, 0.4), -1.0), 1e-9);
    }

    @Test
    void aCoarserGrainFillsAGroupWhileAnyCellOfItIsSolid() {
        final CellGrid g = CellGrid.empty(16, 16, 16, 16);
        g.add(IntArrayList.of(g.index(0, 0, 0)));
        final VoxelShape exact = CellShapes.blockShape(g.mask(), 0, 0, 0, 1);
        final VoxelShape coarse = CellShapes.blockShape(g.mask(), 0, 0, 0, 4);
        assertEquals(1.0 / 16, exact.max(Direction.Axis.X), 1e-9);
        assertEquals(4.0 / 16, coarse.max(Direction.Axis.X), 1e-9, "the whole quarter-block group is solid");
        assertThrows(IllegalArgumentException.class, () -> CellShapes.blockShape(g.mask(), 0, 0, 0, 3));
        assertThrows(IllegalArgumentException.class, () -> CellShapes.blockShape(g.mask(), 1, 0, 0));
    }

    @Test
    void aClientsCopyBuildsTheSameShape() {
        final CellGrid g = CellGrid.full(16, 16, 16, 16);
        final IntArrayList gone = new IntArrayList();
        for (int i = 0; i < g.size(); i += 7) gone.add(i);
        g.remove(gone);
        final ByteBuf b = Unpooled.buffer();
        CellGrid.STREAM_CODEC.encode(b, g);
        final CellGrid copy = CellGrid.STREAM_CODEC.decode(b);
        assertEquals(CellShapes.blockShape(g.mask(), 0, 0, 0).toAabbs(), CellShapes.blockShape(copy.mask(), 0, 0, 0).toAabbs());
    }

    @Test
    void benchBuildingAndColliding() {
        final CellGrid whole = CellGrid.full(16, 16, 16, 16);
        final CellGrid carved = whole.copy();
        final IntArrayList holes = new IntArrayList();
        for (int y = 0; y < 16; y += 2) for (int z = 0; z < 16; z += 3) for (int x = 0; x < 16; x += 2) holes.add(carved.index(x, y, z));
        carved.remove(holes);
        final CellGrid checker = CellGrid.empty(16, 16, 16, 16);
        final IntArrayList on = new IntArrayList();
        for (int i = 0; i < checker.size(); i++) if ((checker.x(i) + checker.y(i) + checker.z(i)) % 2 == 0) on.add(i);
        checker.add(on);
        for (final CellGrid g : List.of(whole, carved, checker)) {
            final CellMask m = g.mask();
            VoxelShape s = null;
            final int runs = 200;
            long t0 = System.nanoTime();
            for (int i = 0; i < runs; i++) s = CellShapes.blockShape(m, 0, 0, 0);
            final long build = (System.nanoTime() - t0) / runs;
            final AABB player = new AABB(0.2, 1.0, 0.2, 0.8, 2.8, 0.8);
            double d = 0;
            t0 = System.nanoTime();
            for (int i = 0; i < runs * 10; i++) d += s.collide(Direction.Axis.Y, player, -0.5);
            final long collide = (System.nanoTime() - t0) / (runs * 10);
            // the block under the crosshair is clipped every frame (VoxelShape.clip builds toAabbs() on each call)
            final net.minecraft.world.phys.Vec3 eye = new net.minecraft.world.phys.Vec3(0.5, 1.6, -2);
            final net.minecraft.world.phys.Vec3 end = new net.minecraft.world.phys.Vec3(0.5, 0.2, 2);
            int hits = 0;
            t0 = System.nanoTime();
            for (int i = 0; i < runs; i++) if (s.clip(eye, end, net.minecraft.core.BlockPos.ZERO) != null) hits++;
            final long clip = (System.nanoTime() - t0) / runs;
            System.out.println("[bench] cell shape, " + g.solidCount() + " solid cells: build " + build / 1000.0 + " us, a fall's Y collide " + collide
                    + " ns, a crosshair clip " + clip / 1000.0 + " us (" + d + ", " + hits + ")");
        }
    }

    private static boolean intersects(final List<AABB> boxes, final AABB probe) {
        for (final AABB b : boxes) if (b.intersects(probe)) return true;
        return false;
    }
}
