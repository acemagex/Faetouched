package dev.acemagex.dwindle.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Light in a small cube: a box with walls all round, from 2 to 9 along each way, and what falls in through its holes. */
class FloodTest {

    private static final int SIDE = 12;

    private static int at(final int x, final int y, final int z) {
        return Flood.index(SIDE, x, y, z);
    }

    private static byte[] box() {
        final byte[] cells = new byte[SIDE * SIDE * SIDE];
        for (int y = 2; y <= 9; y++) {
            for (int z = 2; z <= 9; z++) {
                for (int x = 2; x <= 9; x++) if (x == 2 || x == 9 || y == 2 || y == 9 || z == 2 || z == 9) cells[at(x, y, z)] = Flood.SOLID;
            }
        }
        return cells;
    }

    @Test
    void aShutBoxIsDarkAndTheOpenIsNot() {
        final byte[] day = Flood.day(SIDE, box());
        assertEquals(0, day[at(5, 5, 5)]);
        assertEquals(0, day[at(2, 5, 5)]);
        assertEquals(15, day[at(0, 0, 0)]);
        assertEquals(15, day[at(5, 10, 5)]);
        // under the box: four steps in from the open column beside it
        assertEquals(15 - 4, day[at(5, 1, 5)]);
    }

    @Test
    void aWindowLetsDayInAndItFades() {
        final byte[] cells = box();
        cells[at(2, 5, 5)] = Flood.OPEN;
        final byte[] day = Flood.day(SIDE, cells);
        assertEquals(15, day[at(1, 5, 5)]);
        assertEquals(14, day[at(2, 5, 5)]);
        assertEquals(13, day[at(3, 5, 5)]);
        assertEquals(12, day[at(3, 6, 5)]);
        assertEquals(8, day[at(8, 5, 5)]);
    }

    /** Straight down from the sky it grows no weaker; a slab in the hole is lit and passes nothing on. */
    @Test
    void aHoleInTheRoofLetsItFallWhole() {
        final byte[] cells = box();
        cells[at(5, 9, 5)] = Flood.OPEN;
        assertEquals(15, Flood.day(SIDE, cells)[at(5, 3, 5)]);
        cells[at(5, 9, 5)] = Flood.ENDS;
        final byte[] day = Flood.day(SIDE, cells);
        assertEquals(15, day[at(5, 9, 5)]);
        assertEquals(0, day[at(5, 8, 5)]);
    }

    @Test
    void aLampShinesOutOfItsOwnSolidBlock() {
        final byte[] cells = box();
        final byte[] lamps = new byte[cells.length];
        cells[at(5, 9, 5)] = Flood.SOLID;
        lamps[at(5, 9, 5)] = 15;
        final byte[] light = Flood.lamps(SIDE, cells, lamps);
        assertEquals(15, light[at(5, 9, 5)]);
        assertEquals(14, light[at(5, 8, 5)]);
        assertEquals(14, light[at(5, 10, 5)]);
        assertEquals(9, light[at(5, 3, 5)]);
        assertEquals(0, light[at(6, 9, 5)]);
    }
}
