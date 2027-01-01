package dev.acemagex.wicket.picture;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class NightTest {

    private static final double[][] SIZES = {{1280, 720}, {640, 480}, {854, 480}, {1920, 1080}, {3440, 1440}, {720, 1280}, {320, 240}, {0, 0}};

    /** Counts what is drawn, and looks at each patch. */
    private static final class Counter implements Brush {
        int goes, patches;
        Sheet sheet;
        double castleLeft, castleRight, castleTop, dot;

        @Override
        public void take(final Sheet next) {
            sheet = next;
            goes++;
        }

        @Override
        public void patch(final double left, final double top, final double right, final double bottom, final double u0, final double v0, final double u1, final double v1, final int topLeft, final int topRight, final int bottomLeft, final int bottomRight) {
            assertTrue(sheet != null, "a patch from no sheet");
            for (final double n : new double[] {left, top, right, bottom, u0, v0, u1, v1}) assertTrue(Double.isFinite(n));
            // a picture without a size, as of a window that is put away, has patches without one
            assertTrue(left <= right && top <= bottom, left + " to " + right + ", " + top + " to " + bottom);
            patches++;
            if (sheet == Sheet.CASTLE && u0 == 0 && v0 == 0) {
                castleLeft = left;
                castleRight = right;
                castleTop = top;
                dot = (right - left) / Painting.CASTLE_WIDE;
            }
        }
    }

    private static Counter count(final double[] size, final double shown, final double time) {
        final Counter c = new Counter();
        new Night(c).draw(size[0], size[1], shown, time);
        return c;
    }

    @Test
    void isCheapAtEverySize() {
        for (final double[] size : SIZES) {
            for (final double shown : new double[] {0, 0.3, 0.7, 1}) {
                final Counter c = count(size, shown, 12345.6);
                assertTrue(c.goes <= 20, c.goes + " goes");
                assertTrue(c.patches <= 700, c.patches + " patches at " + size[0] + "x" + size[1]);
            }
        }
    }

    @Test
    void theWholeCastleIsInTheMiddle() {
        for (final double[] size : SIZES) {
            if (size[1] < 400) continue;
            final Counter c = count(size, 0.5, 1);
            assertEquals(Math.rint(c.dot), c.dot, "its pixels are whole");
            assertEquals(size[0] / 2, (c.castleLeft + c.castleRight) / 2, c.dot);
            assertTrue(c.castleLeft >= 0 && c.castleTop >= 0, "it leaves the picture at " + size[0] + "x" + size[1] + ": " + c.castleLeft + ", " + c.castleTop);
        }
    }

    /** The real island is 128 blocks wide, one for two pixels of its painting. The gate stands 170 blocks before the eye, and the water 4 below it. */
    @Test
    void theRealCastleStandsWhereThePaintedOneDoes() {
        for (final double[] size : SIZES) {
            if (size[1] == 0) continue;
            final Counter c = count(size, 1, 1);
            // from the middle of the picture downwards, in its pixels
            final double far = size[1] / 2 / Math.tan(Math.toRadians(Night.field(size[0], size[1]) / 2)), water = far * Math.tan(Math.atan(4.0 / 170) - Math.toRadians(Night.pitch(size[0], size[1])));
            assertEquals(size[1] * Night.SHORE, size[1] / 2 + water, 0.01, "the water's edge at " + size[0] + "x" + size[1]);
            assertEquals(c.castleRight - c.castleLeft, far * 128 / 170, 0.01, "its width at " + size[0] + "x" + size[1]);
        }
    }

    @Test
    void theMenusShareIsCheapToo() {
        final Counter c = new Counter();
        final Night night = new Night(c);
        night.veil(1280, 720, 5, 0.5);
        for (int i = 0; i < 5; i++) night.window(300, 200, 2, i / 4.0, 5);
        night.haze(1280, 720, 5, 0.5);
        assertTrue(c.goes <= 20 && c.patches <= 60, c.goes + " goes, " + c.patches + " patches");
    }

    @Test
    void everyWindowIsBrighterWithItsLight() {
        final int[] sheet = Painting.castle();
        assertArrayEquals(sheet, Painting.castle(), "it looks the same at every start");
        for (final Lights.Window w : Lights.ORDER) {
            final int x = (int) w.midX(), y = (int) w.midY();
            double dark = 0, lit = 0;
            for (int at = w.y() * Painting.WIDE; at < (w.y() + w.high()) * Painting.WIDE; at += Painting.WIDE) {
                for (int i = w.x(); i < w.x() + w.wide(); i++) {
                    dark += sheet[at + i] >> 8 & 255;
                    lit += sheet[at + Painting.CASTLE_WIDE + i] >> 8 & 255;
                }
            }
            assertEquals(255, sheet[y * Painting.WIDE + x] >>> 24, w + " hangs in the air");
            assertTrue(lit > 2.5 * dark, w + ": " + dark + " dark, " + lit + " lit");
        }
    }

    @Test
    void theMistHasNoSeam() {
        final int[] mist = Painting.mist();
        double seam = 0, inside = 0;
        for (int y = 0; y < Painting.MIST_HIGH; y++) {
            final int row = y * Painting.MIST_WIDE;
            seam = Math.max(seam, Math.abs((mist[row] >>> 24) - (mist[row + Painting.MIST_WIDE - 1] >>> 24)));
            for (int x = 1; x < Painting.MIST_WIDE; x++) inside = Math.max(inside, Math.abs((mist[row + x] >>> 24) - (mist[row + x - 1] >>> 24)));
        }
        for (int x = 0; x < Painting.MIST_WIDE; x++) seam = Math.max(seam, Math.abs((mist[x] >>> 24) - (mist[(Painting.MIST_HIGH - 1) * Painting.MIST_WIDE + x] >>> 24)) / 2.0);
        assertTrue(seam <= inside * 1.2, "a step of " + seam + " at the seam, " + inside + " elsewhere");
    }
}
