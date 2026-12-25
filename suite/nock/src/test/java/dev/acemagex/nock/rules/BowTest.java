package dev.acemagex.nock.rules;

import static dev.acemagex.nock.rules.Wood.F;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.nock.rules.Bow.Scraped;
import dev.acemagex.nock.rules.Bow.Stroke;
import java.util.Random;
import org.junit.jupiter.api.Test;

class BowTest {

    @Test
    void theStringNeverStaysDeeperThanTheLimbsBear() {
        final Random random = new Random(5);
        int slipped = 0;
        for (int run = 0; run < 500; run++) {
            Bow b = new Bow(Wood.even(1), F.notches(), 0);
            for (int k = 0; k < 30; k++) {
                final Scraped s = b.scraped(random.nextInt(Limbs.PARTS), F);
                assertEquals(s.stroke() == Stroke.SLIPPED, s.bow().notch() < b.notch());
                assertTrue(s.bow().notch() == 0 || s.bow().draw(F) <= s.bow().limbs().limit(F));
                if (s.stroke() == Stroke.SLIPPED) slipped++;
                b = s.bow();
            }
        }
        assertTrue(slipped > 500, "it slips: " + slipped);
    }

    @Test
    void aStrokeThatTakesNothingCountsAsNone() {
        final Bow b = new Bow(Wood.even(F.thinnest()), 2, 7);
        assertEquals(new Scraped(b, Stroke.THIN), b.scraped(0, F));
    }

    @Test
    void evenLimbsAreTilleredAndTrueAndUnevenOnesNeither() {
        final Bow even = new Bow(Wood.even(0.8), 0, 0);
        assertTrue(even.tillered(F));
        assertEquals(1, even.trueness(F), 1e-9);
        final Bow uneven = new Bow(Wood.with(1, 3, 2.2), 0, 0);
        assertFalse(uneven.tillered(F));
        assertTrue(uneven.trueness(F) < 0.2);
    }

    @Test
    void liftingItOffOnlyTakesTheStringOff() {
        final Bow b = new Bow(Wood.even(1), 3, 9);
        assertEquals(new Bow(Wood.even(1), 0, 9), b.slack());
    }
}
