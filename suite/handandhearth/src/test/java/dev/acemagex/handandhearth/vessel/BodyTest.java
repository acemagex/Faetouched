package dev.acemagex.handandhearth.vessel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Where the mouth, the lid and the arrow of a vessel are, from every side. */
class BodyTest {

    private static final double NEAR = 1e-9;
    private static final Body POT = new Body(0.75, 0.125, 4000, true);

    private static List<Direction> sides() {
        return Direction.Plane.HORIZONTAL.stream().toList();
    }

    /** How far a point is towards the front. */
    private static double ahead(final Direction front, final Vec3 at) {
        return at.x * front.getStepX() + at.z * front.getStepZ();
    }

    @Test
    void allOfItIsOnTheVessel() {
        for (final Direction front : sides()) {
            for (final AABB box : List.of(POT.mouth(front, false), POT.mouth(front, true), POT.lid(front, false), POT.lid(front, true), POT.arrow(front))) {
                assertTrue(Math.max(Math.max(box.maxX, -box.minX), Math.max(box.maxZ, -box.minZ)) <= 0.375 + NEAR, front + ": " + box);
                assertEquals(0.75, box.minY, NEAR);
            }
        }
    }

    /** A click on the arrow is none on the mouth, and an open lid leaves the arrow and most of the mouth free. */
    @Test
    void eachIsReached() {
        for (final Direction front : sides()) {
            assertFalse(POT.mouth(front, false).deflate(NEAR).intersects(POT.arrow(front)), front.toString());
            assertFalse(POT.lid(front, false).intersects(POT.arrow(front)), front.toString());
            assertEquals(0.25, ahead(front, POT.arrow(front).getCenter()), NEAR);
            assertEquals(-0.125, ahead(front, POT.mouth(front, false).getCenter()), NEAR);
            assertEquals(-0.34375, ahead(front, POT.lid(front, false).getCenter()), NEAR);
            assertTrue(POT.lid(front, false).maxY > POT.mouth(front, false).maxY + 0.25);
        }
    }

    @Test
    void aShutOneIsAllLid() {
        for (final Direction front : sides()) {
            assertEquals(POT.mouth(front, true), POT.lid(front, true));
            assertEquals(0.75, POT.lid(front, true).getXsize(), NEAR);
            assertEquals(0.75, POT.lid(front, true).getZsize(), NEAR);
        }
    }

    @Test
    void whatCannotBeIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new Body(1.1, 0, 1, false));
        assertThrows(IllegalArgumentException.class, () -> new Body(0, 0, 1, false));
        assertThrows(IllegalArgumentException.class, () -> new Body(1, 0.3, 1, false));
        assertThrows(IllegalArgumentException.class, () -> new Body(1, 0, 0, false));
    }
}
