package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.heddle.client.WeaveRows.Build;
import org.junit.jupiter.api.Test;

/** Which rows of a weave a change has built anew. */
class WeaveRowsTest {

    private final byte[] places = new byte[12];
    private final WeaveRows rows = new WeaveRows();

    private Build change(final int... at) {
        for (final int i : at) places[i]++;
        return rows.show(places, 4);
    }

    @Test
    void aChangeInTheRowWorkedOnBuildsThatRowAlone() {
        assertEquals(Build.ALL, change());
        assertEquals(-1, rows.own());
        assertEquals(Build.NOTHING, change());
        assertEquals(Build.ALL, change(5));
        assertEquals(1, rows.own());
        assertEquals(Build.ROW, change(4));
        assertEquals(Build.ROW, change(6, 7));
        assertEquals(Build.NOTHING, change());
    }

    @Test
    void aChangeInAnotherRowMovesOnToIt() {
        change();
        change(1);
        assertEquals(Build.ALL, change(3, 4));
        assertEquals(1, rows.own());
        assertEquals(Build.ALL, change(11));
        assertEquals(2, rows.own());
        assertEquals(Build.ROW, change(8));
    }

    @Test
    void otherRowsOrNothingBuiltIsBuiltWhole() {
        change();
        change(1);
        assertEquals(Build.ALL, rows.show(places, 6));
        assertEquals(-1, rows.own());
        rows.forget();
        assertEquals(Build.ALL, rows.show(places, 6));
        assertEquals(Build.ALL, rows.show(new byte[6], 6));
    }
}
