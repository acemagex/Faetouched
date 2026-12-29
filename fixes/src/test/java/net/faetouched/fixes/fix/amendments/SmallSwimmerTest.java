package net.faetouched.fixes.fix.amendments;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SmallSwimmerTest {

    private static final float SMALL = 0.0625F;

    /** What the game does to a swimmer's height in one tick while jump is held, with Amendments' hold before it. */
    private static final class Swimmer {
        final double size;
        final double push;
        final double pull;
        final double highest;
        double depth;
        double speed;

        /** Depth is Amendments' own: 0 where the water stands as far below the eyes as it should. */
        Swimmer(double size, double depth, double pull, double highest) {
            this.size = size;
            this.push = 0.04 * Math.sqrt(size);
            this.pull = pull;
            this.highest = highest;
            this.depth = depth;
        }

        void tick() {
            if (depth > highest) {
                speed += push;
                speed += (Math.clamp(depth * pull, -0.1, 0.1) - speed) * 0.5;
            }
            depth -= speed;
            speed = speed * 0.8 - 0.08 * Math.sqrt(size) / 16;
        }
    }

    @Test
    void nobodyOfNormalSizeOrLargerIsTouched() {
        for (final double own : new double[] {0.3, -0.4, 0.8, 0.9}) {
            for (final float size : new float[] {1, 1.5F, 16}) {
                assertEquals(own, SmallSwimmer.length(own, size));
                assertEquals(own, SmallSwimmer.pull(own, size));
            }
        }
    }

    /** A body of 0.1125 at the surface has less than its height of water about it. */
    @Test
    void aSmallOneAtTheSurfaceHasWaterEnoughToClimbOut() {
        assertTrue(SmallSwimmer.length(0.3, SMALL) < 0.1125 / 4);
    }

    /** Held at the surface: the water stands between their eyes and their middle, and they come to rest. */
    @Test
    void aSmallOneFloatsAsQuietlyAsABigOne() {
        for (final float size : new float[] {1, 0.5F, SMALL}) {
            final double highest = SmallSwimmer.length(-0.4, size);
            final Swimmer one = new Swimmer(size, 0.5 * size, SmallSwimmer.pull(0.3, size), highest);
            for (int i = 0; i < 100; i++) one.tick();
            final double rests = one.depth;
            for (int i = 0; i < 40; i++) {
                one.tick();
                assertEquals(rests, one.depth, 1e-3 * size, "size " + size);
            }
            assertTrue(rests > highest && rests <= 0, "size " + size + " rests at " + rests);
        }
    }
}
