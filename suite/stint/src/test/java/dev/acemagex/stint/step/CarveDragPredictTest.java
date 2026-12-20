package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/**
 * 0.7.0 (docs/api-sketch-0.7.md, 3.4; the analyst's check, finding 5): while this client's chips wait for the server, a
 * frame with nothing under the crosshair keeps the pair remembered, so the face a chip uncovered is not taken for a new
 * one when the server's word lands. Not predicting, it forgets.
 */
class CarveDragPredictTest {

    private static final CarveDrag.Pair UNCOVERED = new CarveDrag.Pair(26, Direction.NORTH);
    private static final CarveDrag.Pair OTHER = new CarveDrag.Pair(11, Direction.NORTH);

    /** A drag that has chipped once and now rests on the face the chip uncovered. */
    private static CarveDrag resting() {
        final CarveDrag d = new CarveDrag();
        assertTrue(d.press(new CarveDrag.Pair(10, Direction.NORTH)));
        d.chipped(UNCOVERED);
        return d;
    }

    @Test
    void whilePredictingAnEmptyFrameKeepsThePairSoTheUncoveredFaceIsNotChipped() {
        final CarveDrag d = resting();
        assertFalse(d.frame(null, true, true), "nothing under the crosshair");
        assertEquals(UNCOVERED, d.seen(), "the pair is still remembered");
        assertFalse(d.frame(UNCOVERED, true, true), "the server's word lands: the same pair is not a new face");
        assertTrue(d.frame(OTHER, true, true), "a different face is");
    }

    @Test
    void notPredictingAnEmptyFrameForgetsThePair() {
        final CarveDrag d = resting();
        assertFalse(d.frame(null, true, false));
        assertEquals(null, d.seen(), "forgotten");
        assertTrue(d.frame(UNCOVERED, true, false), "back on that face after the crosshair left it (answer 93 A): chipped");
    }

    @Test
    void aFrameWithAPairRemembersItWhetherOrNotPredicting() {
        for (final boolean predicting : new boolean[] {true, false}) {
            final CarveDrag d = resting();
            assertFalse(d.frame(OTHER, false, predicting), "the ray did not move: no chip, the pair is remembered");
            assertEquals(OTHER, d.seen());
            assertFalse(d.frame(OTHER, true, predicting), "the same pair again");
        }
    }

    @Test
    void theTwoArgumentFrameIsTheNotPredictingOne() {
        final CarveDrag d = resting();
        assertFalse(d.frame(null, true));
        assertEquals(null, d.seen());
    }
}
