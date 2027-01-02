package dev.acemagex.qualia.look;

/**
 * How a fleece entry shifts the one colour of a sheep's wool (0.13.1, {@code colourise}): each part from -100 to 100, and 0
 * leaves it as it is. The game multiplies the wool's texture by that colour, so the fleece changes as a whole.
 *
 * <p>Worked in OKLab, where equal steps look equal: the same number does as much to black wool as to white. Pure; any thread.
 * Internal.
 *
 * @param paler hundredths of the way from black to white, gone towards the dull, light grey that worn wool of every dye comes
 *     close to; below 0 away from it, so that the dye grows deeper and white cleaner. Done first
 * @param lighter hundredths of the way from black to white; below 0 darker
 * @param richer by how many hundredths its colourfulness grows; -100 is grey
 * @param warmer towards yellow and orange; below 0 towards blue. The darker the colour, the less it does
 */
public record FleeceColour(float paler, float lighter, float richer, float warmer) {

    /** The colour as it is. */
    public static final FleeceColour SAME = new FleeceColour(0, 0, 0, 0);
    /** The most, either way, of each part. */
    public static final float MOST = 100;

    /** Between orange and yellow. */
    private static final double WARM = Math.toRadians(75);
    /** How colourful white becomes at the most warmth. */
    private static final double WARM_A = 0.2 * Math.cos(WARM), WARM_B = 0.2 * Math.sin(WARM);
    /** The dull grey: how light, and the little warmth of dust in it. The way from it begins at the grey without the warmth, or clean white would turn blue. */
    private static final double DULL = 0.8, DUST_A = 0.03 * Math.cos(WARM), DUST_B = 0.03 * Math.sin(WARM);
    /** Nearer to the dull grey than this, a step gets smaller with the distance: a rainbow's colour passes it, and would jump to its other side. */
    private static final double NEAR = 0.1;

    private static final double[] LINEAR = new double[256];

    static {
        for (int i = 0; i < 256; i++) {
            final double v = i / 255.0;
            LINEAR[i] = v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
    }

    /** {@code argb} shifted; its alpha stays. Where a screen cannot show it so full, it is less full, at the same light and hue. */
    public int shift(final int argb) {
        final int from = paler == 0 ? argb : pale(argb);
        if (lighter == 0 && richer == 0 && warmer == 0) return from;
        final double[] c = lab(from);
        final double was = c[0], by = 1 + richer / MOST;
        return rgb(from, Math.clamp(was + lighter / MOST, 0, 1),
                c[1] * by + WARM_A * warmer / MOST * was,
                c[2] * by + WARM_B * warmer / MOST * was);
    }

    private int pale(final int argb) {
        final double[] c = lab(argb);
        final boolean towards = paler > 0;
        final double l = DULL - c[0], a = (towards ? DUST_A : 0) - c[1], b = (towards ? DUST_B : 0) - c[2];
        final double far = Math.sqrt(l * l + a * a + b * b);
        if (far < 1e-6) return argb;
        final double step = Math.abs(paler) / MOST * Math.min(1, far / NEAR);
        final double by = towards ? Math.min(1, step / far) : -step / far;
        return rgb(argb, c[0] + l * by, c[1] + a * by, c[2] + b * by);
    }

    /** How much of a colour's fullness a screen can show, from 0 to 1. Cut off at each channel's end instead, deep yellow would be amber and deep orange red. */
    private static double room(final double l, final double a, final double b) {
        if (shown(l, a, b)) return 1;
        double least = 0, most = 1;
        for (int i = 0; i < 8; i++) {
            final double half = (least + most) / 2;
            if (shown(l, a * half, b * half)) least = half;
            else most = half;
        }
        return least;
    }

    private static boolean shown(final double l, final double a, final double b) {
        for (final double v : linear(l, a, b)) if (v < -0.0005 || v > 1.0005) return false;
        return true;
    }

    /** A colour as OKLab has it: how light, how far from green to red, and from blue to yellow. */
    static double[] lab(final int rgb) {
        final double r = LINEAR[rgb >> 16 & 255], g = LINEAR[rgb >> 8 & 255], b = LINEAR[rgb & 255];
        final double x = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b);
        final double y = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b);
        final double z = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b);
        return new double[] {
            0.2104542553 * x + 0.7936177850 * y - 0.0040720468 * z,
            1.9779984951 * x - 2.4285922050 * y + 0.4505937099 * z,
            0.0259040371 * x + 0.7827717662 * y - 0.8086757660 * z};
    }

    /** The way back, with the alpha of {@code alpha}. */
    private static int rgb(final int alpha, final double l, final double a, final double b) {
        final double full = room(l, a, b);
        final double[] c = linear(l, a * full, b * full);
        return alpha & 0xFF000000 | channel(c[0]) << 16 | channel(c[1]) << 8 | channel(c[2]);
    }

    /** Red, green and blue as light; what lies outside of 0 to 1 no screen can show. */
    private static double[] linear(final double l, final double a, final double b) {
        final double x = cube(l + 0.3963377774 * a + 0.2158037573 * b);
        final double y = cube(l - 0.1055613458 * a - 0.0638541728 * b);
        final double z = cube(l - 0.0894841775 * a - 1.2914855480 * b);
        return new double[] {
            4.0767416621 * x - 3.3077115913 * y + 0.2309699292 * z,
            -1.2684380046 * x + 2.6097574011 * y - 0.3413193965 * z,
            -0.0041960863 * x - 0.7034186147 * y + 1.7076147010 * z};
    }

    private static double cube(final double v) {
        return v * v * v;
    }

    private static int channel(final double linear) {
        final double v = linear <= 0.0031308 ? linear * 12.92 : 1.055 * Math.pow(linear, 1 / 2.4) - 0.055;
        return Math.clamp(Math.round(v * 255), 0, 255);
    }
}
