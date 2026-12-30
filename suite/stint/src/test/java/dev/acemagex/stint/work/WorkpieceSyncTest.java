package dev.acemagex.stint.work;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.CellChanges;
import dev.acemagex.heddle.api.CellGrid;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 0.7.0 (knowledge/archive/suite-api-sketches/stint/api-sketch-0.7.md, section 2.4): how a client brings its copy of a workpiece's grid up to the
 * server's, as a pure function: it applies the run of changes from its own version to the server's, in order, or nothing at all.
 */
class WorkpieceSyncTest {

    /** A server grid with three changes made to it, and a client copy still at version 0. */
    private static final class Pair {
        final CellGrid server = CellGrid.full(16, 16, 16, 16);
        final CellGrid client = server.copy();
        final CellChanges c1;
        final CellChanges c2;
        final CellChanges c3;

        Pair() {
            c1 = server.remove(IntList.of(server.index(1, 1, 1), server.index(2, 1, 1)));
            c2 = server.remove(IntList.of(server.index(3, 3, 3)));
            c3 = server.remove(IntList.of(server.index(4, 4, 4), server.index(5, 5, 5), server.index(6, 6, 6)));
        }
    }

    private static void assertSame(final CellGrid expected, final CellGrid actual) {
        assertEquals(expected.id(), actual.id());
        assertEquals(expected.version(), actual.version());
        for (int i = 0; i < expected.size(); i++) assertEquals(expected.solid(i), actual.solid(i), "cell " + i);
    }

    private static void assertUntouched(final CellGrid grid) {
        assertEquals(0, grid.version());
        assertEquals(grid.size(), grid.solidCount());
    }

    @Test
    void aRunOfChangesIsAppliedInOrderAndReturned() {
        final Pair p = new Pair();
        final List<CellChanges> run = Sync.apply(p.client, List.of(p.c1, p.c2, p.c3), p.server.id(), p.server.version());
        assertEquals(List.of(p.c1, p.c2, p.c3), run);
        assertSame(p.server, p.client);
    }

    @Test
    void aClientPartWayAlongAppliesOnlyWhatFollows() {
        final Pair p = new Pair();
        assertNotNull(Sync.apply(p.client, List.of(p.c1), p.server.id(), 1));
        assertEquals(1, p.client.version());
        final List<CellChanges> run = Sync.apply(p.client, List.of(p.c1, p.c2, p.c3), p.server.id(), p.server.version());
        assertEquals(List.of(p.c2, p.c3), run, "the change it already holds is skipped");
        assertSame(p.server, p.client);
    }

    @Test
    void aRunMayStopAtAnEarlierServerVersion() {
        final Pair p = new Pair();
        final List<CellChanges> run = Sync.apply(p.client, List.of(p.c1, p.c2, p.c3), p.server.id(), 2);
        assertEquals(List.of(p.c1, p.c2), run);
        assertEquals(2, p.client.version());
        assertTrue(p.client.solid(p.client.index(4, 4, 4)), "the third change is not applied");
    }

    @Test
    void aGridAlreadyThereGetsAnEmptyList() {
        final Pair p = new Pair();
        final CellGrid same = p.server.copy();
        final List<CellChanges> run = Sync.apply(same, List.of(p.c1, p.c2, p.c3), p.server.id(), p.server.version());
        assertEquals(List.of(), run);
        assertSame(p.server, same);
        assertEquals(List.of(), Sync.apply(same, List.of(), p.server.id(), p.server.version()), "no changes needed, none sent");
    }

    @Test
    void anotherGridIdTakesNothing() {
        final Pair p = new Pair();
        assertNull(Sync.apply(p.client, List.of(p.c1, p.c2, p.c3), p.server.id() + 1, p.server.version()));
        assertUntouched(p.client);
        // the same, though the client already stands at the target's version: another grid is another grid
        assertNull(Sync.apply(p.server.copy(), List.of(), p.server.id() + 1, p.server.version()));
    }

    @Test
    void changesOfAnotherGridInTheListAreSkipped() {
        final Pair p = new Pair();
        final CellGrid other = CellGrid.full(16, 16, 16, 16);
        final CellChanges foreign = other.remove(IntList.of(other.index(9, 9, 9)));
        final List<CellChanges> run = Sync.apply(p.client, List.of(p.c1, foreign, p.c2, p.c3), p.server.id(), p.server.version());
        assertEquals(List.of(p.c1, p.c2, p.c3), run);
        assertSame(p.server, p.client);
    }

    @Test
    void aGapInTheRunTakesNothing() {
        final Pair p = new Pair();
        assertNull(Sync.apply(p.client, List.of(p.c1, p.c3), p.server.id(), p.server.version()), "version 1 to 2 is missing");
        assertUntouched(p.client);
        assertNull(Sync.apply(p.client, List.of(p.c2, p.c3), p.server.id(), p.server.version()), "the first change starts past the client's version");
        assertUntouched(p.client);
    }

    @Test
    void aRunThatNeverReachesTheTargetVersionTakesNothing() {
        final Pair p = new Pair();
        assertNull(Sync.apply(p.client, List.of(p.c1, p.c2), p.server.id(), p.server.version()), "the run stops at 2, the target is 3");
        assertUntouched(p.client);
        assertNull(Sync.apply(p.client, List.of(p.c1, p.c2, p.c3), p.server.id(), 4), "no change reaches version 4");
        assertUntouched(p.client);
        assertNull(Sync.apply(p.client, List.of(), p.server.id(), p.server.version()), "no changes at all");
        assertUntouched(p.client);
    }

    @Test
    void aClientAheadOfTheTargetTakesNothing() {
        final Pair p = new Pair();
        assertNotNull(Sync.apply(p.client, List.of(p.c1, p.c2, p.c3), p.server.id(), 3));
        assertNull(Sync.apply(p.client, List.of(p.c1, p.c2, p.c3), p.server.id(), 1));
        assertEquals(3, p.client.version());
    }

    @Test
    void aRunWhoseSecondChangeDoesNotApplyIsNeverHalfApplied() {
        final Pair p = new Pair();
        // the right grid and version for the second step, but a cell outside the grid (4,096 cells, this names 5,000)
        final CellChanges bad = new CellChanges(p.server.id(), 1, 2, IntList.of(5000), IntList.of());
        assertNull(Sync.apply(p.client, List.of(p.c1, bad), p.server.id(), 2));
        assertUntouched(p.client);
        assertTrue(p.client.solid(p.client.index(1, 1, 1)), "the first change was not left applied");
    }
}
