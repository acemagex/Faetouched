package dev.acemagex.effluvia.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** What a caller of {@link GasLevel} can do that no recorded trace does. */
class GasLevelTest {

    private final Room room = new Room();
    private final GasLevel level = new GasLevel(room, NoSurroundings.INSTANCE,
            Rules.none(List.of(new Gas("steam", true, -600, 1, 0, Gas.NO_CEILING, Map.of(), 0))), "a:world", 0, 100, false);
    private final GasEngine engine = new GasEngine(() -> 0.5);

    @Test
    void theRoomAroundACellIsWhatAddingFills() {
        room.write(0, 1, 0, CellAccess.gas(0, 5), CellAccess.AIR);
        room.write(0, 2, 0, CellAccess.gas(0, 8), CellAccess.AIR);
        // A blocked side takes nothing, and takes nothing away from the rest.
        room.write(1, 1, 0, CellAccess.BLOCKED, CellAccess.AIR);
        assertEquals(3 + 3 * 8, level.roomAround(0, 1, 0, 0));
        assertEquals(CellAccess.gas(0, 5), level.cellAt(0, 1, 0), "asking changed the cell");
        assertEquals(13, level.add(0, 1, 0, 0, 40, 1));
        assertEquals(0, level.roomAround(0, 1, 0, 0));
    }

    @Test
    void aStilledCellForgetsAllItWaitedFor() {
        room.write(0, 1, 0, CellAccess.gas(0, 4), CellAccess.AIR);
        room.write(3, 1, 0, CellAccess.gas(0, 4), CellAccess.AIR);
        level.wake(0, 1, 0, 1);
        level.wake(3, 1, 0, 1);
        level.pour(0, 1, 0, 0, 1000);
        level.still(0, 1, 0);
        assertEquals(1, level.queued());
        assertEquals(-1, level.dueAt(0, 1, 0, -1));
        assertEquals(0, level.pouredAt(0, 1, 0, 0));
        engine.tick(List.of(level), 1);
        assertEquals(CellAccess.gas(0, 4), room.read(0, 1, 0), "a stilled cell moved");
        assertEquals(CellAccess.AIR, room.read(3, 1, 0), "the other cell did not move");
        level.still(0, 1, 0);
        level.hold(0, 1, 0, 100);
        level.still(0, 1, 0);
        level.wake(0, 1, 0, 2);
        engine.tick(List.of(level), 2);
        assertEquals(CellAccess.AIR, room.read(0, 1, 0), "a stilled cell was still held when it was woken again");
    }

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

    @Test
    void gasInAChunkThatDoesNotTickWaitsForIt() {
        final long[] stopped = {Pos.chunk(Pos.of(0, 1, 0))};
        room.write(0, 1, 0, CellAccess.gas(0, 1), CellAccess.AIR);
        room.write(100, 1, 0, CellAccess.gas(0, 1), CellAccess.AIR);
        level.wake(0, 1, 0, 1);
        level.wake(100, 1, 0, 1);
        level.sortChunks(chunk -> chunk != stopped[0], 1);
        engine.tick(List.of(level), 1);
        assertTrue(room.read(0, 1, 0) >= 0, "gas moved in a chunk that does not tick");
        assertFalse(room.read(100, 1, 0) >= 0, "gas stayed in a chunk that ticks");
        level.sortChunks(chunk -> true, 2);
        engine.tick(List.of(level), 2);
        assertFalse(room.read(0, 1, 0) >= 0, "gas stayed when its chunk ticked again");
    }

    @Test
    void aRestoredCellMovesOnceItsChunkTicks() {
        room.write(0, 1, 0, CellAccess.gas(0, 1), CellAccess.AIR);
        level.restore(Pos.of(0, 1, 0), 1);
        engine.tick(List.of(level), 1);
        assertTrue(room.read(0, 1, 0) >= 0, "it moved before its chunk was looked at");
        level.sortChunks(chunk -> true, 2);
        engine.tick(List.of(level), 2);
        assertFalse(room.read(0, 1, 0) >= 0);
    }

    private static Gas named(final String key, final int settleAfter) {
        return new Gas(key, settleAfter == 0, settleAfter == 0 ? -600 : 600, 1, 0, Gas.NO_CEILING, Map.of("a:world", 50), settleAfter);
    }

    private GasLevel world(final String... gases) {
        return new GasLevel(room, NoSurroundings.INSTANCE, Rules.none(Stream.of(gases).map(g -> named(g, 0)).toList()), "a:world", 0, 100, false);
    }

    @Test
    void newRulesKeepWhatWaitsIsHeldAndWasPouredIn() {
        final GasLevel before = world("steam", "smoke", "gone");
        before.wake(0, 1, 0, 7);
        before.hold(0, 1, 0, 1000);
        before.prime(Pos.of(2, 1, 0), 5);
        before.pour(5, 1, 0, 1, 60);
        before.pour(5, 1, 0, 2, 70);
        // The new load counts the gases in another order, and one is no more.
        final GasLevel after = new GasLevel(before, room, NoSurroundings.INSTANCE,
                Rules.none(List.of(named("mist", 0), named("smoke", 0), named("steam", 0)).reversed()));
        assertEquals(7, after.dueAt(0, 1, 0, -1));
        assertTrue(after.takePrimed(Pos.of(2, 1, 0)), "gas set alight was forgotten");
        assertEquals(60, after.pouredAt(5, 1, 0, 1));
        assertEquals(0, after.pouredAt(5, 1, 0, 0) + after.pouredAt(5, 1, 0, 2));
        room.write(0, 1, 0, CellAccess.gas(0, 1), CellAccess.AIR);
        engine.tick(List.of(after), 7);
        assertTrue(room.read(0, 1, 0) >= 0, "a held cell moved after a data load");
    }

    @Test
    void newRulesFollowTheirGasByName() {
        final GasLevel before = world("steam", "smoke");
        before.pour(5, 1, 0, 0, 60);
        final GasLevel after = new GasLevel(before, room, NoSurroundings.INSTANCE, Rules.none(List.of(named("smoke", 0), named("steam", 0))));
        assertEquals(60, after.pouredAt(5, 1, 0, 1));
        assertEquals(0, after.pouredAt(5, 1, 0, 0));
    }

    @Test
    void newRulesKeepHowLongACellLayStillAndTheCeiling() {
        final Gas dew = named("dew", 10);
        final List<Gas> gases = List.of(dew, named("steam", 0));
        final GasLevel before = new GasLevel(room, NoSurroundings.INSTANCE, Rules.none(gases), "a:world", 0, 100, false);
        room.floor = true;
        room.write(0, 1, 0, CellAccess.gas(0, 8), CellAccess.AIR);
        before.wake(0, 1, 0, 1);
        engine.tick(List.of(before), 1);
        final GasLevel after = new GasLevel(before, room, NoSurroundings.INSTANCE, Rules.none(gases));
        engine.tick(List.of(after), 11);
        assertEquals(List.of(Pos.of(0, 1, 0)), room.settled, "it should settle 10 ticks after it first lay still, not after the data load");
        assertTrue(after.isAtCeiling(Pos.of(0, 50, 0), 1));
        assertFalse(after.isAtCeiling(Pos.of(0, 49, 0), 1));
    }

    @Test
    void anUnloadedChunkLeavesNothingBehind() {
        level.wake(0, 1, 0, 5);
        level.layStill(Pos.of(1, 1, 0), 0, 1);
        level.hold(3, 1, 0, 1000);
        level.hold(100, 1, 0, 1000);
        level.prime(Pos.of(2, 1, 0), 5);
        level.wake(100, 1, 0, 5);
        level.forgetChunk(Pos.chunk(Pos.of(0, 1, 0)));
        assertEquals(1, level.queued());
        assertEquals(-1, level.dueAt(0, 1, 0, -1));
        assertFalse(level.takePrimed(Pos.of(2, 1, 0)));
        assertFalse(level.isHeld(Pos.of(3, 1, 0), 5));
        assertTrue(level.isHeld(Pos.of(100, 1, 0), 5));
        level.layStill(Pos.of(1, 1, 0), 0, 40);
        assertEquals(40, level.dueAt(1, 1, 0, -1), "it was remembered as lying still since before the chunk went");
    }

    /** A block told of the new gas may be a pipe end that pours at once, here or elsewhere. */
    @Test
    void gasPouredInWhileGasAppearsIsKept() {
        level.pour(5, 1, 0, 0, 130);
        // A second place, for a walk over the places themselves ends unharmed when the last one gains a neighbour.
        level.pour(7, 1, 0, 0, 30);
        room.told = () -> {
            room.told = null;
            level.pour(9, 1, 0, 0, 200);
            level.pour(5, 1, 0, 0, 30);
        };
        level.drainPoured(1);
        assertEquals(35, level.pouredAt(5, 1, 0, 0));
        assertEquals(30, level.pouredAt(7, 1, 0, 0));
        assertEquals(200, level.pouredAt(9, 1, 0, 0));
        level.drainPoured(2);
        assertEquals(75, level.pouredAt(9, 1, 0, 0));
    }

    /**
     * A block told that gas appeared beside it may take gas or put some in at once, while the cell that gas comes from still
     * holds all of it. That cell is closed until the move is done, or what is taken is there twice and what is put in is lost.
     */
    @Test
    void aBlockToldOfAMoveCannotTouchTheGasThatMoves() {
        room.write(0, 1, 0, CellAccess.gas(0, 4), CellAccess.AIR);
        level.wake(0, 1, 0, 1);
        room.told = () -> {
            room.told = null;
            assertEquals(CellAccess.gas(0, 4), room.read(0, 1, 0), "the cell was told of too late to show anything");
            assertEquals(0, level.take(0, 1, 0, 3, 1), "gas was taken that had moved on");
            assertEquals(4 + 4 * 8, level.roomAround(0, 1, 0, 0), "the room asked for is not the room there is");
            assertEquals(0, level.add(0, 1, 0, 0, 2, 1));
            assertEquals(4, level.take(0, 2, 0, 4, 1), "gas that has arrived is anyone's");
        };
        engine.tick(List.of(level), 1);
        assertEquals(2, room.layers(), "4 layers, 2 more, and 4 taken");
    }

    @Test
    void aCellIsOpenAgainAsSoonAsItsGasIsGone() {
        room.write(0, 1, 0, CellAccess.gas(0, 4), CellAccess.AIR);
        level.wake(0, 1, 0, 1);
        final int[] writes = {0};
        room.told = () -> {
            if (++writes[0] == 2) {
                assertEquals(0, level.add(0, 1, 0, 0, 3, 1));
            }
        };
        engine.tick(List.of(level), 1);
        room.told = null;
        assertEquals(CellAccess.gas(0, 3), room.read(0, 1, 0));
        // One that finds nowhere to go is open too.
        room.floor = true;
        room.write(0, 1, 0, CellAccess.gas(0, 8), CellAccess.AIR);
        room.write(0, 2, 0, CellAccess.BLOCKED, CellAccess.AIR);
        engine.tick(List.of(level), 5);
        assertEquals(2, level.take(0, 1, 0, 2, 5));
    }

    @Test
    void aBlockToldOfDriftingGasMayTakeWhatLiesAhead() {
        final GasLevel drifting = level(new Gas("steam", true, -600, 1, 1, Gas.NO_CEILING, Map.of(), 0));
        room.write(0, 1, 0, CellAccess.gas(0, 4), CellAccess.AIR);
        room.write(0, 2, 0, CellAccess.gas(0, 3), CellAccess.AIR);
        drifting.wake(0, 1, 0, 1);
        room.told = () -> {
            room.told = null;
            assertEquals(3, drifting.take(0, 2, 0, 8, 1));
        };
        engine.tick(List.of(drifting), 1);
        assertEquals(4, room.layers(), "7 layers, and 3 taken");
    }

    @Test
    void gasThatTradesPlacesIsClosedUntilBothHaveMoved() {
        final GasLevel two = level(new Gas("steam", true, -600, 1, 0, Gas.NO_CEILING, Map.of(), 0),
                new Gas("smoke", true, -100, 1, 0, Gas.NO_CEILING, Map.of(), 0));
        room.write(0, 1, 0, CellAccess.gas(0, 4), CellAccess.AIR);
        room.write(0, 2, 0, CellAccess.gas(1, 5), CellAccess.AIR);
        two.wake(0, 1, 0, 1);
        final int[] taken = {0};
        room.told = () -> {
            // Told by the second write too: whichever cell is asked, no more may come out than there is.
            taken[0] += two.take(0, 1, 0, 1, 1) + two.take(0, 2, 0, 1, 1);
        };
        engine.tick(List.of(two), 1);
        room.told = null;
        assertEquals(CellAccess.gas(1, 5), room.read(0, 1, 0), "the two gases did not trade places");
        assertEquals(CellAccess.gas(0, 4), room.read(0, 2, 0));
        assertEquals(0, taken[0]);
        assertEquals(1, two.take(0, 2, 0, 1, 1), "closed after the trade");
    }

    private GasLevel level(final Gas... gases) {
        return new GasLevel(room, NoSurroundings.INSTANCE, Rules.none(List.of(gases)), "a:world", 0, 100, false);
    }

    /** Open air, over a floor if asked for. */
    private static final class Room implements CellAccess {
        private final Map<Long, Integer> cells = new HashMap<>();
        private final List<Long> settled = new ArrayList<>();
        private boolean floor;
        private Runnable told;

        int layers() {
            return cells.values().stream().mapToInt(CellAccess::layersOf).sum();
        }

        @Override
        public int read(final int x, final int y, final int z) {
            // A pit one cell wide, so that a full cell has nowhere to go.
            return floor && (y < 1 || x != 0 || z != 0) ? BLOCKED : cells.getOrDefault(Pos.of(x, y, z), AIR);
        }

        @Override
        public boolean write(final int x, final int y, final int z, final int cell, final int had) {
            cells.put(Pos.of(x, y, z), cell);
            if (told != null) {
                told.run();
            }
            return true;
        }

        @Override
        public boolean settle(final int x, final int y, final int z, final int gas) {
            settled.add(Pos.of(x, y, z));
            return floor;
        }
    }
}
