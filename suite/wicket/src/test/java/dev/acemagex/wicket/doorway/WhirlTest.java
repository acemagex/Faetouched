package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WhirlTest {

    @Test
    void itIsPaintedTwentyTimesASecondHoweverFastThePicturesCome() {
        for (final int rate : new int[] {20, 60, 144, 240}) {
            final Whirl w = new Whirl();
            assertTrue(w.step(0, 0, 0), "the first picture at once");
            int painted = 0;
            for (int i = 0; i < rate * 10; i++) if (w.step(0.5, 0, 1.0 / rate)) painted++;
            assertEquals(200, painted, 1, "at " + rate + " pictures a second");
        }
    }

    @Test
    void itTurnsAsFarAtAnyRateOfPictures() {
        final double[] turned = new double[2];
        for (int k = 0; k < 2; k++) {
            final Whirl w = new Whirl();
            final int rate = k == 0 ? 30 : 200;
            for (int i = 0; i < rate * 5; i++) w.step((double) i / (rate * 5), 0, 1.0 / rate);
            turned[k] = w.turned();
        }
        assertEquals(turned[0], turned[1], 0.1);
    }

    /** The speed grows by more than ten times, and yet no picture is far from the last one. */
    @Test
    void itNeverLeaps() {
        final Whirl w = new Whirl();
        double turned = 0, fallen = 0;
        for (double t = 0; t < 30; t += Whirl.BEAT) {
            final double level = Math.min(1, t / 20), open = Math.clamp((t - 21) / 3.2, 0, 1);
            // a hitch now and then
            w.step(level, open, t % 5 < 0.05 ? 3 : Whirl.BEAT);
            final double by = w.turned() - turned, down = w.fallen() - fallen;
            assertTrue(by >= 0 && by < 2 * Whirl.BEAT * 7.01 + 1e-9 || by < -Whirl.ROUND / 2, "it turned by " + by + " at " + t);
            assertTrue(down >= 0 && down < 0.1, "the stars fell by " + down + " at " + t);
            turned = w.turned();
            fallen = w.fallen();
        }
    }

    /** Each ring turns and falls at its own share of the speed. All of them must be where they began when a sum begins anew. */
    @Test
    void whereTheSumsBeginAnewThePictureIsTheSame() {
        // the whirl's own turn, the three rings of stars, the comets and the edge of the hole, as in stars.fsh
        for (final double share : new double[] {1, 0.55, 0.8, 1.1, 0.35, 1.25}) whole(Whirl.ROUND * share / (2 * Math.PI));
        for (final double share : new double[] {0.55, 0.8, 1.1}) whole(Whirl.ROWS * share / 64);
    }

    private static void whole(final double turns) {
        assertEquals(Math.rint(turns), turns, 1e-9);
    }

    @Test
    void theNearerTheWorldTheFaster() {
        double turning = 0, falling = 0;
        for (double l = 0; l <= 1; l += 0.1) {
            assertTrue(Whirl.turning(l, 0) > turning && Whirl.falling(l) > falling);
            turning = Whirl.turning(l, 0);
            falling = Whirl.falling(l);
        }
        assertTrue(Whirl.turning(1, 1) > 4 * turning, "and as the door opens faster still");
        assertFalse(new Whirl().turned() > 0);
    }
}
