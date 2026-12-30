package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** 0.13.0: the test handler's drag rule, the analyst's four cases and the author's answer 93 (suite/heddle/docs/testing.md). */
class DragRuleTest {

    private static final DragRule.Pair A = new DragRule.Pair(10, Direction.NORTH);
    private static final DragRule.Pair REVEALED = new DragRule.Pair(26, Direction.NORTH);   // the cell behind A, uncovered by its chip
    private static final DragRule.Pair B = new DragRule.Pair(11, Direction.NORTH);

    @Test
    void pressAndHoldStillTakesOneChip() {
        final DragRule r = new DragRule();
        assertTrue(r.press(A));
        r.chipped(REVEALED);
        for (int i = 0; i < 20; i++) assertFalse(r.frame(REVEALED, false), "a still crosshair on the uncovered face");
    }

    @Test
    void jigglingOnTheUncoveredFaceTakesNothing() {
        final DragRule r = new DragRule();
        assertTrue(r.press(A));
        r.chipped(REVEALED);
        for (int i = 0; i < 20; i++) assertFalse(r.frame(REVEALED, true), "the mouse moves a hair, the crosshair stays on the uncovered face");
    }

    @Test
    void leavingAndComingBackChipsTheUncoveredFace() {
        final DragRule r = new DragRule();
        assertTrue(r.press(A));
        r.chipped(REVEALED);
        assertTrue(r.frame(B, true), "a new face: chipped");
        r.chipped(new DragRule.Pair(27, Direction.NORTH));
        assertTrue(r.frame(REVEALED, true), "back on the face the first chip uncovered: answer 93 A, it may be chipped");
    }

    @Test
    void aSweepChipsEachNewFaceOnceAndAMovingBodyUnderAStillCrosshairNothing() {
        final DragRule r = new DragRule();
        assertTrue(r.press(A));
        r.chipped(REVEALED);
        int chips = 0;
        for (int i = 0; i < 5; i++) {
            final DragRule.Pair face = new DragRule.Pair(100 + i, Direction.NORTH);
            if (r.frame(face, true)) {
                chips++;
                r.chipped(new DragRule.Pair(200 + i, Direction.NORTH));
            }
            assertFalse(r.frame(new DragRule.Pair(200 + i, Direction.NORTH), true), "the face its chip uncovered, still under the crosshair");
        }
        assertTrue(chips == 5, "each new face once: " + chips);
        // a riding body turning under a still crosshair: the pair changes, the ray does not
        final DragRule still = new DragRule();
        still.press(null);
        assertFalse(still.frame(A, false));
        assertFalse(still.frame(B, false), "the body moved, the crosshair did not");
    }
}
