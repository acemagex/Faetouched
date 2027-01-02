package dev.acemagex.dwindle.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Light in a small cube: a box with walls all round, from 2 to 9 along each way, and what falls in through its holes; and through the cubes beside it. */
class FloodTest {

    private static final int CELLS = Flood.SIDE * Flood.SIDE * Flood.SIDE;
    private static final int LAST = Flood.SIDE - 1;

    private static int at(final int x, final int y, final int z) {
        return Flood.index(x, y, z);
    }

    private static byte[] box() {
        final byte[] cells = new byte[CELLS];
        for (int y = 2; y <= 9; y++) {
            for (int z = 2; z <= 9; z++) {
                for (int x = 2; x <= 9; x++) if (x == 2 || x == 9 || y == 2 || y == 9 || z == 2 || z == 9) cells[at(x, y, z)] = Flood.SOLID;
            }
        }
        return cells;
    }

    /** Under the open sky, on solid ground. */
    private static Flood.Around garden(final byte[] cells, final byte[] lamps) {
        final Flood.Around out = Flood.Around.open(cells, lamps);
        out.whole(Flood.cube(0, -1, 0), Flood.SHUT, 0);
        return out;
    }

    private static Flood garden(final byte[] cells) {
        return Flood.of(garden(cells, new byte[CELLS]));
    }

    /** Deep in the rock: nothing comes in from anywhere. */
    private static Flood.Around rock() {
        final Flood.Around out = new Flood.Around();
        for (int i = 0; i < Flood.CUBES; i++) out.whole(i, Flood.SHUT, 0);
        return out;
    }

    private static byte[] lamp(final int x, final int y, final int z, final int how) {
        final byte[] out = new byte[CELLS];
        out[at(x, y, z)] = (byte) how;
        return out;
    }

    @Test
    void aShutBoxIsDarkAndTheOpenIsNot() {
        final Flood f = garden(box());
        assertEquals(0, f.sky(5, 5, 5));
        assertTrue(f.solid(2, 5, 5));
        assertEquals(15, f.sky(0, 0, 0));
        assertEquals(15, f.sky(5, 10, 5));
        // under the box: four steps in from the open column beside it
        assertEquals(15 - 4, f.sky(5, 1, 5));
    }

    @Test
    void aWindowLetsDayInAndItFades() {
        final byte[] cells = box();
        cells[at(2, 5, 5)] = Flood.OPEN;
        final Flood f = garden(cells);
        assertEquals(15, f.sky(1, 5, 5));
        assertEquals(14, f.sky(2, 5, 5));
        assertEquals(13, f.sky(3, 5, 5));
        assertEquals(12, f.sky(3, 6, 5));
        assertEquals(8, f.sky(8, 5, 5));
    }

    /** Straight down from the sky it grows no weaker; a slab in the hole is lit and passes nothing on. */
    @Test
    void aHoleInTheRoofLetsItFallWhole() {
        final byte[] cells = box();
        cells[at(5, 9, 5)] = Flood.OPEN;
        assertEquals(15, garden(cells).sky(5, 3, 5));
        cells[at(5, 9, 5)] = Flood.ENDS;
        final Flood f = garden(cells);
        assertEquals(15, f.sky(5, 9, 5));
        assertEquals(0, f.sky(5, 8, 5));
    }

    @Test
    void aLampShinesOutOfItsOwnSolidBlock() {
        final byte[] cells = box();
        cells[at(5, 9, 5)] = Flood.SOLID;
        final Flood f = Flood.of(garden(cells, lamp(5, 9, 5, 15)));
        assertEquals(15, f.lamp(5, 9, 5));
        assertEquals(14, f.lamp(5, 8, 5));
        assertEquals(14, f.lamp(5, 10, 5));
        assertEquals(9, f.lamp(5, 3, 5));
        assertEquals(0, f.lamp(6, 9, 5));
    }

    /** In the shade of a real tree the whole garden is as light as the air about it. */
    @Test
    void openAirIsAsLightAsTheLargeWorldThere() {
        final Flood.Around around = rock();
        around.cells(Flood.MIDDLE, new byte[CELLS], new byte[CELLS], 0);
        around.whole(Flood.cube(0, 1, 0), 9, 4);
        final Flood f = Flood.of(around);
        for (int y = 0; y < Flood.SIDE; y++) {
            assertEquals(9, f.sky(8, y, 8));
            assertEquals(4, f.lamp(8, y, 8));
        }
    }

    /** A niche in rock, open to the north alone. */
    @Test
    void throughRockNoneComesIn() {
        final Flood.Around around = rock();
        around.cells(Flood.MIDDLE, new byte[CELLS], new byte[CELLS], 0);
        around.whole(Flood.cube(0, 0, -1), 15, 0);
        final Flood f = Flood.of(around);
        assertEquals(14, f.sky(8, 8, 0));
        assertEquals(7, f.sky(8, 8, 7));
        assertEquals(0, f.sky(8, 8, LAST));
        assertEquals(15, f.sky(8, 8, -1));
        assertTrue(f.solid(-1, 8, 8));
    }

    /** One that stands in the rock itself, a glowing block say, lights the niche all the same. */
    @Test
    void aSolidLampBesideItShinesIn() {
        final Flood.Around around = rock();
        around.cells(Flood.MIDDLE, new byte[CELLS], new byte[CELLS], 0);
        around.whole(Flood.cube(0, 0, -1), Flood.SHUT, 15);
        final Flood f = Flood.of(around);
        assertEquals(14, f.lamp(8, 8, 0));
        assertEquals(0, f.sky(8, 8, 0));
    }

    /** A hall across two real blocks: the lamp in the one lights the other as if nothing were between, round a corner too. */
    @Test
    void lightGoesOnFromOneRealBlockToTheNext() {
        final Flood.Around around = rock();
        final byte[] none = new byte[CELLS];
        around.cells(Flood.MIDDLE, new byte[CELLS], none, 0);
        around.cells(Flood.cube(1, 0, 0), new byte[CELLS], lamp(3, 8, 8, 15), 0);
        final Flood f = Flood.of(around);
        assertEquals(12, f.lamp(Flood.SIDE, 8, 8));
        assertEquals(11, f.lamp(LAST, 8, 8));
        assertEquals(1, f.lamp(5, 8, 8));

        // the corner block alone, past one that is open and holds no lamp
        final Flood.Around bent = rock();
        bent.cells(Flood.MIDDLE, new byte[CELLS], none, 0);
        bent.cells(Flood.cube(1, 0, 0), new byte[CELLS], none, 0);
        bent.cells(Flood.cube(1, 0, 1), new byte[CELLS], lamp(1, 8, 1, 15), 0);
        assertEquals(15 - 2 - 2, Flood.of(bent).lamp(LAST, 8, LAST));
    }

    /** A wall at the border of the next one darkens the corner here. */
    @Test
    void whatStandsNextDoorIsKnown() {
        final byte[] wall = new byte[CELLS];
        for (int y = 0; y < Flood.SIDE; y++) for (int z = 0; z < Flood.SIDE; z++) wall[at(0, y, z)] = Flood.SOLID;
        final Flood.Around around = Flood.Around.open(new byte[CELLS], new byte[CELLS]);
        around.cells(Flood.cube(1, 0, 0), wall, new byte[CELLS], 0);
        final Flood f = Flood.of(around);
        assertTrue(f.solid(Flood.SIDE, 8, 8));
        assertFalse(f.solid(-1, 8, 8));
    }

    /** From the sky it falls through a whole real block of tiny ones. */
    @Test
    void itFallsThroughTheBlockAbove() {
        final Flood.Around around = rock();
        around.cells(Flood.MIDDLE, new byte[CELLS], new byte[CELLS], 0);
        final byte[] shaft = new byte[CELLS];
        java.util.Arrays.fill(shaft, Flood.SOLID);
        for (int y = 0; y < Flood.SIDE; y++) shaft[at(8, y, 8)] = Flood.OPEN;
        around.cells(Flood.cube(0, 1, 0), shaft, new byte[CELLS], 0);
        around.whole(Flood.cube(0, 2, 0), 15, 0);
        final Flood f = Flood.of(around);
        assertEquals(15, f.sky(8, 0, 8));
        assertEquals(14, f.sky(9, 0, 8));
    }

    /** A tiny lamp lights the air about its real block a little. That must not come back onto all the walls of its house. */
    @Test
    void itsOwnGlowDoesNotComeBack() {
        final Flood.Around around = garden(box(), lamp(5, 5, 5, 15));
        around.cells(Flood.MIDDLE, box(), lamp(5, 5, 5, 15), 4);
        for (int i = 0; i < Flood.CUBES; i++) if (i != Flood.MIDDLE) around.whole(i, 15, 3);
        assertEquals(0, Flood.of(around).lamp(5, 12, 5), "its own");
        around.whole(Flood.cube(0, 1, 0), 15, 9);
        assertEquals(9, Flood.of(around).lamp(5, 12, 5), "a real torch above");
    }

    /** In a hand it fades twice as fast as a lamp, by the straight way, and no wall lets it through. */
    @Test
    void aTorchInAHandFadesFasterAndStopsAtWalls() {
        final Flood.Around around = garden(box(), new byte[CELLS]);
        around.torch(Flood.MIDDLE, at(5, 5, 5), 14);
        final Flood f = Flood.of(around);
        assertEquals(14, f.lamp(5, 5, 5));
        assertEquals(14 - 6, f.lamp(8, 5, 5));
        assertEquals(14 - 5, f.lamp(7, 7, 5));
        assertEquals(0, f.lamp(10, 5, 5));
        assertEquals(0, f.sky(5, 5, 5));
    }

    /** More cells than the queue holds at first: those beside it are left out of the queue before the last are reached. */
    @Test
    void aTorchLightsAllOfAWideRoom() {
        final Flood.Around around = rock();
        around.cells(Flood.MIDDLE, new byte[CELLS], new byte[CELLS], 0);
        around.torch(Flood.MIDDLE, at(8, 8, 8), 15);
        final Flood f = Flood.of(around);
        assertEquals(15, f.lamp(8, 8, 8));
        assertEquals(13, f.lamp(9, 8, 8));
        assertEquals(1, f.lamp(LAST, 8, 8));
    }

    /** Carried in the real block next door, or where a brighter lamp shines already. */
    @Test
    void aTorchShinesIntoTheNextAndOutshinesNobody() {
        final Flood.Around around = rock();
        around.cells(Flood.MIDDLE, new byte[CELLS], lamp(LAST, 8, 8, 15), 0);
        around.cells(Flood.cube(0, 0, -1), new byte[CELLS], new byte[CELLS], 0);
        around.torch(Flood.cube(0, 0, -1), at(8, 8, LAST), 14);
        final Flood f = Flood.of(around);
        assertEquals(12, f.lamp(8, 8, 0));
        assertEquals(15, f.lamp(LAST, 8, 8));
    }

    @Test
    void itTellsWhetherAnythingChanged() {
        assertTrue(garden(box()).same(garden(box())));
        assertFalse(garden(box()).same(Flood.of(garden(box(), lamp(5, 5, 5, 1)))));
    }
}
