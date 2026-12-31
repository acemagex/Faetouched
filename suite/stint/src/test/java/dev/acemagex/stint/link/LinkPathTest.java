package dev.acemagex.stint.link;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.AnchorFrame;
import dev.acemagex.heddle.api.AnchorFrames;
import dev.acemagex.heddle.api.PropPose;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The path over a sheet, what a drag closes of it, and where a look meets it, lying and upright. */
class LinkPathTest {

    private static final LinkPath SHEET = new LinkPath(12, 12);
    private static final double HALF_BAND = 1;
    private static final double RING = 0.8 / 12;

    @Test
    void thePathRunsAlongAGapAndBackAlongTheNext() {
        assertEquals(23, SHEET.perGap());
        assertEquals(253, SHEET.total());
        assertEquals(0.5, SHEET.x(0));
        assertEquals(11.5, SHEET.x(22));
        assertEquals(11.5, SHEET.x(23));
        assertEquals(0.5, SHEET.x(45));
        assertEquals(1, SHEET.y(22));
        assertEquals(2, SHEET.y(23));
    }

    /** Each link joins the two rings that lie half a ring from it, so a ring is closed with the later of its links to the row above. */
    @Test
    void aRingIsClosedWhenItHoldsTheRowAbove() {
        for (int done = 0; done <= SHEET.total(); done++) {
            for (int row = 1; row < 12; row++) {
                for (int c = 0; c < 12; c++) {
                    final double middle = c + (row % 2 == 0 ? 0.25 : 0.75);
                    boolean held = true;
                    for (int i = 0; i < SHEET.total(); i++) if (SHEET.y(i) == row && Math.abs(SHEET.x(i) - middle) < 0.3 && i >= done) held = false;
                    assertEquals(held, SHEET.closed(c, row, done), "ring " + c + " of row " + row + " after " + done + " links");
                }
            }
        }
    }

    @Test
    void oneFastDragTakesAWholeRow() {
        assertEquals(23, SHEET.sweep(0, -3, 1.2, 15, 0.8, HALF_BAND));
        assertEquals(46, SHEET.sweep(23, 15, 2, -3, 2.2, HALF_BAND));
        assertEquals(23, SHEET.sweep(0, -3, 1, 40, 1, HALF_BAND));
        // nor does the way back along the same line link the next row
        assertEquals(23, SHEET.sweep(23, 15, 1, -3, 1, HALF_BAND));
        assertEquals(46, SHEET.sweep(23, 15, 1.6, -3, 1.6, HALF_BAND));
    }

    @Test
    void howManyFramesADragTakesChangesNothing() {
        for (final int frames : new int[] {1, 2, 3, 7, 60, 500}) {
            int done = 0;
            for (int f = 0; f < frames; f++) done = SHEET.sweep(done, 12.0 * f / frames, 1, 12.0 * (f + 1) / frames, 1, HALF_BAND);
            assertEquals(23, done, frames + " frames");
        }
    }

    @Test
    void theWrongWayBesideThePathOrFarAheadDoesNothing() {
        assertEquals(5, SHEET.sweep(5, 1, 1, -4, 1, HALF_BAND));
        assertEquals(0, SHEET.sweep(0, 0, 2.1, 12, 2.1, HALF_BAND));
        assertEquals(0, SHEET.sweep(0, 4, 1, 12, 1, HALF_BAND));
        assertEquals(SHEET.total(), SHEET.sweep(SHEET.total(), 0, 11, 12, 11, HALF_BAND));
    }

    @Test
    void aDragMayBeginALittlePastTheNextLink() {
        assertEquals(23, SHEET.sweep(0, 1.6, 1, 12, 1, HALF_BAND));
    }

    /** A drag that leaves the path half way stops there; one that comes back a little late goes on. */
    @Test
    void leavingThePathCostsNothing() {
        final int left = SHEET.sweep(0, 0, 1, 6, 4, HALF_BAND);
        assertTrue(left > 0 && left < 8, "left after " + left);
        assertEquals(left, SHEET.sweep(left, 6, 4, 3, 6, HALF_BAND));
        assertEquals(23, SHEET.sweep(left, SHEET.x(left), 1, 12, 1, HALF_BAND));
    }

    /**
     * Turning on the spot without looking up or down draws a bow on a board that lies, not a line: over the row nearest to a player
     * who stands close, one and a half rows deep. Aimed so that the row lies in the middle of the bow, a turn takes all of it, at
     * any pace, or a player had to follow the bow by hand.
     */
    @Test
    void turningOnTheSpotTakesAWholeRow() {
        for (final LinkLie lie : new LinkLie[] {new LinkLie(BlockPos.ZERO, Direction.SOUTH, false), new LinkLie(BlockPos.ZERO, Direction.SOUTH, true)}) {
            for (int gap = 0; gap < 11; gap++) {
                final int first = gap * SHEET.perGap();
                final Vec3 eye = lie.upright() ? new Vec3(0.5, 0.9, 1.6) : new Vec3(0.5, 1.6, 1.5);
                // from the row's one end to its other, a little past both, at one pitch: between that of its ends and that of its middle
                final Vec3 a = lie.world(SHEET.x(first), SHEET.y(first), LinkLie.LIFT, SHEET, RING).subtract(eye);
                final Vec3 b = lie.world(SHEET.x(first + 22), SHEET.y(first), LinkLie.LIFT, SHEET, RING).subtract(eye);
                final Vec3 m = lie.world(6, SHEET.y(first), LinkLie.LIFT, SHEET, RING).subtract(eye);
                final double from = Math.atan2(a.x, -a.z);
                final double to = Math.atan2(b.x, -b.z);
                final double pitch = (Math.atan2(a.y, Math.hypot(a.x, a.z)) + Math.atan2(m.y, Math.hypot(m.x, m.z))) / 2;
                for (final int frames : new int[] {2, 5, 40}) {
                    int done = first;
                    double[] last = null;
                    for (int f = 0; f <= frames; f++) {
                        final double yaw = from + (to - from) * (1.1 * f / frames - 0.05);
                        final double[] at = lie.meets(eye, new Vec3(Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), -Math.cos(yaw) * Math.cos(pitch)), SHEET, RING);
                        done = SHEET.sweep(done, (last == null ? at : last)[0], (last == null ? at : last)[1], at[0], at[1], HALF_BAND);
                        last = at;
                    }
                    assertTrue(done >= first + 23, "row " + gap + (lie.upright() ? " upright" : " lying") + " in " + frames + " frames: " + (done - first) + " links");
                }
            }
        }
    }

    /** The aim and the drawing agree: a look at a place on the sheet meets it there, and the model's corner is drawn at that same place. */
    @Test
    void whereALookMeetsTheSheetIsWhereItIsDrawn() {
        final BlockPos pos = new BlockPos(5, 60, -7);
        for (final Direction facing : Direction.Plane.HORIZONTAL) {
            for (final boolean upright : new boolean[] {false, true}) {
                final LinkLie lie = new LinkLie(pos, facing, upright);
                final Vec3 eye = lie.middle().add(Vec3.atLowerCornerOf(lie.front().getNormal()).scale(1.4)).add(0.3, 0.2, 0.1);
                final PropPose pose = lie.pose(SHEET, RING);
                final AnchorFrame.Frame posed = AnchorFrames.posed(AnchorFrames.of(lie.anchor()), pose.offset(), pose.rotation());
                for (final double[] at : new double[][] {{0, 0}, {12, 0}, {3, 11}}) {
                    final Vec3 there = lie.world(at[0], at[1], 0, SHEET, RING);
                    assertArrayEquals(at, lie.meets(eye, lie.world(at[0], at[1], LinkLie.LIFT, SHEET, RING).subtract(eye).normalize(), SHEET, RING), 1e-6);
                    final Vec3 drawn = AnchorFrames.modelToWorld(posed, pose.scale(), pose.pivot(), new Vec3(at[0], 0, at[1]));
                    assertTrue(drawn.distanceTo(there) < 1e-4, facing + (upright ? " upright " : " lying ") + drawn + " is not " + there);
                }
                assertNull(lie.meets(eye, eye.subtract(lie.middle()).normalize(), SHEET, RING), "a look away from it");
                assertNotNull(lie.meets(eye, lie.middle().subtract(eye).normalize(), SHEET, RING));
            }
        }
    }

    @Test
    void whatIsWrittenOnTheRingsFitsAPlanThatChanged() {
        assertEquals(100, new LinkBoards.Links(100, 253).in(253));
        assertEquals(50, new LinkBoards.Links(100, 200).in(100));
        assertEquals(99, new LinkBoards.Links(200, 200).in(100));
        assertEquals(0, LinkBoards.Links.NONE.in(253));
    }
}
