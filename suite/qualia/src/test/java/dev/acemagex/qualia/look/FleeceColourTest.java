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
        final FleeceColour hardly = new FleeceColour(0.0001F, 0, 0);
        for (int r = 0; r < 256; r += 15) for (int g = 0; g < 256; g += 15) for (int b = 0; b < 256; b += 15) {
            final int c = 0xFF000000 | r << 16 | g << 8 | b;
            assertEquals(c, FleeceColour.SAME.shift(c));
            assertEquals(Integer.toHexString(c), Integer.toHexString(hardly.shift(c)));
        }
    }

    @Test
    void lighterIsTheSameStepOnEveryDye() {
        for (final DyeColor dye : DyeColor.values()) {
            final int was = wool(dye);
            assertEquals(0.06, light(new FleeceColour(6, 0, 0).shift(was)) - light(was), 0.006, dye + " lighter");
            assertEquals(-0.06, light(new FleeceColour(-6, 0, 0).shift(was)) - light(was), 0.006, dye + " darker");
        }
    }

    @Test
    void lighterAndRicherKeepWhiteWoolWithoutAHue() {
        for (int by = -20; by <= 20; by += 4) assertTrue(grey(new FleeceColour(by, by, 0).shift(wool(DyeColor.WHITE))), by + "");
    }

    @Test
    void richerLeavesTheLightAlone() {
        for (final DyeColor dye : DyeColor.values()) {
            final int was = wool(dye), is = new FleeceColour(0, -50, 0).shift(was);
            assertEquals(colourful(was) / 2, colourful(is), 0.006, dye + "");
            assertEquals(light(was), light(is), 0.006, dye + "");
            assertTrue(grey(new FleeceColour(0, -100, 0).shift(was)), dye + "");
        }
        final int blue = wool(DyeColor.BLUE);
        assertEquals(colourful(blue) * 1.1, colourful(new FleeceColour(0, 10, 0).shift(blue)), 0.006);
    }

    @Test
    void warmerTurnsWhiteToCreamAndLeavesBlackBlack() {
        final int white = new FleeceColour(0, 0, 10).shift(wool(DyeColor.WHITE)), cold = new FleeceColour(0, 0, -10).shift(wool(DyeColor.WHITE));
        assertTrue((white >> 16 & 255) > (white >> 8 & 255) && (white >> 8 & 255) > (white & 255), Integer.toHexString(white));
        assertTrue((cold >> 16 & 255) < (cold >> 8 & 255) && (cold >> 8 & 255) < (cold & 255), Integer.toHexString(cold));
        final int was = wool(DyeColor.BLACK), black = new FleeceColour(0, 0, 10).shift(was);
        for (int s = 0; s < 24; s += 8) assertEquals(was >> s & 255, black >> s & 255, 4, Integer.toHexString(black));
    }

    @Test
    void theEndsAreWhiteAndBlackAndTheAlphaStays() {
        for (final DyeColor dye : DyeColor.values()) {
            final int faint = wool(dye) & 0xFFFFFF | 0x40000000;
            assertEquals(0x40000000, new FleeceColour(-100, -100, 0).shift(faint), dye + "");
            assertEquals(0x40FFFFFF, new FleeceColour(100, -100, 0).shift(faint), dye + "");
        }
    }
}
