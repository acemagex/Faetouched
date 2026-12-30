package net.faetouched.fixes.fix.small;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SmallPaceTest {

    private static final float TINY = 0.03125F;

    @Test
    void aSmallBodyGetsTheShareItHasLeft() {
        assertEquals(TINY, SmallPace.length(TINY));
        assertEquals(0.25, SmallPace.share(TINY, 0.02, 0.08), 1e-12);
        assertEquals(0, SmallPace.share(TINY, -0.02, 0.08), "a body that falls upward is not pushed backward");
    }

    /** Wall-Jump lets the second jump come below 0.333 a tick, right under what a jump has left after its first tick: at any pace. */
    @Test
    void aHeldKeyDoesntSpendTheSecondJump() {
        final double most = 0.333;
        for (final double[] pace : new double[][] {{0.167, 0.25}, {0.0625, 0.0625}, {1, 1}}) {
            final double jump = 0.42F * pace[0];
            final double gravity = 0.08 * pace[1];
            final double first = (jump - gravity) * 0.98F;
            final double limit = most * SmallPace.share(TINY, jump - gravity, 0.42F - 0.08);
            assertTrue(first >= limit, "after one tick it rises by " + first + ", and the limit is " + limit);
            assertTrue((first - gravity) * 0.98F < limit, "after two it comes");
        }
    }

    /** Exactly 1, so that no sum of another mod changes by a rounding. */
    @Test
    void everybodyElseGetsAll() {
        for (final float size : new float[] {1, 1.5F, 0}) {
            assertEquals(1, SmallPace.length(size));
            assertEquals(1, SmallPace.share(size, 0.02, 0.08));
        }
    }

    /**
     * A flight as Icarus makes it, with the game's own rules for wings: ten seconds of it at a quarter of the gravity and with the look cut
     * to a quarter are the same flight, a quarter as fast and a quarter as far.
     */
    @Test
    void aFlightKeepsItsShape() {
        final double[] large = flies(0.08, 1);
        final double[] small = flies(0.02, SmallPace.share(TINY, 0.02, 0.08));
        for (int i = 0; i < large.length; i++) assertEquals(large[i] / 4, small[i], 1e-9);
    }

    /** Speed and place after 200 ticks, looking up a little: {@code LivingEntity.travel} with wings, then the pull of Icarus. */
    private static double[] flies(double gravity, double share) {
        final double pitch = Math.toRadians(-20);
        final double lookY = -Math.sin(pitch);
        final double lookX = Math.cos(pitch);
        double vx = 0;
        double vy = 0;
        double x = 0;
        double y = 0;
        for (int tick = 0; tick < 200; tick++) {
            final double wasAcross = Math.abs(vx);
            final double lift = Math.cos(pitch) * Math.cos(pitch);
            vy += gravity * (-1 + lift * 0.75);
            if (vy < 0) {
                final double turned = vy * -0.1 * lift;
                vx += turned;
                vy += turned;
            }
            final double risen = wasAcross * -Math.sin(pitch) * 0.04;
            vx -= risen;
            vy += risen * 3.2;
            vx = vx * 0.99;
            vy = vy * 0.98;
            x += vx;
            y += vy;
            final double pull = 0.0125;
            vx += lookX * share * pull + (lookX * share * 1.5 - vx) * pull;
            vy += lookY * share * pull + (lookY * share * 1.5 - vy) * pull;
        }
        return new double[] {vx, vy, x, y};
    }
}
