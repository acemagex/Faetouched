package dev.acemagex.effluvia.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** What a caller of {@link GasLevel} can do that no recorded trace does. */
class GasLevelTest {

    private final Room room = new Room();
    private final GasLevel level = new GasLevel(room, NoSurroundings.INSTANCE,
            Rules.none(List.of(new Gas("steam", true, -600, 1, 0, Gas.NO_CEILING, Map.of(), 0))), "a:world", 0, 100, false);
    private final GasEngine engine = new GasEngine(() -> 0.5);

    @Test
    void pouringNothingOrLessIsIgnored() {
        level.pour(0, 1, 0, 0, 100);
        level.pour(0, 1, 0, 0, 0);
        level.pour(0, 1, 0, 0, -60);
        assertEquals(100, level.pouredAt(0, 1, 0, 0));
    }

    @Test
    void aBlockedPipeEndNeverRunsOver() {
        level.pour(0, 1, 0, 0, Integer.MAX_VALUE);
        level.pour(0, 1, 0, 0, 125);
        assertEquals(Integer.MAX_VALUE, level.pouredAt(0, 1, 0, 0));
    }

    @Test
    void wakingForGasLeavesOtherCellsAlone() {
        level.wakeIfGas(0, 1, 0, 5);
        assertEquals(0, level.queued());
        room.write(0, 1, 0, CellAccess.gas(0, 1), CellAccess.AIR);
        level.wakeIfGas(0, 1, 0, 5);
        assertEquals(1, level.queued());
    }

    @Test
    void aReleasedCellMovesAgain() {
        room.write(0, 1, 0, CellAccess.gas(0, 1), CellAccess.AIR);
        level.hold(0, 1, 0, 1000);
        level.wake(0, 1, 0, 1);
        engine.tick(List.of(level), 1);
        assertTrue(room.read(0, 1, 0) >= 0, "a held cell moved");
        assertEquals(0, level.queued());
        level.release(0, 1, 0, 1);
        engine.tick(List.of(level), 2);
        assertFalse(room.read(0, 1, 0) >= 0, "a released cell stayed");
    }

    /** Open air. */
    private static final class Room implements CellAccess {
        private final Map<Long, Integer> cells = new HashMap<>();

        @Override
        public int read(final int x, final int y, final int z) {
            return cells.getOrDefault(Pos.of(x, y, z), AIR);
        }

        @Override
        public boolean write(final int x, final int y, final int z, final int cell, final int had) {
            cells.put(Pos.of(x, y, z), cell);
            return true;
        }

        @Override
        public boolean settle(final int x, final int y, final int z, final int gas) {
            return false;
        }
    }
}
