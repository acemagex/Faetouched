package net.faetouched.fixes.fix.citadel;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CitadelTickRateGateTest {

    @Test
    void resetWithNoRateOfCitadelsIsHeld() {
        final CitadelTickRateGate gate = new CitadelTickRateGate();
        assertFalse(gate.allowReset());
        assertFalse(gate.allowReset());
    }

    @Test
    void firstSetGoesThrough() {
        assertTrue(new CitadelTickRateGate().allowSet(100L, 20.0F));
    }

    @Test
    void repeatedSetIsHeldWhileTheServerKeepsCitadelsRate() {
        final CitadelTickRateGate gate = new CitadelTickRateGate();
        assertTrue(gate.allowSet(100L, 20.0F));
        assertFalse(gate.allowSet(100L, CitadelTickRateGate.rateFor(100L)));
    }

    @Test
    void repeatedSetGoesThroughWhenTheRateWasChangedUnderIt() {
        final CitadelTickRateGate gate = new CitadelTickRateGate();
        assertTrue(gate.allowSet(100L, 20.0F));
        assertTrue(gate.allowSet(100L, 5.0F));
    }

    @Test
    void newLengthGoesThrough() {
        final CitadelTickRateGate gate = new CitadelTickRateGate();
        assertTrue(gate.allowSet(100L, 20.0F));
        assertTrue(gate.allowSet(25L, CitadelTickRateGate.rateFor(100L)));
    }

    @Test
    void resetAfterCitadelsOwnRateGoesThroughOnce() {
        final CitadelTickRateGate gate = new CitadelTickRateGate();
        assertTrue(gate.allowSet(100L, 20.0F));
        assertTrue(gate.allowReset());
        assertFalse(gate.allowReset());
    }

    @Test
    void setAfterResetGoesThroughAgain() {
        final CitadelTickRateGate gate = new CitadelTickRateGate();
        assertTrue(gate.allowSet(100L, 20.0F));
        assertTrue(gate.allowReset());
        assertTrue(gate.allowSet(100L, CitadelTickRateGate.rateFor(100L)));
    }

    @Test
    void rateMatchesCitadelsExpression() {
        assertTrue(Float.compare(10.0F, CitadelTickRateGate.rateFor(100L)) == 0);
        assertTrue(Float.compare(20.0F, CitadelTickRateGate.rateFor(50L)) == 0);
    }

    @Test
    void rateIsClampedAtOneAsVanillaStoresIt() {
        assertTrue(Float.compare(1.0F, CitadelTickRateGate.rateFor(2000L)) == 0);
        final CitadelTickRateGate gate = new CitadelTickRateGate();
        assertTrue(gate.allowSet(2000L, 20.0F));
        assertFalse(gate.allowSet(2000L, 1.0F));
    }

    @Test
    void oneGatePerServer() {
        final Object a = new Object();
        final Object b = new Object();
        assertSame(CitadelTickRateGate.of(a), CitadelTickRateGate.of(a));
        assertNotSame(CitadelTickRateGate.of(a), CitadelTickRateGate.of(b));
    }
}
