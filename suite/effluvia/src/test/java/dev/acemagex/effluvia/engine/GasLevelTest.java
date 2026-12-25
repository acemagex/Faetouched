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

    // --- What a fan asks ---

    private static final long HERE = Pos.of(0, 1, 0);
    private static final long THERE = Pos.of(4, 1, 3);

    @Test
    void movedGasGoesIntoThatCellAndNoOther() {
        room.write(0, 1, 0, CellAccess.gas(0, 5), CellAccess.AIR);
        assertEquals(3, level.move(HERE, THERE, 3, 1));
        assertEquals(CellAccess.gas(0, 2), room.read(0, 1, 0));
        assertEquals(CellAccess.gas(0, 3), room.read(4, 1, 3));
        room.write(4, 1, 3, CellAccess.gas(0, 7), CellAccess.gas(0, 3));
        assertEquals(1, level.move(HERE, THERE, 8, 1), "more went than there is room for");
        assertEquals(0, level.move(HERE, THERE, 8, 1));
        assertEquals(1 + 8, room.layers(), "gas went somewhere else");
        assertEquals(1, level.move(HERE, Pos.of(0, 0, 0), 8, 1), "more went than there is");
        assertEquals(CellAccess.AIR, room.read(0, 1, 0));
        assertEquals(1 + 8, room.layers());
    }

    /** A fan's current of five cells over two steps, as a machine makes it: downstream first, every cell held but the last. */
    @Test
    void aCurrentCarriesGasAlongAgainstItsRising() {
        room.write(0, 1, 0, CellAccess.gas(0, 6), CellAccess.AIR);
        room.write(1, 1, 0, CellAccess.gas(0, 2), CellAccess.AIR);
        for (int now = 1; now <= 20; now++) {
            level.endHolds(chunk -> true, now);
            if (now % 10 == 1) {
                for (int x = 3; x >= 0; x--) {
                    level.move(Pos.of(x, 1, 0), Pos.of(x + 1, 1, 0), 8, now);
                    level.hold(x, 1, 0, now + 12);
                }
            }
            engine.tick(List.of(level), now);
        }
        assertEquals(CellAccess.gas(0, 6), room.read(2, 1, 0));
        assertEquals(CellAccess.gas(0, 2), room.read(3, 1, 0));
        assertEquals(8, room.layers());
        for (int now = 21; now <= 40; now++) {
            level.endHolds(chunk -> true, now);
            engine.tick(List.of(level), now);
        }
        assertEquals(CellAccess.AIR, room.read(2, 1, 0), "the fan has stopped, and its gas hangs still");
        assertEquals(CellAccess.AIR, room.read(3, 1, 0));
        assertEquals(8, room.layers());
    }

    @Test
    void theRoomInACellIsForItsOwnGas() {
        final GasLevel two = level(new Gas("steam", true, -600, 1, 0, Gas.NO_CEILING, Map.of(), 0),
                new Gas("smoke", true, -100, 1, 0, Gas.NO_CEILING, Map.of(), 0));
        room.write(0, 1, 0, CellAccess.gas(0, 5), CellAccess.AIR);
        room.write(2, 1, 0, CellAccess.BLOCKED, CellAccess.AIR);
        assertEquals(3, two.roomAt(0, 1, 0, 0));
        assertEquals(0, two.roomAt(0, 1, 0, 1));
        assertEquals(8, two.roomAt(1, 1, 0, 1));
        assertEquals(0, two.roomAt(2, 1, 0, 0));
        room.told = () -> {
            room.told = null;
            assertEquals(0, two.roomAt(0, 1, 0, 0), "room in a cell that is about to be written over");
        };
        two.move(HERE, THERE, 5, 1);
    }

    @Test
    void gasIsMovedOnlyWhereItCanBe() {
        final GasLevel two = level(new Gas("steam", true, -600, 1, 0, Gas.NO_CEILING, Map.of(), 0),
                new Gas("smoke", true, -100, 1, 0, Gas.NO_CEILING, Map.of(), 0));
        room.write(0, 1, 0, CellAccess.gas(0, 5), CellAccess.AIR);
        room.write(1, 1, 0, CellAccess.gas(1, 2), CellAccess.AIR);
        room.write(2, 1, 0, CellAccess.BLOCKED, CellAccess.AIR);
        room.write(3, 1, 0, CellAccess.PERMEABLE, CellAccess.AIR);
        for (int x = 0; x <= 3; x++) {
            assertEquals(0, two.move(HERE, Pos.of(x, 1, 0), 5, 1), "into " + room.read(x, 1, 0));
        }
        for (int x = 2; x <= 4; x++) {
            assertEquals(0, two.move(Pos.of(x, 1, 0), THERE, 5, 1), "out of " + room.read(x, 1, 0));
        }
        assertEquals(0, two.move(HERE, THERE, 0, 1));
        assertEquals(0, two.move(HERE, THERE, -3, 1));
        assertEquals(CellAccess.gas(0, 5), room.read(0, 1, 0));
        assertEquals(CellAccess.gas(1, 2), room.read(1, 1, 0));
        assertEquals(CellAccess.AIR, room.read(4, 1, 3));
    }

    /** What stays, what came, and what could follow into the room it left: all look again after the gas's pace. */
    @Test
    void movedGasWakesWhatCouldMoveNow() {
        final int pace = GasEngine.pace(level.gases.getFirst());
        room.write(0, 1, 0, CellAccess.gas(0, 5), CellAccess.AIR);
        room.write(-1, 1, 0, CellAccess.gas(0, 8), CellAccess.AIR);
        level.move(HERE, THERE, 2, 10);
        assertEquals(10 + pace, level.dueAt(4, 1, 3, -1));
        assertEquals(10 + pace, level.dueAt(0, 1, 0, -1));
        assertEquals(10 + pace, level.dueAt(-1, 1, 0, -1));
        assertEquals(3, level.queued());
        level.still(0, 1, 0);
        level.move(HERE, THERE, 3, 11);
        assertEquals(-1, level.dueAt(0, 1, 0, -1), "a cell without gas waits");
    }

    @Test
    void aBlockToldOfGasAFanMovesCannotTouchWhereItComesFrom() {
        room.write(0, 1, 0, CellAccess.gas(0, 4), CellAccess.AIR);
        room.told = () -> {
            room.told = null;
            assertEquals(0, level.take(0, 1, 0, 4, 1), "gas was taken that had moved on");
            assertEquals(0, level.move(HERE, Pos.of(9, 1, 0), 4, 1), "gas was moved twice");
            assertEquals(0, level.move(THERE, HERE, 1, 1), "gas went where it is written over");
            assertEquals(1, level.take(4, 1, 3, 1, 1), "gas that has arrived is anyone's");
        };
        assertEquals(4, level.move(HERE, THERE, 4, 1));
        assertEquals(3, room.layers(), "4 layers, and 1 taken");
        assertEquals(8, level.roomAround(0, 1, 0, 0) - 5 * 8, "closed after the move");
    }

    /** A fan's block may be told in the middle of an update, and move other gas at once. */
    @Test
    void aMoveInsideAnUpdateLeavesItsCellsClosed() {
        room.write(0, 1, 0, CellAccess.gas(0, 4), CellAccess.AIR);
        room.write(9, 1, 0, CellAccess.gas(0, 2), CellAccess.AIR);
        level.wake(0, 1, 0, 1);
        room.told = () -> {
            room.told = null;
            assertEquals(2, level.move(Pos.of(9, 1, 0), THERE, 2, 1));
            assertEquals(0, level.take(0, 1, 0, 4, 1), "the move opened a cell of the update");
        };
        engine.tick(List.of(level), 1);
        assertEquals(6, room.layers());
    }

    @Test
    void gasGoesOnByItselfWhenItsHoldRunsOut() {
        room.write(0, 1, 0, CellAccess.gas(0, 1), CellAccess.AIR);
        level.hold(0, 1, 0, 20);
        level.hold(5, 1, 0, 20);
        // Another fan's shorter hold on the same cell does not end this one.
        level.hold(0, 1, 0, 10);
        level.endHolds(chunk -> true, 19);
        assertEquals(0, level.queued(), "woken while it was still held");
        assertTrue(level.isHeld(HERE, 19));
        level.endHolds(chunk -> true, 20);
        assertEquals(1, level.queued(), "the gas waits, and the air does not");
        engine.tick(List.of(level), 20);
        assertFalse(room.read(0, 1, 0) >= 0, "it stayed when its hold had run out");
    }

    /** A full cell of a gas that settles waits a long time for it, and a waiting cell keeps its place in the queue. */
    @Test
    void settlingGasGoesOnWhenItsHoldEnds() {
        for (final boolean early : new boolean[] {true, false}) {
            final GasLevel dew = level(new Gas("dew", false, 600, 1, 0, Gas.NO_CEILING, Map.of(), 5000));
            room.write(0, 9, 0, CellAccess.gas(0, 8), CellAccess.AIR);
            dew.hold(0, 9, 0, 20);
            dew.wake(0, 9, 0, 1);
            engine.tick(List.of(dew), 1);
            assertEquals(5001, dew.dueAt(0, 9, 0, -1), "it does not wait to settle");
            if (early) {
                dew.release(0, 9, 0, 20);
            } else {
                dew.endHolds(chunk -> true, 20);
            }
            engine.tick(List.of(dew), 20);
            assertEquals(CellAccess.AIR, room.read(0, 9, 0), "it hangs still until it would settle");
        }
    }

    @Test
    void aHoldRunsOutOnceItsChunkTicks() {
        room.write(0, 1, 0, CellAccess.gas(0, 1), CellAccess.AIR);
        level.hold(0, 1, 0, 20);
        level.endHolds(chunk -> chunk != Pos.chunk(HERE), 30);
        assertEquals(0, level.queued());
        level.endHolds(chunk -> true, 31);
        assertEquals(31, level.dueAt(0, 1, 0, -1));
        level.queue.drop(HERE);
        level.endHolds(chunk -> true, 32);
        assertEquals(0, level.queued(), "a hold that has run out wakes only once");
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
