package dev.acemagex.qualia.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.item.DyeColor;
import org.junit.jupiter.api.Test;

/** One colour of wool shifted, for each of the sixteen dyes as the game gives them to its sheep. */
class FleeceColourTest {

    /** As {@code Sheep.createSheepColor} makes it: white by itself, every other dye at three quarters. */
    private static int wool(final DyeColor dye) {
        if (dye == DyeColor.WHITE) return 0xFFE6E6E6;
        final int c = dye.getTextureDiffuseColor();
        return 0xFF000000 | (int) ((c >> 16 & 255) * 0.75F) << 16 | (int) ((c >> 8 & 255) * 0.75F) << 8 | (int) ((c & 255) * 0.75F);
    }

    private static double light(final int argb) {
        return FleeceColour.lab(argb)[0];
    }

    private static double colourful(final int argb) {
        final double[] c = FleeceColour.lab(argb);
        return Math.hypot(c[1], c[2]);
    }

    private static boolean grey(final int argb) {
        return (argb >> 16 & 255) == (argb & 255) && (argb >> 8 & 255) == (argb & 255);
    }

    @Test
    void nothingAskedChangesNoColour() {
        // the way there and back again loses nothing either: a shift too small to see
        final FleeceColour hardly = new FleeceColour(0, 0.0001F, 0, 0);
        for (int r = 0; r < 256; r += 15) for (int g = 0; g < 256; g += 15) for (int b = 0; b < 256; b += 15) {
            final int c = 0xFF000000 | r << 16 | g << 8 | b;
            assertEquals(c, FleeceColour.SAME.shift(c));
            assertEquals(Integer.toHexString(c), Integer.toHexString(hardly.shift(c)));
        }
    }

    /** How far a shift goes, as the eye sees it. */
    private static double step(final int was, final int is) {
        final double[] c = FleeceColour.lab(was), d = FleeceColour.lab(is);
        return Math.sqrt(Math.pow(c[0] - d[0], 2) + Math.pow(c[1] - d[1], 2) + Math.pow(c[2] - d[2], 2));
    }

    @Test
    void palerFadesEveryDyeByTheSameStep() {
        for (final DyeColor dye : DyeColor.values()) {
            final int was = wool(dye), is = new FleeceColour(8, 0, 0, 0).shift(was);
            assertEquals(0.08, step(was, is), 0.004, dye + "");
            // white is lighter than the dull grey, every other dye darker
            if (dye == DyeColor.WHITE) continue;
            assertTrue(light(is) > light(was) + 0.04, dye + " is lighter");
            if (colourful(was) > 0.05) assertTrue(colourful(is) < colourful(was) - 0.003, dye + " is duller");
        }
    }

    @Test
    void deeperShowsOnEveryDye() {
        for (final DyeColor dye : DyeColor.values()) {
            final int was = wool(dye), is = new FleeceColour(-6, 0, 0, 0).shift(was);
            // a screen has little more yellow to give than the dye has already
            assertTrue(step(was, is) > (dye == DyeColor.YELLOW ? 0.028 : 0.043) && step(was, is) < 0.064, dye + ": " + step(was, is));
            if (dye == DyeColor.WHITE) continue;
            assertTrue(light(is) < light(was) - 0.03, dye + " is darker");
            // for how light it is: dark colours have less room on a screen
            if (colourful(was) > 0.05) assertTrue(colourful(is) / light(is) > colourful(was) / light(was) + 0.005, dye + " is fuller");
        }
    }

    /** Yellow and orange have no blue to give: cut off there, they came out amber and red. */
    @Test
    void deeperAndRicherKeepTheHueOfEveryDye() {
        for (final DyeColor dye : DyeColor.values()) for (final FleeceColour by : new FleeceColour[] {new FleeceColour(-6, 0, 0, 0), new FleeceColour(0, 0, 30, 0)}) {
            final int was = wool(dye);
            if (colourful(was) < 0.05) continue;
            final double[] c = FleeceColour.lab(was), d = FleeceColour.lab(by.shift(was));
            final double turned = Math.toDegrees(Math.atan2(c[1] * d[2] - c[2] * d[1], c[1] * d[1] + c[2] * d[2]));
            assertEquals(0, turned, 3, dye + ", " + by);
        }
    }

    @Test
    void whiteWoolTurnsCreamAndBackToACleanWhite() {
        final int white = wool(DyeColor.WHITE), worn = new FleeceColour(8, 0, 0, 0).shift(white), clean = new FleeceColour(-6, 0, 0, 0).shift(white);
        assertTrue((worn >> 16 & 255) > (worn >> 8 & 255) && (worn >> 8 & 255) > (worn & 255), Integer.toHexString(worn));
        assertTrue(light(worn) < light(white) - 0.05);
        assertTrue(grey(clean) && light(clean) > light(white) + 0.05, Integer.toHexString(clean));
    }

    /** The colour of a sheep named jeb_ goes from each dye to the next, past the dull grey itself. */
    @Test
    void aRainbowNeverJumps() {
        final DyeColor[] all = DyeColor.values();
        for (final float by : new float[] {8, -6}) for (int i = 0; i < all.length; i++) {
            final int from = wool(all[i]), to = wool(all[(i + 1) % all.length]);
            int was = 0;
            for (int at = 0; at <= 200; at++) {
                int c = 0xFF000000;
                for (int s = 0; s < 24; s += 8) c |= (int) ((from >> s & 255) + ((to >> s & 255) - (from >> s & 255)) * at / 200.0) << s;
                final int is = new FleeceColour(by, 0, 0, 0).shift(c);
                if (at > 0) assertTrue(step(was, is) < 0.02, by + ", " + all[i] + " " + at + ": " + Integer.toHexString(was) + " to " + Integer.toHexString(is));
                was = is;
            }
        }
    }

    @Test
    void paleAtTheMostIsTheDullGreyForEveryDye() {
        final int grey = new FleeceColour(100, 0, 0, 0).shift(wool(DyeColor.RED));
        assertEquals(0.8, light(grey), 0.004);
        for (final DyeColor dye : DyeColor.values()) assertEquals(Integer.toHexString(grey), Integer.toHexString(new FleeceColour(100, 0, 0, 0).shift(wool(dye))), dye + "");
        // the others start from what paler made of it
        assertEquals(new FleeceColour(0, 5, 0, 0).shift(grey), new FleeceColour(100, 5, 0, 0).shift(wool(DyeColor.BLUE)));
    }

    @Test
    void lighterIsTheSameStepOnEveryDye() {
        for (final DyeColor dye : DyeColor.values()) {
            final int was = wool(dye);
            assertEquals(0.06, light(new FleeceColour(0, 6, 0, 0).shift(was)) - light(was), 0.006, dye + " lighter");
            assertEquals(-0.06, light(new FleeceColour(0, -6, 0, 0).shift(was)) - light(was), 0.006, dye + " darker");
        }
    }

    @Test
    void lighterAndRicherKeepWhiteWoolWithoutAHue() {
        for (int by = -20; by <= 20; by += 4) assertTrue(grey(new FleeceColour(0, by, by, 0).shift(wool(DyeColor.WHITE))), by + "");
    }

    @Test
    void richerLeavesTheLightAlone() {
        for (final DyeColor dye : DyeColor.values()) {
            final int was = wool(dye), is = new FleeceColour(0, 0, -50, 0).shift(was);
            assertEquals(colourful(was) / 2, colourful(is), 0.006, dye + "");
            assertEquals(light(was), light(is), 0.006, dye + "");
            assertTrue(grey(new FleeceColour(0, 0, -100, 0).shift(was)), dye + "");
        }
        final int blue = wool(DyeColor.BLUE);
        assertEquals(colourful(blue) * 1.1, colourful(new FleeceColour(0, 0, 10, 0).shift(blue)), 0.006);
    }

    @Test
    void warmerTurnsWhiteToCreamAndLeavesBlackBlack() {
        final int white = new FleeceColour(0, 0, 0, 10).shift(wool(DyeColor.WHITE)), cold = new FleeceColour(0, 0, 0, -10).shift(wool(DyeColor.WHITE));
        assertTrue((white >> 16 & 255) > (white >> 8 & 255) && (white >> 8 & 255) > (white & 255), Integer.toHexString(white));
        assertTrue((cold >> 16 & 255) < (cold >> 8 & 255) && (cold >> 8 & 255) < (cold & 255), Integer.toHexString(cold));
        final int was = wool(DyeColor.BLACK), black = new FleeceColour(0, 0, 0, 10).shift(was);
        for (int s = 0; s < 24; s += 8) assertEquals(was >> s & 255, black >> s & 255, 4, Integer.toHexString(black));
    }

    @Test
    void theEndsAreWhiteAndBlackAndTheAlphaStays() {
        for (final DyeColor dye : DyeColor.values()) {
            final int faint = wool(dye) & 0xFFFFFF | 0x40000000;
            assertEquals(0x40000000, new FleeceColour(0, -100, -100, 0).shift(faint), dye + "");
            assertEquals(0x40FFFFFF, new FleeceColour(0, 100, -100, 0).shift(faint), dye + "");
        }
    }
}
