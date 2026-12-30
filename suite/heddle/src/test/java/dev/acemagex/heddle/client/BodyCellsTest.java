package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.CellChanges;
import dev.acemagex.heddle.api.CellGrid;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** 0.13.0: a body's cells on a client, its server's changes and its own predicted chips (suite/heddle/docs/scenes-cell-bodies.md). */
class BodyCellsTest {

    private static final long MS = 1_000_000L;

    @Test
    void aPredictedChipIsGoneAtOnceAndConfirmedByTheServersChange() {
        final CellGrid server = CellGrid.full(16, 4, 4, 4);
        final BodyCells client = new BodyCells(server.snapshot(), Optional.empty(), 1_000);
        final int s0 = client.stamp();
        client.predict(IntList.of(5, 6), 0);
        assertFalse(client.solid(5), "drawn gone at once");
        assertTrue(client.grid().solid(5), "but not yet in the confirmed grid");
        assertNotEquals(s0, client.stamp(), "the mesh is stale");
        assertEquals(62, client.drawn().count());
        final CellChanges c = server.remove(IntList.of(5));
        assertTrue(client.apply(c));
        assertEquals(1, client.predictions(), "the confirmed chip's prediction ended; the other waits");
        assertFalse(client.solid(5));
        assertFalse(client.solid(6));
    }

    @Test
    void aPredictionTheServerNeverConfirmsComesBack() {
        final BodyCells client = new BodyCells(CellGrid.full(16, 4, 4, 4).snapshot(), Optional.empty(), 1_000);
        client.predict(IntList.of(7), 0);
        client.expire(999 * MS);
        assertFalse(client.solid(7), "still predicted just before its time");
        final int s = client.stamp();
        client.expire(1_000 * MS);
        assertTrue(client.solid(7), "restored");
        assertNotEquals(s, client.stamp());
    }

    @Test
    void aChangeThatAddsCellsBackDropsEveryPrediction() {
        final CellGrid server = CellGrid.full(16, 4, 4, 4);
        server.remove(IntList.of(1));
        final BodyCells client = new BodyCells(server.snapshot(), Optional.empty(), 1_000);
        client.predict(IntList.of(2, 3), 0);
        assertTrue(client.apply(server.add(IntList.of(1))));
        assertEquals(0, client.predictions());
        assertTrue(client.solid(2));
    }

    @Test
    void aWrongChangeIsRefusedAndAPutIsKeptOnlyForTheSameGridAndVersion() {
        final CellGrid server = CellGrid.full(16, 4, 4, 4);
        final BodyCells client = new BodyCells(server.snapshot(), Optional.empty(), 1_000);
        final CellGrid other = CellGrid.full(16, 4, 4, 4);
        assertFalse(client.apply(other.remove(IntList.of(1))), "another grid's change");
        assertTrue(client.same(server.snapshot()));
        assertFalse(client.same(other.snapshot()), "a new workpiece of the same size at version 0 is not this one");
        server.remove(IntList.of(9));
        assertFalse(client.same(server.snapshot()), "a later version replaces it");
    }

    @Test
    void predictingAnEmptyOrPredictedCellChangesNothing() {
        final CellGrid server = CellGrid.full(16, 2, 2, 2);
        server.remove(IntList.of(0));
        final BodyCells client = new BodyCells(server.snapshot(), Optional.empty(), 1_000);
        final int s = client.stamp();
        client.predict(IntList.of(0), 0);
        assertEquals(s, client.stamp(), "an empty cell");
        client.predict(IntList.of(1), 0);
        final int s1 = client.stamp();
        client.predict(IntList.of(1), 5 * MS);
        assertEquals(s1, client.stamp(), "already predicted");
    }
}
