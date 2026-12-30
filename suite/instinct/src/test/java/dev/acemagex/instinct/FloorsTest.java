package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.tool.Lands;
import dev.acemagex.instinct.way.Floors;
import org.junit.jupiter.api.Test;

/** The map of floors: what stands in a column, and what a body can stand on there. Heights are in sixteenths of a block. */
class FloorsTest {
    private static int b(final double blocks) {
        return (int) Math.round(blocks * Floors.BLOCK);
    }

    @Test
    void everyFloorOfAColumnWithTheRoomAboveIt() {
        // ground up to 20, a slab from 26 to 28 and another at 40, over two cubes' borders
        final Floors f = Lands.floors((x, y, z) -> y < 20 || y >= 26 && y < 28 || y == 40 ? Floors.SOLID : Lands.AIR, 16, 64, 16);
        final int[][] floors = f.of(5, 9);
        assertEquals(3, floors.length);
        assertArrayEquals(new int[] {b(20), b(6)}, floors[0]);
        assertArrayEquals(new int[] {b(28), b(12)}, floors[1]);
        assertEquals(b(41), floors[2][0]);
        assertTrue(floors[2][1] > b(1000), "open sky");
    }

    @Test
    void whatHarmsIsNoFloorAndWaterIsNone() {
        final Floors f = Lands.floors((x, y, z) -> y < 4 ? Floors.SOLID : y == 4 && x < 8 ? Floors.HARM : y < 8 && z < 8 ? Floors.WATER : Lands.AIR, 16, 16, 16);
        assertEquals(0, f.of(2, 12).length, "only what harms");
        assertEquals(1, f.of(12, 2).length);
        assertEquals(b(4), f.of(12, 2)[0][0], "the ground under the water");
    }

    @Test
    void thingsKeepTheirRealHeight() {
        final Floors f = new Floors(0, 0, 0, 1, 2, 1);
        // a path a sixteenth lower than a block, half a slab, and a fence half a block out of its cube
        f.set(0, 0, 0, new Floors.Maker().add(0, 0, 0, b(1) - 1, Floors.SOLID).add(1, 0, 0, b(1), Floors.SOLID).add(1, 0, b(1), b(1.5), Floors.SOLID)
                .add(2, 0, 0, b(15), Floors.SOLID).add(2, 0, b(15), b(16.5), Floors.SOLID, 6, 6, 10, 10).done());
        f.set(0, 1, 0, Floors.Cube.AIR);
        assertEquals(b(1) - 1, f.of(0, 0)[0][0]);
        assertEquals(b(1.5), f.of(1, 0)[0][0]);
        assertEquals(1, f.of(1, 0).length, "a slab on a block is one thing");
        assertEquals(b(16.5), f.of(2, 0)[0][0]);
    }

    @Test
    void aCubeMayLieBelowZeroAndIsChangedByAnother() {
        final Floors f = new Floors(-1, -2, -1, 2, 2, 2);
        for (int x = -1; x < 1; x++) for (int z = -1; z < 1; z++) {
            f.set(x, -2, z, Lands.cube((bx, by, bz) -> by < -20 ? Floors.SOLID : Lands.AIR, x, -2, z));
            f.set(x, -1, z, Floors.Cube.AIR);
        }
        assertEquals(b(-20), f.of(-3, -9)[0][0]);
        f.set(-1, -1, -1, Lands.cube((bx, by, bz) -> by == -10 ? Floors.SOLID : Lands.AIR, -1, -1, -1));
        assertEquals(2, f.of(-3, -9).length);
        assertEquals(1, f.of(3, -9).length, "and no other cube");
    }

    @Test
    void whatIsNotKnownIsNotMadeUp() {
        final Floors f = new Floors(0, 0, 0, 1, 1, 1);
        assertThrows(IllegalStateException.class, () -> f.of(0, 0));
        f.set(0, 0, 0, Floors.Cube.GONE);
        assertEquals(0, f.of(0, 0).length);
        assertThrows(IllegalArgumentException.class, () -> f.set(1, 0, 0, Floors.Cube.AIR));
        assertThrows(IllegalArgumentException.class, () -> new Floors(0, 0, 0, Floors.MOST + 1, 1, 1));
    }

    @Test
    void aMakerRefusesWhatIsOutOfOrder() {
        assertThrows(IllegalArgumentException.class, () -> new Floors.Maker().add(3, 1, 0, 16, Floors.SOLID).add(2, 1, 0, 16, Floors.SOLID));
        assertThrows(IllegalArgumentException.class, () -> new Floors.Maker().add(3, 1, 32, 48, Floors.SOLID).add(3, 1, 0, 16, Floors.SOLID));
        assertThrows(IllegalArgumentException.class, () -> new Floors.Maker().add(3, 1, 250, 265, Floors.SOLID));
        assertThrows(IllegalArgumentException.class, () -> new Floors.Maker().add(3, 1, 16, 16, Floors.SOLID));
    }

    @Test
    void openLandTakesLittleRoom() {
        final Floors f = Lands.floors(Lands.trial().get("steep hills").apply(3), 112);
        assertTrue(f.size() < 450_000, "a map of 96 x 112 x 96 blocks took " + f.size() + " bytes");
    }
}
