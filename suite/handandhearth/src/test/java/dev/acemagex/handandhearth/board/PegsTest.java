package dev.acemagex.handandhearth.board;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.PropPose;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Where a board's pegs are. Somebody who stands south of a board that faces south has east on their right. */
class PegsTest {

    private static final AABB BLOCK = new AABB(-0.5, 0, -0.5, 0.5, 1, 0.5).inflate(1e-9);

    private static Vec3 ahead(final Direction front) {
        return Vec3.atLowerCornerOf(front.getNormal());
    }

    @Test
    void theFirstIsAtTheTopOnTheLeft() {
        for (final Direction front : Direction.Plane.HORIZONTAL) {
            final Vec3 right = Vec3.atLowerCornerOf(front.getCounterClockWise().getNormal());
            final Pegs pegs = new Pegs(front, false);
            final Vec3 first = pegs.box(0).getCenter();
            assertTrue(pegs.box(2).getCenter().subtract(first).dot(right) > 0.5, front + ": the third is not to the right of the first");
            assertTrue(first.y - pegs.box(3).getCenter().y > 0.4, front + ": the fourth is not below the first");
        }
        assertTrue(new Pegs(Direction.SOUTH, false).box(0).getCenter().x < -0.25);
    }

    @Test
    void noneMeetAndAllAreBeforeTheBoardWithinItsBlock() {
        for (final Direction front : Direction.Plane.HORIZONTAL) for (final boolean standing : new boolean[] {false, true}) {
            final Pegs pegs = new Pegs(front, standing);
            for (int a = 0; a < Pegs.COUNT; a++) {
                final AABB box = pegs.box(a);
                assertTrue(BLOCK.contains(box.getMinPosition()) && BLOCK.contains(box.getMaxPosition()), front + " " + a + ": " + box);
                assertTrue(box.getCenter().dot(ahead(front)) > pegs.face(), front + " " + a + " is behind the board");
                for (int b = 0; b < a; b++) assertFalse(box.intersects(pegs.box(b)), front + ": " + a + " and " + b);
            }
        }
    }

    /** One that hangs is at the back of its block, one that stands in the middle. */
    @Test
    void itHangsAtTheWall() {
        final double hung = new Pegs(Direction.EAST, false).box(1).getCenter().x;
        final double stands = new Pegs(Direction.EAST, true).box(1).getCenter().x;
        assertTrue(hung < -0.25 && stands > 0, hung + " and " + stands);
    }

    /** The picked one is nearer to whoever looks, larger, and its top leans toward them. */
    @Test
    void thePickedOneComesForward() {
        for (final Direction front : Direction.Plane.HORIZONTAL) {
            final Pegs pegs = new Pegs(front, true);
            final PropPose flat = pegs.pose(4, false);
            final PropPose picked = pegs.pose(4, true);
            assertTrue(picked.offset().subtract(flat.offset()).dot(ahead(front)) > 0.1, front + " stays back");
            assertTrue(picked.scale() > 1.3 * flat.scale(), front + " is hardly larger");
            final Vec3 top = new Vec3(picked.rotation().transform(new org.joml.Vector3f(0, 1, 0)));
            assertTrue(top.dot(ahead(front)) > 0.2, front + ": its top goes " + top);
            final Vec3 upright = new Vec3(flat.rotation().transform(new org.joml.Vector3f(0, 1, 0)));
            assertTrue(upright.y > 0.999, front + " does not hang flat");
        }
    }
}
