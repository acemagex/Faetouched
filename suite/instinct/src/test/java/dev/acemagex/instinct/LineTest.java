package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.way.Line;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

/** A straight way walked in thought, over made-up land: its height for each x, and a roof. */
class LineTest {
    private static final Line.Steep STAIRS = new Line.Steep(6, 8, 2, 12);

    /** Land along x under a body two wide and five high; a height of NaN is a hole. */
    private static Line.Land land(final DoubleUnaryOperator top, final DoubleUnaryOperator roof) {
        return new Line.Land() {
            private double most(final double x) {
                double best = Double.NaN;
                for (double i = x - 0.95; i <= x + 0.951; i += 0.19) {
                    final double t = top.applyAsDouble(i);
                    if (!Double.isNaN(t) && !(t <= best)) best = t;
                }
                return best;
            }

            @Override
            public double ground(final double x, final double y, final double z, final double up, final double down) {
                double best = Double.NaN;
                for (double i = x - 0.95; i <= x + 0.951; i += 0.19) {
                    final double t = top.applyAsDouble(i);
                    if (t <= y + up + 0.01 && t >= y - down - 0.01 && !(t <= best)) best = t;
                }
                return best;
            }

            @Override
            public boolean room(final double x, final double y, final double z) {
                for (double i = x - 0.95; i <= x + 0.951; i += 0.19) if (roof.applyAsDouble(i) < y + 5) return false;
                return !(most(x) > y + 0.01);
            }
        };
    }

    private static Line.Seen look(final DoubleUnaryOperator top, final DoubleUnaryOperator roof, final double most) {
        return Line.look(land(top, roof), 0, 0, 0, 1, 0, most, 1, 1, STAIRS);
    }

    private static final DoubleUnaryOperator SKY = x -> 999;

    @Test
    void openGroundIsClearToTheEnd() {
        final Line.Seen s = look(x -> 0, SKY, 20.5);
        assertEquals(20.5, s.far(), 1e-9);
        assertEquals(999, s.steep());
        assertEquals(0, s.climb());
    }

    @Test
    void aWallAGapAndALowRoofCutIt() {
        assertEquals(8, look(x -> x >= 9 ? 2 : 0, SKY, 20).far());
        assertEquals(0, look(x -> x >= 1 && x < 6 ? Double.NaN : 0, SKY, 20).far() > 5 ? 1 : 0); // it goes no further than its box still stands
        assertTrue(look(x -> x >= 9 && x < 15 ? Double.NaN : 0, SKY, 20).far() < 10);
        assertEquals(8, look(x -> 0, x -> x >= 9 && x < 10 ? 4 : 999, 20).far());
    }

    @Test
    void aStepIsTakenUpAndDownAndAHigherOneIsNot() {
        final Line.Seen up = look(x -> x >= 5 ? 1 : 0, SKY, 20);
        assertEquals(20, up.far());
        assertEquals(1, up.y());
        assertEquals(-1, look(x -> x >= 5 ? -1 : 0, SKY, 20).y());
        assertTrue(look(x -> x >= 5 ? 1.5 : 0, SKY, 20).far() < 5);
        assertTrue(look(x -> x >= 5 ? -1.5 : 0, SKY, 20).far() < 7);
        // a roof just over it leaves no room to be lifted by the step
        assertTrue(look(x -> x >= 5 ? 1 : 0, x -> x < 5 ? 5.5 : 999, 20).far() < 5);
        // nor may it be low only over where it is lifted, though there is room where it goes
        assertEquals(4, look(x -> x >= 5 ? 1 : 0, x -> x < 4 ? 5.5 : 999, 20).far());
    }

    @Test
    void stairsAreSteepFromWhereTheyBegin() {
        final Line.Seen up = look(x -> Math.max(0, Math.min(12, Math.floor(x - 9))), SKY, 30);
        assertEquals(30, up.far());
        assertEquals(12, up.y());
        assertTrue(up.steep() >= 5 && up.steep() <= 9, "steep from " + up.steep());
        assertEquals(0, up.climb(), 1.01);
        final Line.Seen on = look(x -> Math.max(0, Math.min(12, Math.floor(x))), SKY, 30);
        assertEquals(0, on.steep());
        assertTrue(on.climb() >= 7);
        // the last two steps of a flight are not steep any more
        assertEquals(999, look(x -> Math.max(0, Math.min(2, Math.floor(x))), SKY, 30).steep());
        assertEquals(999, Line.look(land(x -> Math.max(0, Math.floor(x)), SKY), 0, 0, 0, 1, 0, 20, 1, 1, Line.Steep.NEVER).steep());
    }
}
