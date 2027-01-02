package net.faetouched.fixes.fix.small;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SmallTorchTest {

    private static final int TORCH = 14;
    private static final float TINY = 1 / 32F;

    /** As LambDynamicLights reckons: 15 levels on 7.75 blocks. */
    private static double theirs(double far) {
        return far > SmallTorch.REACH ? 0 : TORCH - far / SmallTorch.REACH * 15;
    }

    @Test
    void nothingChangesForAnybodyElse() {
        for (final float size : new float[] {0.5F, 1, 3}) {
            for (double far = 0; far < 9; far += 0.25) assertEquals(theirs(far), SmallTorch.onBlock(theirs(far), TORCH, size));
            assertEquals(TORCH, SmallTorch.inHand(TORCH, size));
        }
    }

    @Test
    void aTinyOneLightsTheGroundCloseBy() {
        assertEquals(TORCH, SmallTorch.onBlock(theirs(0), TORCH, TINY));
        // from the middle of a block: their own, the four beside it and the four at its corners, of which the ground at their feet gets the middle
        final double own = SmallTorch.onBlock(theirs(0.5), TORCH, TINY), beside = SmallTorch.onBlock(theirs(Math.hypot(1, 0.5)), TORCH, TINY), corner = SmallTorch.onBlock(theirs(1.5), TORCH, TINY);
        final double large = (theirs(0.5) + 2 * theirs(Math.hypot(1, 0.5)) + theirs(1.5)) / 4;
        assertTrue((own + 2 * beside + corner) / 4 > 0.8 * large, own + ", " + beside + ", " + corner + " beside " + large);
        // theirs go below 0 near the end, and that is no light too
        for (double far = 2; far < 9; far += 0.25) assertTrue(SmallTorch.onBlock(theirs(far), TORCH, TINY) <= 0);
    }

    @Test
    void aQuarterAsLargeIsHalfAsFarAndFallsLater() {
        for (double far = 0.25; far < 3.5; far += 0.25) assertTrue(SmallTorch.onBlock(theirs(far), TORCH, 0.25F) > theirs(2 * far));
        for (double far = 4; far < 9; far += 0.25) assertTrue(SmallTorch.onBlock(theirs(far), TORCH, 0.25F) <= 0);
    }

    @Test
    void aShaderPackIsToldOfLess() {
        assertEquals(8, SmallTorch.inHand(TORCH, TINY));
        assertEquals(0, SmallTorch.inHand(0, TINY));
    }
}
