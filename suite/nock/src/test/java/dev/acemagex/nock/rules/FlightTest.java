package dev.acemagex.nock.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

class FlightTest {

    private static final Flight PLAIN = new Flight(2, 1, 1, 0.9);

    @Test
    void aSheafIsGradedByWhatWasLeftOff() {
        assertEquals(Flight.TRUE, Flight.grade(1));
        assertEquals(1, Flight.grade(1 - 1 / 9.0));
        assertEquals(1, Flight.grade(1 - 2 / 9.0));
        assertEquals(Flight.CROOKED, Flight.grade(1 - 3 / 9.0));
        assertEquals(Flight.CROOKED, Flight.grade(0));
    }

    @Test
    void aCrookedArrowStraysAndNothingElse() {
        assertEquals(PLAIN, PLAIN.made(Flight.TRUE));
        double before = PLAIN.spread();
        for (int grade = 1; grade <= Flight.CROOKED; grade++) {
            final Flight f = PLAIN.made(grade);
            assertTrue(f.spread() > before, grade + ": " + f);
            assertEquals(new Flight(PLAIN.damage(), PLAIN.speed(), f.spread(), PLAIN.lasts()), f);
            before = f.spread();
        }
    }

    @Test
    void asManyLastAsTheWoodSays() {
        final Random chance = new Random(3);
        for (final double lasts : new double[] {0, 0.3, 0.9, 1}) {
            final Flight f = new Flight(2, 1, 1, lasts);
            int broken = 0;
            for (int k = 0; k < 20000; k++) if (f.breaks(chance.nextLong())) broken++;
            assertEquals(1 - lasts, broken / 20000.0, 0.02, "lasts " + lasts);
        }
        assertEquals(PLAIN.breaks(-12345L), PLAIN.breaks(-12345L), "decided once for each arrow");
    }
}
