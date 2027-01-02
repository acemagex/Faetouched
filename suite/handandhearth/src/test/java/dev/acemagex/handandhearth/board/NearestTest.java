package dev.acemagex.handandhearth.board;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** Which station a board serves. */
class NearestTest {

    private static final BlockPos BOARD = new BlockPos(100, 64, -100);

    private static BlockPos of(final Direction front, final BlockPos... stations) {
        final Optional<BlockPos> one = Nearest.of(List.of(stations), BOARD, front);
        // in whatever order the world names them
        assertEquals(one, Nearest.of(List.of(stations).reversed(), BOARD, front));
        return one.orElseThrow();
    }

    @Test
    void theNearestIsServed() {
        assertEquals(BOARD.east(), of(Direction.SOUTH, BOARD.west(2), BOARD.east()));
        // one across the corner is farther than one straight ahead
        assertEquals(BOARD.south(2), of(Direction.SOUTH, BOARD.offset(-2, 0, 1), BOARD.south(2)));
        assertTrue(Nearest.of(List.of(), BOARD, Direction.SOUTH).isEmpty());
    }

    /** Looking at a board that faces south, west is on the left; and so on around. */
    @Test
    void ofTwoEquallyNearTheLeftOne() {
        for (final Direction front : Direction.Plane.HORIZONTAL) {
            final Direction right = front.getCounterClockWise();
            assertEquals(BOARD.relative(right.getOpposite(), 2), of(front, BOARD.relative(right, 2), BOARD.relative(right.getOpposite(), 2)), "front " + front);
        }
        assertEquals(BOARD.west(2), of(Direction.SOUTH, BOARD.west(2), BOARD.east(2)));
    }

    @Test
    void neitherLeftNorRightIsStillOneAnswer() {
        of(Direction.SOUTH, BOARD.above(2), BOARD.below(2));
        of(Direction.EAST, BOARD.east(2), BOARD.west(2));
    }

    /** Three blocks along each axis, corners too. */
    @Test
    void reachIsThreeEachWay() {
        assertTrue(Nearest.within(BOARD, BOARD.offset(3, -3, 3)) && Nearest.within(BOARD, BOARD.west(3)));
        assertFalse(Nearest.within(BOARD, BOARD.offset(0, 4, 0)) || Nearest.within(BOARD, BOARD.west(4)) || Nearest.within(BOARD, BOARD.north(4)));
    }
}
