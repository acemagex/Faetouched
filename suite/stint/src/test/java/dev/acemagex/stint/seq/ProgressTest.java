package dev.acemagex.stint.seq;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.stint.api.StepState;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The contract's sequence rules ("A sequence", "Four states"), with no game. */
class ProgressTest {

    private static final StepState P = StepState.PENDING;

    private static List<StepState> pending(final int n) {
        return new ArrayList<>(Collections.nCopies(n, P));
    }

    @Test
    void theFirstRequiredStepIsCurrentAndOptionalsBeforeItAreOpen() {
        final List<Boolean> opt = List.of(true, false, true, true, false);
        assertEquals(List.of(0, 1), Progress.open(opt, pending(5)));
    }

    @Test
    void optionalsBetweenTwoRequiredOpenTogetherWhenTheFirstResolves() {
        final List<Boolean> opt = List.of(false, true, true, false);
        List<StepState> s = pending(4);
        assertEquals(List.of(0), Progress.open(opt, s));
        final List<StepState> before = s;
        s = Progress.resolve(opt, s, 0, StepState.PASSED);
        assertEquals(List.of(1, 2, 3), Progress.open(opt, s));
        assertEquals(List.of(1, 2, 3), Progress.opened(opt, before, s));
        // any order: the second optional before the first
        s = Progress.resolve(opt, s, 2, StepState.PASSED);
        assertEquals(List.of(1, 3), Progress.open(opt, s));
    }

    @Test
    void anUnplayedOptionalIsSkippedWhenTheNextRequiredResolves() {
        final List<Boolean> opt = List.of(false, true, false);
        List<StepState> s = Progress.resolve(opt, pending(3), 0, StepState.PASSED);
        s = Progress.resolve(opt, s, 2, StepState.PASSED);
        assertEquals(List.of(StepState.PASSED, StepState.SKIPPED, StepState.PASSED), s);
        assertTrue(Progress.complete(opt, s));
        assertTrue(Progress.open(opt, s).isEmpty());
    }

    @Test
    void noStepReturnsToPending() {
        final List<Boolean> opt = List.of(false, false);
        final List<StepState> s = Progress.resolve(opt, pending(2), 0, StepState.FAILED);
        assertThrows(IllegalArgumentException.class, () -> Progress.resolve(opt, s, 0, StepState.PENDING));
        // a resolved step is not open, so it cannot be resolved again either
        assertThrows(IllegalArgumentException.class, () -> Progress.resolve(opt, s, 0, StepState.PASSED));
        assertEquals(StepState.FAILED, s.get(0));
    }

    @Test
    void aStepNotYetOpenCannotResolve() {
        final List<Boolean> opt = List.of(false, false);
        assertThrows(IllegalArgumentException.class, () -> Progress.resolve(opt, pending(2), 1, StepState.PASSED));
    }

    @Test
    void onlyAnOptionalStepIsSkipped() {
        final List<Boolean> opt = List.of(true, false);
        assertThrows(IllegalArgumentException.class, () -> Progress.resolve(opt, pending(2), 1, StepState.SKIPPED));
        assertEquals(StepState.SKIPPED, Progress.resolve(opt, pending(2), 0, StepState.SKIPPED).get(0));
    }

    @Test
    void aFailedRequiredStepStillMovesTheSequenceOn() {
        final List<Boolean> opt = List.of(false, false);
        final List<StepState> s = Progress.resolve(opt, pending(2), 0, StepState.FAILED);
        assertEquals(List.of(1), Progress.open(opt, s));
        assertFalse(Progress.complete(opt, s));
    }

    @Test
    void aSequenceEndsOnARequiredStep() {
        assertThrows(IllegalArgumentException.class, () -> Progress.open(List.of(false, true), pending(2)));
        assertThrows(IllegalArgumentException.class, () -> Progress.open(List.of(), List.of()));
    }
}
