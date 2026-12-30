package dev.acemagex.pollard.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class BarkTest {

    private static final BlockPos BASE = new BlockPos(-3, 71, 12);

    private static void near(final Vec3 expected, final Vec3 found, final String what) {
        assertTrue(expected.distanceTo(found) < 1e-5, what + ": " + found + ", not " + expected);
    }

    @Test
    void aPlaceIsMeasuredFromTheMiddleOfTheTrunk() {
        final Bark thin = new Bark(BASE, 6);
        near(new Vec3(-2.5, 71.5, 12.125), thin.at(Direction.NORTH, 0, 0.5, 0), "the bark in the north");
        near(new Vec3(-2.5, 71.5, 12.875 + 0.25), thin.at(Direction.SOUTH, 0, 0.5, 0.25), "before the bark in the south");
        final Bark thick = new Bark(BASE, 24);
        near(new Vec3(-1, 71, 12.5), thick.at(Direction.EAST, 0, 0, 0), "a thick trunk's bark lies past its block");
    }

    /** To the right means to the right of one who looks at that side. */
    @Test
    void rightIsTheRightOfOneWhoLooksAtIt() {
        for (final Direction side : Direction.Plane.HORIZONTAL) {
            final Bark bark = new Bark(BASE, 8);
            final Vec3 right = bark.at(side, 1, 0, 0).subtract(bark.at(side, 0, 0, 0));
            near(Vec3.atLowerCornerOf(side.getOpposite().getClockWise().getNormal()), right, side.toString());
        }
    }

    @Test
    void whoeverStandsBeforeItIsBeforeOneSide() {
        final Bark bark = new Bark(BASE, 8);
        final Vec3 middle = Vec3.atBottomCenterOf(BASE);
        for (final Direction side : Direction.Plane.HORIZONTAL) {
            final Vec3 out = Vec3.atLowerCornerOf(side.getNormal());
            final Vec3 across = Vec3.atLowerCornerOf(side.getClockWise().getNormal());
            for (final double off : new double[] {-1.9, 0, 1.9}) assertEquals(side, bark.before(middle.add(out.scale(2)).add(across.scale(off))));
        }
    }

    /** Heddle anchors things on the faces of blocks, and the bark lies on none: every place on it is some way behind the face it is anchored on. */
    @Test
    void everyPlaceOnTheBarkIsBehindAFaceOfItsOwnBlock() {
        for (int radius = 5; radius <= 24; radius++) {
            final Bark bark = new Bark(BASE, radius);
            for (final Direction side : Direction.Plane.HORIZONTAL) {
                for (double right = -0.9; right <= 0.95; right += 0.15) {
                    for (final double up : new double[] {Bark.FLOOR, Bark.BACK, Bark.TOP}) {
                        final String what = "radius " + radius + ", " + side + ", " + right + " right, " + up + " up";
                        final Vec3 on = bark.at(side, right * bark.half(), up, 0);
                        final Bark.Place place = bark.place(side, right * bark.half(), up);
                        final Anchor.Face face = place.on();
                        assertEquals(side, face.face(), what);
                        assertEquals(BASE.getY(), face.pos().getY(), what);
                        assertTrue(place.behind() >= -1e-6 && place.behind() < 1, what + ": " + place.behind() + " behind");
                        near(on, face.world().subtract(Vec3.atLowerCornerOf(side.getNormal()).scale(place.behind())), what);
                    }
                }
            }
        }
    }

    /** The step of wood between the two cuts is what the tree hinges on. */
    @Test
    void theBackCutIsAboveTheLevelCutAndBelowTheMouthsTop() {
        assertTrue(Bark.FLOOR < Bark.BACK && Bark.BACK < Bark.TOP && Bark.TOP < 1);
    }
}
