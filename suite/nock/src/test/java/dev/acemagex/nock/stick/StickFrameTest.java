package dev.acemagex.nock.stick;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.nock.rules.BowShape;
import dev.acemagex.nock.rules.Limbs;
import java.util.Collections;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Where the bow lies, whichever way the stick faces: before the post, and each part where its number says. */
class StickFrameTest {

    private static final Limbs EVEN = new Limbs(Collections.nCopies(Limbs.PARTS, 1.0));

    @Test
    void theBowLiesBeforeThePostAndItsFirstLimbAtTheBowyersRight() {
        for (final Direction facing : Direction.Plane.HORIZONTAL) {
            final Vec3 grip = StickFrame.offset(facing, 0, 0, 0);
            assertEquals(StickFrame.BEFORE, grip.dot(Vec3.atLowerCornerOf(facing.getNormal())), 1e-9, facing + ": to its front");
            assertEquals(StickFrame.TOP, grip.y, 1e-9);
            // a bowyer before the stick looks the other way than it faces
            final Vec3 right = Vec3.atLowerCornerOf(facing.getOpposite().getClockWise().getNormal());
            assertEquals(1, StickFrame.offset(facing, -1, 0, 0).subtract(grip).dot(right), 1e-9, facing + ": -x, where part 0 is");
        }
    }

    /** The boxes a hand picks and the wood that is drawn are one place: a part's ends lie on the limb. */
    @Test
    void aPartsPlaceIsItsStretchOfTheLimb() {
        for (final double draw : new double[] {0, 0.5, 1}) {
            for (int part = 0; part < Limbs.PARTS; part++) {
                final StickFrame.Place p = StickFrame.part(EVEN, part, draw);
                final int side = part < Limbs.A_LIMB ? -1 : 1;
                final BowShape.Spot[] limb = BowShape.limb(EVEN, side, draw);
                final BowShape.Spot root = limb[part % Limbs.A_LIMB * BowShape.PIECES];
                final double half = p.length() / 2;
                final double slope = Math.toRadians(p.slope());
                assertEquals(root.x(), p.x() - side * half * Math.cos(slope), 1e-6, "part " + part);
                assertEquals(root.y(), p.y() - side * half * Math.sin(slope), 1e-6, "part " + part);
                assertTrue(Math.abs(p.slope()) < 90, "part " + part + " slopes " + p.slope());
                assertEquals(StickFrame.part(EVEN, (part + Limbs.A_LIMB) % Limbs.PARTS, draw).x(), -p.x(), 1e-9, "the limbs mirror each other");
            }
        }
    }
}
