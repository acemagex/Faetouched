package net.faetouched.fixes.fix.small;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

class ThinFencesTest {

    /** A player of 1/32: 0.019 wide and 0.056 tall. */
    private static boolean stops(VoxelShape fence, double x, double y, double z) {
        AABB body = new AABB(x - 0.0094, y, z - 0.0094, x + 0.0094, y + 0.056, z + 0.0094);
        return Shapes.joinIsNotEmpty(fence, Shapes.create(body), BooleanOp.AND);
    }

    @Test
    void oneWalksUnderTheRailsAndBetweenThem() {
        VoxelShape alongX = ThinFences.fence(false, true, false, true);
        assertFalse(stops(alongX, 0.2, 0, 0.5), "under the lower rail");
        assertFalse(stops(alongX, 0.2, 9.5 / 16, 0.5), "between the rails");
        assertTrue(stops(alongX, 0.2, 7 / 16.0, 0.5), "the lower rail");
        assertTrue(stops(alongX, 0.9, 13 / 16.0, 0.5), "the upper rail");
        assertTrue(stops(alongX, 0.5, 0, 0.5), "the post");
        assertFalse(stops(alongX, 0.5, 1, 0.5), "on top of the post");
        assertFalse(stops(alongX, 0.5, 7 / 16.0, 0.2), "no rail goes north");
    }

    @Test
    void everySideHasItsOwnRails() {
        double[][] at = {{0.5, 0.1}, {0.9, 0.5}, {0.5, 0.9}, {0.1, 0.5}};
        for (int has = 0; has < 4; has++) {
            VoxelShape one = ThinFences.fence(has == 0, has == 1, has == 2, has == 3);
            for (int side = 0; side < 4; side++) assertEquals(side == has, stops(one, at[side][0], 13 / 16.0, at[side][1]), has + " and " + side);
        }
    }

    @Test
    void aGateHasGapsToo() {
        VoxelShape gate = ThinFences.gate(true, false);
        assertFalse(stops(gate, 0.25, 0, 0.5), "under it");
        assertFalse(stops(gate, 0.25, 9.5 / 16, 0.5), "between its rails");
        assertTrue(stops(gate, 0.25, 7 / 16.0, 0.5), "a rail");
        assertTrue(stops(gate, 0.05, 7 / 16.0, 0.5), "a post");
        assertTrue(stops(ThinFences.gate(false, false), 0.5, 7 / 16.0, 0.25), "the same, turned");
        assertTrue(stops(ThinFences.gate(true, true), 0.25, 3.5 / 16, 0.5), "in a wall it hangs lower");
    }
}
