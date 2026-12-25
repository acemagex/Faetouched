package dev.acemagex.pollard.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class BendTest {

    private static final Lean HARD = new Lean(Lean.MOST, 1, 0);
    /** What Sodium 0.8.15 leaves round a section: 9.125 from its middle, where the section ends at 8. */
    private static final double SODIUM = 1.125;
    private static final int THINNEST = 1;
    private static final int THICKEST = 24;

    @Test
    void nearTheGroundItIsAsSteepAsTheTreeLeans() {
        for (final double degrees : new double[] {1, 3, 5, 7}) {
            final Bend bend = Bend.of(new Lean(degrees, 1, 0), 8);
            final double one = bend.between(1, 2).x;
            assertEquals(degrees, Math.toDegrees(Math.atan(one)), degrees * 0.02);
        }
    }

    @Test
    void anUprightTreeStaysWhereItStands() {
        final Bend bend = Bend.of(new Lean(0, 0, 1), 8);
        for (double up = 0; up < 60; up += 0.5) assertEquals(0, bend.at(up).length(), 1e-12);
    }

    @Test
    void theHigherTheFartherAndNeverStraightBack() {
        for (int radius = THINNEST; radius <= THICKEST; radius++) {
            final Bend bend = Bend.of(HARD, radius);
            for (double up = 0; up < 60; up += 0.25) assertTrue(bend.out(up + 0.25) > bend.out(up), "radius " + radius + " at " + up);
        }
    }

    /** A leaf's corner is at its block's edge; a trunk thicker than a block is past it before it leans. */
    @Test
    void nothingOfAnyTreeGoesFartherThanASectionIsLookedFor() {
        for (int radius = THINNEST; radius <= 31; radius++) {
            final Bend bend = Bend.of(HARD, radius);
            final double past = Math.max(0, radius / 16.0 - 0.5);
            if (radius <= THICKEST) assertTrue(past + bend.out(500) < SODIUM, "radius " + radius);
            assertTrue(bend.most() > 0, "radius " + radius);
        }
        // a plain oak still leans plainly at the height of its crown
        assertTrue(Bend.of(HARD, 8).out(8) > 0.75);
    }

    /** Soil and roots do not lean: bark that is not on its block's edge there shows a hole or a step. */
    @Test
    void onTheGroundItStandsWhereItsBlockStands() {
        for (int radius = THINNEST; radius <= THICKEST; radius++) {
            final Bend bend = Bend.of(HARD, radius);
            // what lies below the foot, as the soil that falls with a tree does, goes with the foot
            for (final double up : new double[] {0, -0.5, -1}) assertEquals(0, bend.at(up).length(), "radius " + radius + " at " + up);
        }
    }

    /** What a feller cuts and what is drawn of it lies on the bark that is seen, not beside it. */
    @Test
    void atTheNotchAndTheCutTheBarkIsAllButWhereItStands() {
        final Bend bend = Bend.of(HARD, 8);
        // the lines of the notch lie 1/32 before the bark
        for (final double up : new double[] {Bark.FLOOR, Bark.BACK, Bark.TOP}) {
            assertTrue(bend.out(up) < 1 / 32.0 - 0.005, "at " + up);
            // a face is drawn straight from the lower end of its block to the upper, and marks are to lie on it
            assertEquals(bend.out(1) * up, bend.out(up), 1e-12);
        }
    }

    @Test
    void itGoesTheWayTheTreeLeans() {
        final Lean lean = new Lean(6, 0.6, -0.8);
        final Vec3 at = Bend.of(lean, 8).at(5);
        assertEquals(0, at.y);
        assertTrue(at.x > 0 && at.z < 0);
        assertEquals(0.6 / -0.8, at.x / at.z, 1e-9);
        // two blocks of wood, one on the other, meet
        final Bend bend = Bend.of(lean, 8);
        assertEquals(0, bend.at(3).add(bend.between(3, 4)).distanceTo(bend.at(4)), 1e-12);
    }
}
