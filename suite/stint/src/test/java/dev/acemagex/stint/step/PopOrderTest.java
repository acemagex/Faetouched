package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The order a finish takes blocks in (docs/api-sketch-0.11.md, section 4). */
class PopOrderTest {

    private static final double UP = 1.02;

    private static BlockPos at(final int x, final int y, final int z) {
        return new BlockPos(x, y, z);
    }

    /** A line along x, just over the top of the blocks at height 0. */
    private static List<Vec3> along(final double from, final double to) {
        return List.of(new Vec3(from, UP, 0.5), new Vec3(to, UP, 0.5));
    }

    @Test
    void blocksGoAsTheLineReachesThemWhateverTheirOrderInTheTarget() {
        final List<BlockPos> members = List.of(at(2, 0, 0), at(0, 0, 0), at(3, 0, 0), at(1, 0, 0));
        assertEquals(List.of(1, 3, 0, 2), PopOrder.order(List.of(along(0.5, 3.5)), members, null));
        assertEquals(List.of(2, 0, 3, 1), PopOrder.order(List.of(along(3.5, 0.5)), members, null));
    }

    @Test
    void aBlocksPlaceIsWhereTheLineFirstComesNearestNotTheMiddleOfThatStretch() {
        final PopOrder.Place p = PopOrder.place(List.of(along(0.5, 3.5)), at(2, 0, 0));
        assertEquals(1.5, p.along(), 1e-4);
        assertEquals(0.02, p.distance(), 1e-9);
    }

    @Test
    void aBlockOffTheWebGoesWithItsNearestPointAfterTheBlockOnIt() {
        // one below the second block: the same stretch of line, a block further off
        final List<BlockPos> members = List.of(at(1, -1, 0), at(2, 0, 0), at(1, 0, 0), at(0, 0, 0));
        assertEquals(List.of(3, 2, 0, 1), PopOrder.order(List.of(along(0.5, 2.5)), members, null));
    }

    @Test
    void legsAreCountedEndToEnd() {
        final List<List<Vec3>> legs = List.of(along(5.5, 6.5), along(0.5, 1.5));
        assertEquals(List.of(2, 3, 0, 1), PopOrder.order(legs, List.of(at(0, 0, 0), at(1, 0, 0), at(5, 0, 0), at(6, 0, 0)), null));
        assertEquals(1.5, PopOrder.place(legs, at(1, 0, 0)).along(), 1e-4);
    }

    @Test
    void aLineThatComesBackCountsItsFirstPass() {
        final List<Vec3> there = List.of(new Vec3(0.5, UP, 0.5), new Vec3(2.5, UP, 0.5), new Vec3(0.5, UP, 0.5));
        assertEquals(0, PopOrder.place(List.of(there), at(0, 0, 0)).along(), 1e-9);
    }

    /** Out along a slope and back over the same line: both passes are as near but for the last digits of the sums. */
    private static PopOrder.Place outAndBack(final Vec3 from, final Vec3 to, final BlockPos block) {
        return PopOrder.place(List.of(List.of(from, to, from)), block);
    }

    @Test
    void onASlopeTooTheFirstPassCounts() {
        final Vec3 from = new Vec3(0, 1, 0);
        final Vec3 to = new Vec3(0.5, 1, 2.5);
        final double along = outAndBack(from, to, at(1, 0, 1)).along();
        assertTrue(along <= from.distanceTo(to), "on the way out, not back: " + along);
    }

    @Test
    void andFarFromTheWorldsMiddle() {
        final int x = 29_000_000;
        final Vec3 from = new Vec3(x, 1, 0);
        final Vec3 to = new Vec3(x + 3, 1, 3);
        final double along = outAndBack(from, to, at(x + 1, 0, 0)).along();
        assertTrue(along <= from.distanceTo(to), "on the way out, not back: " + along);
    }

    @Test
    void ofTwoPassesTheNearerOneCounts() {
        final List<Vec3> far = List.of(new Vec3(0.5, 3, 0.5), new Vec3(1.5, 3, 0.5));
        assertEquals(1, PopOrder.place(List.of(far, along(0.5, 1.5)), at(0, 0, 0)).along(), 1e-9);
    }

    @Test
    void blocksAtTheSamePlaceGoInMemberOrder() {
        final List<Vec3> between = List.of(new Vec3(0.5, UP, 1), new Vec3(1.5, UP, 1));
        assertEquals(List.of(0, 1), PopOrder.order(List.of(between), List.of(at(0, 0, 1), at(0, 0, 0)), null));
        assertEquals(List.of(0, 1), PopOrder.order(List.of(between), List.of(at(0, 0, 0), at(0, 0, 1)), null));
    }

    @Test
    void withNoLineTheyGoFromTheFirstPropOrInMemberOrder() {
        final List<BlockPos> members = List.of(at(3, 0, 0), at(0, 0, 0), at(1, 0, 0));
        assertNull(PopOrder.place(List.of(), at(0, 0, 0)));
        assertEquals(List.of(1, 2, 0), PopOrder.order(List.of(), members, new Vec3(0, 0.5, 0.5)));
        assertEquals(List.of(0, 1, 2), PopOrder.order(List.of(), members, null));
    }

    @Test
    void aBuriedBlockNeverGoesBeforeTheOneOnTopOfItHoweverFarFromTheWorldsMiddle() {
        final int x = 29_000_000;
        final List<Vec3> line = List.of(new Vec3(x + 0.5, UP, 0.5), new Vec3(x + 3.5, UP, 0.5));
        final List<BlockPos> members = List.of(at(x + 1, -3, 0), at(x + 1, 0, 0), at(x + 2, -1, 0), at(x + 2, 0, 0));
        assertEquals(List.of(1, 0, 3, 2), PopOrder.order(List.of(line), members, null));
    }
}
