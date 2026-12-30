package dev.acemagex.heddle.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class BodySizeTest {

    @Test
    void aFactorIsAsGivenAtASixteenthAndGoneAtOne() {
        assertEquals(0.25, BodySize.factor(0.25, 1 / 16.0), 1e-12);
        // half as many halvings: the square root
        assertEquals(0.5, BodySize.factor(0.25, 0.25), 1e-12);
        assertEquals(1, BodySize.factor(0.25, 1));
        // in true proportion a factor is the size itself
        for (final double s : new double[] {1 / 16.0, 0.1, 0.5, 0.9}) assertEquals(s, BodySize.factor(1 / 16.0, s), 1e-12);
    }

    @Test
    void aBodyOfNormalSizeOrLargerKeepsItsNumbers() {
        for (final double s : new double[] {1, 1.5, 16, 0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertEquals(1, BodySize.factor(0.25, s));
            assertEquals(1, BodySize.length(s));
        }
        assertEquals(0.5, BodySize.length(0.5));
    }

    @Test
    void aFactorOfNothingIsRefused() {
        for (final double f : new double[] {0, -1, Double.NaN, Double.POSITIVE_INFINITY}) assertThrows(IllegalArgumentException.class, () -> BodySize.factor(f, 0.5));
    }
}
