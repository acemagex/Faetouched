package net.faetouched.fixes.fix.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FlightAllowanceTest {

    private static final double PATIENCE = 100;
    private static final double SPARE = 1.1;

    /** How many of so many steps are let through, one every {@code every} milliseconds. */
    private static int let(FlightAllowance allowance, double share, int steps, long from, long every, double tick) {
        int let = 0;
        for (int i = 0; i < steps; i++) if (allowance.takes(share, from + i * every, tick, PATIENCE, SPARE)) let++;
        return let;
    }

    @Test
    void atTheLimitOneFliesForever() {
        assertEquals(20_000, let(new FlightAllowance(), 1, 20_000, 0, 50, 50));
    }

    /** Twice as fast: once what there is at first is gone, the steps that are let through make up 1.1 times the limit. */
    @Test
    void whoOutfliesItMakesNoMoreWay() {
        final int steps = 20_000;
        final double way = 2.0 * let(new FlightAllowance(), 2, steps, 0, 50, 50);
        assertEquals(PATIENCE + SPARE * steps, way, 5);
    }

    /** Four seconds of steps at once, after the connection hung; and a hundred at once that nobody has flown. */
    @Test
    void aConnectionThatHungIsForgiven() {
        final FlightAllowance allowance = new FlightAllowance();
        assertEquals(400, let(allowance, 1, 400, 0, 50, 50));
        assertEquals(80, let(allowance, 1, 80, 24_000, 0, 50));
        assertTrue(let(allowance, 1, 100, 24_001, 0, 50) < 30, "and no more than that");
    }

    /** With the game slowed to a quarter, a tick takes four times as long, and four times the steps are too many. */
    @Test
    void itGoesByTheGamesOwnTicks() {
        assertEquals(1000, let(new FlightAllowance(), 1, 1000, 0, 200, 200));
        assertTrue(let(new FlightAllowance(), 1, 1000, 0, 50, 200) < 400);
    }

    @Test
    void aStepThatIsRefusedTakesNothing() {
        final FlightAllowance allowance = new FlightAllowance();
        assertFalse(allowance.takes(101, 0, 50, PATIENCE, SPARE));
        assertTrue(allowance.takes(100, 0, 50, PATIENCE, SPARE));
    }
}
