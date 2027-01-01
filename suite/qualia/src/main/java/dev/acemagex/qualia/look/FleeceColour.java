package dev.acemagex.qualia.look;

/**
 * How a fleece entry shifts the one colour of a sheep's wool (0.13.1, {@code colourise}): each part from -100 to 100, and 0
 * leaves it as it is. The game multiplies the wool's texture by that colour, so the fleece changes as a whole.
 *
 * <p>Worked in OKLab, where equal steps look equal: the same number does as much to black wool as to white. Pure; any thread.
 * Internal.
 *
 * @param lighter hundredths of the way from black to white; below 0 darker
 * @param richer by how many hundredths its colourfulness grows; -100 is grey
 * @param warmer towards yellow and orange; below 0 towards blue. The darker the colour, the less it does
 */
public record FleeceColour(float lighter, float richer, float warmer) {

    /** The colour as it is. */
    public static final FleeceColour SAME = new FleeceColour(0, 0, 0);
    /** The most, either way, of each part. */
    public static final float MOST = 100;

    /** How colourful white becomes at the most warmth, and the direction of it: 75 degrees, between orange and yellow. */
    private static final double WARMTH = 0.2, WARM_A = WARMTH * Math.cos(Math.toRadians(75)), WARM_B = WARMTH * Math.sin(Math.toRadians(75));

    private static final double[] LINEAR = new double[256];

    static {
        for (int i = 0; i < 256; i++) {
            final double v = i / 255.0;
            LINEAR[i] = v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
        }
    }

    /** {@code argb} shifted; its alpha stays. What no screen can show is cut off at each channel's end. */
    public int shift(final int argb) {
        if (equals(SAME)) return argb;
        final double[] c = lab(argb);
        final double was = c[0], by = 1 + richer / MOST;
        final double l = Math.clamp(was + lighter / MOST, 0, 1);
        final double a = c[1] * by + WARM_A * warmer / MOST * was;
        final double b = c[2] * by + WARM_B * warmer / MOST * was;
        final double x = cube(l + 0.3963377774 * a + 0.2158037573 * b);
        final double y = cube(l - 0.1055613458 * a - 0.0638541728 * b);
        final double z = cube(l - 0.0894841775 * a - 1.2914855480 * b);
        return argb & 0xFF000000
                | channel(4.0767416621 * x - 3.3077115913 * y + 0.2309699292 * z) << 16
                | channel(-1.2684380046 * x + 2.6097574011 * y - 0.3413193965 * z) << 8
                | channel(-0.0041960863 * x - 0.7034186147 * y + 1.7076147010 * z);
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

    private static double cube(final double v) {
        return v * v * v;
    }

    private static int channel(final double linear) {
        final double v = linear <= 0.0031308 ? linear * 12.92 : 1.055 * Math.pow(linear, 1 / 2.4) - 0.055;
        return Math.clamp(Math.round(v * 255), 0, 255);
    }
}
