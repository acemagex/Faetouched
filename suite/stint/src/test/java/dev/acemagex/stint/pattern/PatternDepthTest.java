package dev.acemagex.stint.pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.CellMask;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** B-216 (docs/api-sketch-patterns.md, 4.7): the box, the patch of a face that is pushed or pulled, and how deep either goes. */
class PatternDepthTest {

    private static final Size LOG = Size.LOG;
    private static final double TURN = Math.toRadians(1.5);

    private static int at(final int x, final int y, final int z) {
        return LOG.index(x, y, z);
    }

    /** Every cell of a box, both corners in it. */
    private static IntArrayList block(final int x0, final int y0, final int z0, final int x1, final int y1, final int z1) {
        final IntArrayList out = new IntArrayList();
        for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) out.add(at(x, y, z));
        return out;
    }

    private static CellMask mask(final IntList... parts) {
        final IntArrayList all = new IntArrayList();
        for (final IntList p : parts) all.addAll(p);
        return LOG.mask(all);
    }

    // ---- the box ---------------------------------------------------------------------------------------------------

    @Test
    void aBoxIsItsRectangleLayerByLayer() {
        final IntList base = PatternShapes.plane(LOG, at(3, 4, 9), at(6, 8, 2), Direction.Axis.Z);
        assertEquals(block(3, 4, 9, 6, 8, 9), base);
        assertEquals(base, PatternShapes.box(LOG, base, Direction.NORTH, 1));
        assertEquals(block(3, 4, 5, 6, 8, 9), PatternShapes.box(LOG, base, Direction.NORTH, 5));
        assertEquals(block(3, 4, 9, 6, 8, 11), PatternShapes.box(LOG, base, Direction.SOUTH, 3));
        // past the edge there is nothing
        assertEquals(block(3, 4, 0, 6, 8, 9), PatternShapes.box(LOG, base, Direction.NORTH, 40));
    }

    @Test
    void theEdgeIsCountedFromTheCellItself() {
        for (final Direction d : Direction.values()) {
            final Vec3i c = new Vec3i(5, 7, 9);
            final int n = PatternShapes.toEdge(LOG, LOG.index(c), d);
            assertTrue(LOG.inside(c.relative(d, n - 1)), d.toString());
            assertFalse(LOG.inside(c.relative(d, n)), d.toString());
        }
    }

    // ---- the patch -------------------------------------------------------------------------------------------------

    @Test
    void aWholeLogsFaceIsOnePatchOnEverySide() {
        final CellMask full = mask(block(0, 0, 0, 15, 31, 15));
        for (final Direction d : Direction.values()) {
            final int cell = d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? at(15, 31, 15) : at(0, 0, 0);
            assertEquals(d.getAxis() == Direction.Axis.Y ? 256 : 512, PatternFaces.patch(full, cell, d).size(), d.toString());
        }
        assertTrue(PatternFaces.patch(full, at(8, 8, 8), Direction.SOUTH).isEmpty(), "a covered face is no patch");
    }

    @Test
    void aPatchJoinsByEdgesAloneAndStopsWhereItIsCovered() {
        final IntList slab = block(2, 2, 5, 9, 4, 5);
        // touching the slab's corner alone, level with it
        final IntList corner = IntList.of(at(10, 5, 5));
        // a bar of wood standing on the slab cuts its open face in two
        final IntList bar = block(5, 2, 6, 5, 4, 6);
        final CellMask m = mask(slab, corner, bar);
        assertEquals(block(2, 2, 5, 4, 4, 5), PatternFaces.patch(m, at(2, 2, 5), Direction.SOUTH));
        assertEquals(block(6, 2, 5, 9, 4, 5), PatternFaces.patch(m, at(9, 4, 5), Direction.SOUTH));
        assertEquals(corner, PatternFaces.patch(m, at(10, 5, 5), Direction.SOUTH));
        assertEquals(bar, PatternFaces.patch(m, at(5, 3, 6), Direction.SOUTH));
        // from behind nothing covers it
        assertEquals(slab, PatternFaces.patch(m, at(5, 3, 5), Direction.NORTH));
        assertTrue(PatternFaces.patch(m, at(0, 0, 0), Direction.SOUTH).isEmpty(), "an empty cell has no face");
        assertTrue(PatternFaces.patch(m, -1, Direction.SOUTH).isEmpty());
    }

    // ---- pushing and pulling ---------------------------------------------------------------------------------------

    @Test
    void pullingAddsInFrontAndStopsAtWoodAndAtTheEdge() {
        final IntList slab = block(2, 2, 5, 4, 2, 5);
        // in front of one cell of the slab, three empty cells on
        final IntList wall = IntList.of(at(3, 2, 9));
        final CellMask m = mask(slab, wall);
        final IntList patch = PatternFaces.patch(m, at(2, 2, 5), Direction.SOUTH);
        assertEquals(slab, patch);
        assertEquals(block(2, 2, 6, 4, 2, 6), PatternFaces.layers(m, patch, Direction.SOUTH, true, 1));
        final IntArrayList all = block(2, 2, 6, 2, 2, 15);
        all.addAll(block(3, 2, 6, 3, 2, 8));
        all.addAll(block(4, 2, 6, 4, 2, 15));
        all.sort(null);
        assertEquals(all, PatternFaces.layers(m, patch, Direction.SOUTH, true, 99));
        assertEquals(10, PatternFaces.most(m, patch, Direction.SOUTH, true));
        assertEquals(IntList.of(at(2, 2, 10), at(3, 2, 8), at(4, 2, 10)), PatternFaces.moved(m, patch, Direction.SOUTH, true, 5));
        // a face at the log's own edge cannot go out
        final CellMask edge = mask(block(0, 0, 15, 3, 3, 15));
        assertEquals(0, PatternFaces.most(edge, PatternFaces.patch(edge, at(0, 0, 15), Direction.SOUTH), Direction.SOUTH, true));
    }

    @Test
    void pushingTakesThePatchAndStopsWhereItBreaksThrough() {
        // a wall four thick with a hollow behind part of it, and wood again behind the hollow
        final CellMask m = LOG.mask(without(block(2, 2, 2, 4, 2, 10), block(3, 2, 7, 3, 2, 8)));
        final IntList patch = PatternFaces.patch(m, at(2, 2, 10), Direction.SOUTH);
        assertEquals(block(2, 2, 10, 4, 2, 10), patch);
        assertEquals(patch, PatternFaces.layers(m, patch, Direction.SOUTH, false, 1));
        final IntArrayList four = block(2, 2, 7, 2, 2, 10);
        four.addAll(block(3, 2, 9, 3, 2, 10));
        four.addAll(block(4, 2, 7, 4, 2, 10));
        four.sort(null);
        assertEquals(four, PatternFaces.layers(m, patch, Direction.SOUTH, false, 4));
        assertEquals(9, PatternFaces.most(m, patch, Direction.SOUTH, false));
        // where it broke through there is no surface left to light
        assertEquals(IntList.of(at(2, 2, 6), at(4, 2, 6)), PatternFaces.moved(m, patch, Direction.SOUTH, false, 4));
    }

    private static IntList without(final IntList all, final IntList less) {
        final IntArrayList out = new IntArrayList(all);
        out.removeAll(less);
        return out;
    }

    @Test
    void aPulledLayerPushedBackLeavesThePatternAsItWas() {
        final CellMask m = mask(block(0, 0, 0, 15, 31, 7));
        for (int n = 1; n <= 8; n++) {
            final IntList patch = PatternFaces.patch(m, at(4, 4, 7), Direction.SOUTH);
            final CellMask out = EditHistory.changed(m, IntList.of(), PatternFaces.layers(m, patch, Direction.SOUTH, true, n));
            final IntList now = PatternFaces.patch(out, at(4, 4, 7 + n), Direction.SOUTH);
            assertEquals(512 * (8 + n), out.count());
            assertEquals(m, EditHistory.changed(out, PatternFaces.layers(out, now, Direction.SOUTH, false, n), IntList.of()));
        }
    }

    // ---- how deep --------------------------------------------------------------------------------------------------

    private static Vec3 way(final Direction d) {
        return new Vec3(d.getStepX(), d.getStepY(), d.getStepZ());
    }

    @Test
    void seenFromTheSideTheCrosshairIsFollowedLayerByLayer() {
        final Vec3 through = new Vec3(8, 16, 8);
        for (final Direction d : Direction.values()) {
            // off to a side of the way it goes, and a little behind its start
            final Vec3 side = d.getAxis() == Direction.Axis.Y ? new Vec3(30, 0, 20) : new Vec3(d.getStepZ() * 30, 18, d.getStepX() * 30);
            final Vec3 eye = through.add(side).subtract(way(d).scale(12));
            final Depth depth = new Depth(eye, through.subtract(eye).normalize(), new Vec3(0, 1, 0), through, d, 1, 8, TURN);
            for (int k = 0; k < 8; k++) {
                // anywhere within a layer is that layer, and a shake of less than one is none
                for (final double in : new double[] {0.05, 0.5, 0.95}) {
                    depth.look(eye, through.add(way(d).scale(k + in)).subtract(eye).normalize());
                    assertEquals(1 + k, depth.layers(), d + " " + k + " " + in);
                }
            }
            depth.look(eye, through.add(way(d).scale(60)).subtract(eye).normalize());
            assertEquals(8, depth.layers(), "no more than there are");
            depth.look(eye, through.subtract(way(d).scale(5)).subtract(eye).normalize());
            assertEquals(1, depth.layers(), "never fewer than one");
        }
    }

    @Test
    void seenEndOnLookingUpIsDeeperWhicheverWayItGoes() {
        final Vec3 through = new Vec3(8, 16, 16);
        final Vec3 eye = new Vec3(8, 16, 50);
        final Vec3 straight = new Vec3(0, 0, -1);
        for (final Direction d : new Direction[] {Direction.NORTH, Direction.SOUTH}) {
            final Depth depth = new Depth(eye, straight, new Vec3(0, 1, 0), through, d, 1, 16, TURN);
            for (int k = 0; k < 10; k++) {
                final double a = TURN * (k + 0.5);
                depth.look(eye, new Vec3(0, Math.sin(a), -Math.cos(a)));
                assertEquals(1 + k, depth.layers(), d + " " + k);
            }
            // a turn to the side is neither
            depth.look(eye, new Vec3(Math.sin(0.2), 0, -Math.cos(0.2)));
            assertEquals(1, depth.layers());
        }
    }

    @Test
    void aShakeEndOnIsNoLayerEither() {
        final Depth depth = new Depth(new Vec3(8, 16, 50), new Vec3(0, 0, -1), new Vec3(0, 1, 0), new Vec3(8, 16, 16), Direction.NORTH, 1, 16, TURN);
        assertFalse(depth.look(new Vec3(8.2, 16.1, 50), new Vec3(0.01, 0.01, -1).normalize()));
        assertEquals(1, depth.layers());
    }

    @Test
    void theWheelSetsItAndLookingThenLeavesItAlone() {
        final Vec3 eye = new Vec3(8, 16, 50);
        final Depth depth = new Depth(eye, new Vec3(0, 0, -1), new Vec3(0, 1, 0), new Vec3(8, 16, 16), Direction.NORTH, 1, 4, TURN);
        assertFalse(depth.scroll(-1), "one layer is the least");
        assertTrue(depth.byWheel());
        assertTrue(depth.scroll(1));
        assertEquals(2, depth.layers());
        assertFalse(depth.look(eye, new Vec3(0, 0.2, -1).normalize()));
        assertEquals(2, depth.layers());
        for (int i = 0; i < 9; i++) depth.scroll(1);
        assertEquals(4, depth.layers());
    }

    @Test
    void lookedAtFromElsewhereItKeepsWhatItHasAndGoesOn() {
        final Vec3 through = new Vec3(8, 16, 16);
        final Vec3 eye = new Vec3(8, 16, 50);
        Depth depth = new Depth(eye, new Vec3(0, 0, -1), new Vec3(0, 1, 0), through, Direction.NORTH, 1, 16, TURN);
        depth.look(eye, new Vec3(0, Math.sin(TURN * 4.5), -Math.cos(TURN * 4.5)));
        assertEquals(5, depth.layers());
        // the log turned a quarter: the same depth seen from its side
        final Vec3 side = new Vec3(45, 16, 12);
        depth = depth.again(side, new Vec3(-1, 0, 0), new Vec3(0, 1, 0));
        assertEquals(5, depth.layers());
        assertFalse(depth.look(side, new Vec3(-1, 0, 0)), "the turn itself is no layer");
        depth.look(side, new Vec3(8, 16, 12 - 2.5).subtract(side).normalize());
        assertEquals(7, depth.layers());
        depth.scroll(1);
        assertTrue(depth.again(eye, new Vec3(0, 0, -1), new Vec3(0, 1, 0)).byWheel(), "what the wheel set stays the wheel's");
    }
}
