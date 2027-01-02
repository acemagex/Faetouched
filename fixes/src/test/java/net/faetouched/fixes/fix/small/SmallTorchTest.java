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
        // the block that they stand on, the next one, and the one after it
        assertTrue(SmallTorch.onBlock(theirs(0.5), TORCH, TINY) > 10);
        assertEquals(6.5, SmallTorch.onBlock(theirs(1), TORCH, TINY), 1e-9);
        // theirs go below 0 near the end, and that is no light too
        for (double far = 2; far < 9; far += 0.25) assertTrue(SmallTorch.onBlock(theirs(far), TORCH, TINY) <= 0);
    }

    @Test
    void aQuarterAsLargeIsHalfAsFar() {
        for (double far = 0; far < 3; far += 0.25) assertEquals(theirs(2 * far), SmallTorch.onBlock(theirs(far), TORCH, 0.25F), 1e-9);
    }

    @Test
    void aShaderPackIsToldOfHalf() {
        assertEquals(7, SmallTorch.inHand(TORCH, TINY));
        assertEquals(0, SmallTorch.inHand(0, TINY));
    }
}
