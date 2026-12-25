package dev.acemagex.nock.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.nock.rules.Stringing.End;
import java.util.Collections;
import org.junit.jupiter.api.Test;

class StringingTest {

    private static final Figures F = Figures.PLACEHOLDER;
    private static final Limbs EVEN = new Limbs(Collections.nCopies(Limbs.PARTS, 1.0));

    @Test
    void tooEarlySlipsOffAndWellPastItStrains() {
        final int meet = F.meetTicks();
        assertEquals(End.SLIPPED, Stringing.end(0, F));
        assertEquals(End.SLIPPED, Stringing.end(meet - F.meetSpare() - 1, F));
        assertEquals(End.STRUNG, Stringing.end(meet - F.meetSpare(), F));
        assertEquals(End.STRUNG, Stringing.end(meet + F.meetSpare(), F));
        assertEquals(End.STRAINED, Stringing.end(meet + F.meetSpare() + 1, F));
    }

    @Test
    void aBowStrungInTimeLosesNothingAndOneForgottenLosesALittle() {
        for (int held = 0; held <= F.meetTicks() + F.meetSpare(); held++) assertEquals(0, Stringing.strain(held, F));
        assertEquals(F.strain(), Stringing.strain(F.meetTicks() + F.meetSpare() + 1, F), 1e-9);
        assertEquals(F.mostStrain(), Stringing.strain(100_000, F), 1e-9);
        assertTrue(F.mostStrain() <= 0.2, "a little");
    }

    /** What the eye goes by: the tip is at the loop at the tick that is right, and comes down to it at an even pace. */
    @Test
    void theTipMeetsTheLoopWhenItIsTime() {
        final Stringing s = new Stringing(1000);
        final double loop = tip(F.brace());
        assertEquals(loop, tip(s.draw(1000 + F.meetTicks(), F)), 1e-9);
        double least = 1;
        double most = 0;
        for (int t = 5; t < F.meetTicks(); t++) {
            final double step = tip(s.draw(1000 + t, F)) - tip(s.draw(1001 + t, F));
            least = Math.min(least, step);
            most = Math.max(most, step);
        }
        assertTrue(least > 0 && most < 1.6 * least, "an even pace: " + least + " to " + most);
        final double off = tip(s.draw(1000 + F.meetTicks() - F.meetSpare(), F)) - loop;
        assertTrue(off > 0.4 / 16 && off < BowMesh.LOOP, "just early enough it is seen in the loop, and off its middle: " + off * 16 + " pixels");
    }

    @Test
    void itStopsBendingWhereTheStrainIsAtItsMost() {
        final Stringing s = new Stringing(0);
        final long stops = Stringing.stops(F);
        assertEquals(F.mostStrain(), Stringing.strain(stops, F), 1e-9);
        assertTrue(Stringing.strain(stops - 1, F) < F.mostStrain());
        assertEquals(s.draw(stops, F), s.draw(stops + 5000, F));
        assertEquals(s.way(stops, F), s.way(stops + 5000, F));
        assertTrue(s.draw(stops, F) <= 1);
        assertEquals(0, s.draw(-20, F));
    }

    /** What somebody saw is older than what the server knows: held as long as they thought, never longer, and by no more than is allowed. */
    @Test
    void theirDelayIsTakenOff() {
        assertEquals(43, Stringing.seen(45, 100, F));
        assertEquals(45, Stringing.seen(45, 0, F));
        assertEquals(45 - F.meetSpare(), Stringing.seen(45, 60_000, F));
        assertEquals(45, Stringing.seen(45, -100, F));
    }

    private static double tip(final double draw) {
        final BowShape.Spot[] limb = BowShape.limb(EVEN, 1, draw);
        return limb[limb.length - 1].y();
    }
}
