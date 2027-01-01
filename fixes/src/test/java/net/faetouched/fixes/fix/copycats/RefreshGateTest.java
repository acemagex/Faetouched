package net.faetouched.fixes.fix.copycats;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RefreshGateTest {

    @Test
    void withEverythingOnNothingIsMadeAnew() {
        RefreshGate gate = new RefreshGate();
        for (int world = 0; world < 3; world++) {
            assertFalse(gate.needed(false));
        }
    }

    @Test
    void whatIsOffIsHiddenEachTime() {
        RefreshGate gate = new RefreshGate();
        assertTrue(gate.needed(true));
        // another block may have been switched off meanwhile, and the gate isn't told which
        assertTrue(gate.needed(true));
    }

    @Test
    void whatIsSwitchedOnAgainIsShownOnce() {
        RefreshGate gate = new RefreshGate();
        gate.needed(true);
        assertTrue(gate.needed(false));
        assertFalse(gate.needed(false));
    }
}
