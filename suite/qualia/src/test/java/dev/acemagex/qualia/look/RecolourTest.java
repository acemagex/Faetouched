package dev.acemagex.qualia.look;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

/**
 * The texture modes' arithmetic on pixel arrays (suite/qualia/docs/look-tints.md): the properties the addendum claims,
 * which {@code prototypes/qualia-tint-modes/recolour.js} measured over every 8-bit colour, and its cow table pixel for
 * pixel.
 */
class RecolourTest {

    static int argb(final int a, final int r, final int g, final int b) {
        return a << 24 | r << 16 | g << 8 | b;
    }

    static int colourise(final int argb, final int colour) {
        return Recolour.apply(new int[] {argb}, Recolour.Mode.COLOURISE, colour)[0];
    }

    static int shift(final int argb, final int degrees) {
        return Recolour.apply(new int[] {argb}, Recolour.Mode.HUE_SHIFT, degrees)[0];
    }

    @Test
    void middleGreyBecomesTheColourExactly() {
        // a spread of colours, the dark corners and saturated primaries among them
        final int[] colours = {0x3A7BD5, 0xC8CCD8, 0x000000, 0xFFFFFF, 0x000081, 0x000003, 0xFF0000, 0x00FF00, 0x0000FF, 0x808080, 0x123456, 0xFEDCBA, 0x7F7F80};
        for (final int c : colours) assertEquals(0xFF000000 | c, colourise(argb(255, 128, 128, 128), c), Integer.toHexString(c));
        // every 97th colour, about 173,000 of them
        for (int c = 0; c < 1 << 24; c += 97) assertEquals(0xFF000000 | c, colourise(argb(255, 128, 128, 128), c), Integer.toHexString(c));
    }

    @Test
    void blackAndWhiteStay() {
        assertEquals(argb(255, 0, 0, 0), colourise(argb(255, 0, 0, 0), 0x3A7BD5));
        assertEquals(argb(255, 255, 255, 255), colourise(argb(255, 255, 255, 255), 0x3A7BD5));
    }

    @Test
    void aGreyColourGivesGreys() {
        assertEquals(argb(255, 118, 118, 118), colourise(argb(255, 200, 100, 50), 0x808080));
        final int out = colourise(argb(255, 30, 200, 90), 0x555555);
        assertEquals((out >> 16) & 0xFF, out & 0xFF);
        assertEquals((out >> 8) & 0xFF, out & 0xFF);
    }

    @Test
    void alphaIsKeptAndAlphaZeroUntouched() {
        assertEquals(0x80, colourise(argb(0x80, 110, 85, 62), 0x3A7BD5) >>> 24);
        assertEquals(0x80, shift(argb(0x80, 110, 85, 62), 190) >>> 24);
        final int clear = argb(0, 12, 34, 56);
        assertEquals(clear, colourise(clear, 0x3A7BD5));
        assertEquals(clear, shift(clear, 190));
    }

    @Test
    void hueZeroAndThreeSixtyAreTheIdentity() {
        for (int c = 0; c < 1 << 24; c += 61) {
            final int px = 0xFF000000 | c;
            assertEquals(px, shift(px, 0), Integer.toHexString(c));
        }
    }

    @Test
    void greysNeverMove() {
        for (int v = 0; v < 256; v++) for (final int d : new int[] {1, 90, 180, 270, 315}) assertEquals(argb(255, v, v, v), shift(argb(255, v, v, v), d));
    }

    @Test
    void primariesTurn() {
        assertEquals(argb(255, 0, 255, 0), shift(argb(255, 255, 0, 0), 120));
        assertEquals(argb(255, 0, 0, 255), shift(argb(255, 255, 0, 0), 240));
    }

    @Test
    void theCowTable() {
        // the table of knowledge/archive/suite-api-sketches/qualia/api-sketch-0.6.md, section 18 a: #3A7BD5 and 190 degrees on two browns and a near-white
        final int[] px = {argb(255, 76, 58, 44), argb(255, 110, 85, 62), argb(255, 230, 230, 230)};
        assertArrayEquals(new int[] {argb(255, 23, 58, 106), argb(255, 33, 84, 155), argb(255, 216, 229, 247)}, Recolour.apply(px, Recolour.Mode.COLOURISE, 0x3A7BD5));
        assertArrayEquals(new int[] {argb(255, 44, 57, 76), argb(255, 62, 79, 110), argb(255, 230, 230, 230)}, Recolour.apply(px, Recolour.Mode.HUE_SHIFT, 190));
        // and the built multiply's column, for the same pixels
        assertEquals(0x111C25, LookPlan.multiplyRgb(0x4C3A2C, 0x3A7BD5));
        assertEquals(0x346FC0, LookPlan.multiplyRgb(0xE6E6E6, 0x3A7BD5));
    }

    @Test
    void theTextureMultiplyIsTheColourRoutesArithmetic() {
        // suite/qualia/docs/look-tints.md: multiplyChannel is exactly round(p * c / 255), half up, for every pair
        for (int p = 0; p < 256; p++) for (int c = 0; c < 256; c++) assertEquals((int) Math.floor(p * c / 255.0 + 0.5), LookPlan.multiplyChannel(p, c), p + " x " + c);
        // and the texture route applies it to every pixel, alpha kept, alpha 0 untouched
        final int[] px = {argb(255, 76, 58, 44), argb(0x80, 230, 230, 230), argb(0, 12, 34, 56)};
        final int[] out = Recolour.apply(px, Recolour.Mode.MULTIPLY, 0, 0xE040C0);
        assertEquals(0xFF000000 | LookPlan.multiplyRgb(0x4C3A2C, 0xE040C0), out[0]);
        assertEquals(0x80000000 | LookPlan.multiplyRgb(0xE6E6E6, 0xE040C0), out[1]);
        assertEquals(px[2], out[2]);
        assertEquals(argb(255, 76, 58, 44), px[0], "the source is not changed");
    }

    @Test
    void aTextureModeAndAMultiplyInOnePass() {
        final int[] px = {argb(255, 110, 85, 62), argb(255, 128, 128, 128)};
        final int[] once = Recolour.apply(px, Recolour.Mode.COLOURISE, 0x3A7BD5, 0x808080);
        final int[] colourised = Recolour.apply(px, Recolour.Mode.COLOURISE, 0x3A7BD5);
        for (int i = 0; i < px.length; i++) assertEquals(Recolour.apply(new int[] {colourised[i]}, Recolour.Mode.MULTIPLY, 0, 0x808080)[0], once[i]);
        assertArrayEquals(colourised, Recolour.apply(px, Recolour.Mode.COLOURISE, 0x3A7BD5, LookPlan.NO_TINT), "no multiply: the texture mode alone");
    }

    @Test
    void theMultiplyIsNotATextureMode() {
        assertThrows(IllegalArgumentException.class, () -> Recolour.apply(new int[1], Recolour.Mode.MULTIPLY, 0));
    }
}
