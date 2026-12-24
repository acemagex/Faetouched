package dev.acemagex.handandhearth.surface;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Where the places on a surface are. */
class GridTest {

    private static final Grid TABLE = new Grid(3, 2, 0.5, 0.125);

    private static void near(final Vec3 want, final Vec3 is) {
        assertTrue(want.distanceTo(is) < 1e-9, want + " but " + is);
    }

    /** Somebody who stands south of a block that faces south has east on their right. */
    @Test
    void theFirstIsAtTheFrontOnTheLeft() {
        near(new Vec3(-0.25, 0.5, 0.1875), TABLE.at(0, Direction.SOUTH));
        near(new Vec3(0.25, 0.5, 0.1875), TABLE.at(2, Direction.SOUTH));
        near(new Vec3(-0.25, 0.5, -0.1875), TABLE.at(3, Direction.SOUTH));
    }

    /** From every side the block looks the same: a place is so far to the right and so far ahead of whoever stands at its front. */
    @Test
    void itTurnsWithTheBlock() {
        for (final Direction front : Direction.Plane.HORIZONTAL) {
            final Vec3 out = Vec3.atLowerCornerOf(front.getNormal());
            final Vec3 right = Vec3.atLowerCornerOf(front.getCounterClockWise().getNormal());
            near(right.scale(-0.25).add(out.scale(0.1875)).add(0, 0.5, 0), TABLE.at(0, front));
            near(right.scale(0.25).add(out.scale(-0.1875)).add(0, 0.5, 0), TABLE.at(5, front));
        }
    }

    @Test
    void noTwoPlacesMeetAndAllAreOnTheBlock() {
        for (final Direction front : Direction.Plane.HORIZONTAL) {
            for (int a = 0; a < TABLE.count(); a++) {
                final AABB box = TABLE.box(a, front, 0.125);
                assertTrue(box.minX >= -0.375 - 1e-9 && box.maxX <= 0.375 + 1e-9 && box.minZ >= -0.375 - 1e-9 && box.maxZ <= 0.375 + 1e-9, front + " " + a + ": " + box);
                assertEquals(0.5, box.minY, 1e-9);
                for (int b = 0; b < a; b++) assertFalse(box.deflate(1e-6).intersects(TABLE.box(b, front, 0.125)), front + ": " + a + " and " + b);
            }
        }
    }

    @Test
    void whatNobodyCouldWorkIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new Grid(0, 1, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Grid(41, 1, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Grid(1, 1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Grid(1, 1, 1.5, 0));
        assertThrows(IllegalArgumentException.class, () -> new Grid(1, 1, 1, 0.5));
        assertEquals(40, new Grid(8, 5, 1, 0).count());
    }
}
