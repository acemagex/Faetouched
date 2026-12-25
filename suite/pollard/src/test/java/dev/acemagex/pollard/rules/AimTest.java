package dev.acemagex.pollard.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.SplittableRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class AimTest {

    private static final double A_HAIR = 1e-6;

    /** A lean this far away from a notch in the north (below 0: towards it) and this far to its right, the east. */
    private static Lean leaning(final double against, final double right) {
        final double degrees = Math.hypot(against, right);
        return degrees == 0 ? new Lean(0, 0, -1) : new Lean(degrees, right / degrees, against / degrees);
    }

    private static Aim north(final double against, final double right, final double trueness) {
        return new Aim(leaning(against, right), Direction.NORTH, trueness);
    }

    @Test
    void aLeanIsReadFromTheNotch() {
        final Aim aim = north(3, 2, 0);
        assertEquals(3, aim.against(), 1e-9);
        assertEquals(2, aim.aside(), 1e-9);
        // the same tree, its notch in the east: it leans that way by 2, and to the right of one who looks east lies the south
        final Aim east = new Aim(leaning(3, 2), Direction.EAST, 0);
        assertEquals(-2, east.against(), 1e-9);
        assertEquals(3, east.aside(), 1e-9);
    }

    @Test
    void aTreeThatLeansAwayALittleTipsByItself() {
        assertEquals(0, north(-7, 0, 0).wedges());
        assertEquals(0, north(0, 0, 0).wedges());
        assertEquals(0, north(1, 0, 0).wedges());
        assertEquals(2, north(1 + A_HAIR, 0, 0).wedges());
    }

    @Test
    void theFurtherItLeansAwayTheMoreWedges() {
        assertEquals(2, north(4 - A_HAIR, 0, 0).wedges());
        assertEquals(3, north(4 + A_HAIR, 0, 0).wedges());
        assertEquals(4, north(5.5 + A_HAIR, 0, 0).wedges());
        assertEquals(4, north(Lean.MOST, 0, 0).wedges());
    }

    @Test
    void aRoughNotchHoldsTwoDegreesToTheSideAndATrueOneSix() {
        assertEquals(Direction.NORTH, north(0, 2 - A_HAIR, 0).falls());
        assertEquals(Direction.EAST, north(0, 2 + A_HAIR, 0).falls());
        assertEquals(Direction.WEST, north(0, -2 - A_HAIR, 0).falls());
        assertEquals(Direction.NORTH, north(0, 4 - A_HAIR, 0.5).falls());
        assertEquals(Direction.EAST, north(0, 4 + A_HAIR, 0.5).falls());
        assertEquals(Direction.NORTH, north(0, 6 - A_HAIR, 1).falls());
        assertEquals(Direction.WEST, north(0, -6 - A_HAIR, 1).falls());
    }

    /** It goes over to the side as the hinge gets thin, so there is nothing left to wedge. */
    @Test
    void aTreePulledRoundNeedsNoWedges() {
        final Aim aim = north(3, 4, 0);
        assertEquals(Direction.EAST, aim.falls());
        assertEquals(0, aim.wedges());
        assertEquals(2, north(3, 4, 0.6).wedges());
    }

    @Test
    void withoutAHingeItFallsTheWayItLeans() {
        assertEquals(Direction.SOUTH, north(3, 1, 1).fallsLoose());
        assertEquals(Direction.EAST, north(1, 3, 1).fallsLoose());
    }

    /** The second strip on the ground: as strong as can be with a rough notch, and gone in the moment the notch holds. */
    @Test
    void theBetterTheNotchTheLessTheLeanPulls() {
        assertEquals(0, north(6, 2, 0).pulled(), 1e-9);
        assertEquals(1, north(0, 5, 0).pulled(), 1e-9);
        assertEquals(1.0 / 3, north(0, -5, 0.5).pulled(), 1e-9);
        assertEquals(Direction.EAST, north(0, 5, 0).round());
        assertEquals(Direction.WEST, north(0, -5, 0).round());
        for (double trueness = 0; trueness <= 1; trueness += 0.01) {
            final Aim aim = north(1, 5, trueness);
            assertEquals(aim.falls() != Direction.NORTH, aim.pulled() > 0, "at " + trueness);
        }
    }

    /**
     * The two fellers of the design page, over many trees and any of the four ways: a rough notch and no wedges lands the tree
     * where it was meant 59 times in 100, a true notch and wedges 98 times.
     */
    @Test
    void whoReadsTheTreeLandsIt() {
        final SplittableRandom random = new SplittableRandom(52);
        final int trees = 200_000;
        int careless = 0;
        int careful = 0;
        int most = 0;
        for (int i = 0; i < trees; i++) {
            final Lean lean = Lean.at(new BlockPos(random.nextInt(-30_000, 30_000), random.nextInt(-60, 300), random.nextInt(-30_000, 30_000)));
            final Direction meant = Direction.from2DDataValue(random.nextInt(4));
            final Aim rough = new Aim(lean, meant, 0);
            if (rough.falls() == meant && rough.wedges() == 0) careless++;
            final Aim good = new Aim(lean, meant, 1);
            if (good.falls() == meant) careful++;
            most = Math.max(most, good.wedges());
        }
        assertEquals(0.5863, careless / (double) trees, 0.005);
        assertEquals(0.9827, careful / (double) trees, 0.005);
        assertEquals(4, most);
    }

    @Test
    void whatCannotBeIsRefused() {
        final Lean lean = leaning(1, 1);
        assertThrows(IllegalArgumentException.class, () -> new Aim(lean, Direction.UP, 0));
        assertThrows(IllegalArgumentException.class, () -> new Aim(lean, Direction.NORTH, 1.01));
        assertThrows(IllegalArgumentException.class, () -> new Aim(lean, Direction.NORTH, Double.NaN));
        assertTrue(new Aim(lean, Direction.NORTH, 1).holds() < Lean.MOST, "some leans are beyond any notch");
    }
}
