package dev.acemagex.nock.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import org.junit.jupiter.api.Test;

/** The word for a bow agrees with how it shoots. */
class GradeTest {

    @Test
    void theWordFollowsTheFigure() {
        assertEquals(Grade.TRUE, Grade.of(1));
        assertEquals(Grade.TRUE, Grade.of(0.9));
        assertEquals(Grade.NEARLY, Grade.of(0.89));
        assertEquals(Grade.NEARLY, Grade.of(0.66));
        assertEquals(Grade.CROOKED, Grade.of(0.64));
        assertEquals(Grade.CROOKED, Grade.of(0));
    }

    /** The figure beside the word never belongs to a better one. */
    @Test
    void theFigureAgreesWithTheWord() {
        for (int k = 0; k <= 1000; k++) {
            final double trueness = k / 1000.0;
            final String read = Grade.percent(trueness);
            assertEquals(Grade.of(trueness), Grade.of(Integer.parseInt(read.substring(0, read.length() - 1)) / 100.0), trueness + " reads " + read);
        }
        assertEquals("89%", Grade.percent(0.896));
        assertEquals("100%", Grade.percent(1));
        // a share that no double holds exactly is not a whole percent less
        assertEquals("115%", Grade.percent(1.15));
        assertEquals("29%", Grade.percent(0.29));
    }

    /** Whatever is called true strays as little as any bow can, and a better word never strays further. */
    @Test
    void aBetterWordNeverStraysFurther() {
        double before = 9;
        Grade grade = Grade.CROOKED;
        for (int k = 0; k <= 100; k++) {
            final double trueness = k / 100.0;
            final double spread = new Shot(1, trueness).spread();
            assertTrue(spread <= before);
            assertTrue(Grade.of(trueness).compareTo(grade) <= 0);
            if (Grade.of(trueness) == Grade.TRUE) assertEquals(new Shot(1, 1).spread(), spread, 1e-9);
            before = spread;
            grade = Grade.of(trueness);
        }
        assertEquals(Grade.TRUE, Grade.of(new Bow(new Limbs(Collections.nCopies(Limbs.PARTS, 1.0)), 0, 0).trueness(Figures.PLACEHOLDER)));
    }
}
