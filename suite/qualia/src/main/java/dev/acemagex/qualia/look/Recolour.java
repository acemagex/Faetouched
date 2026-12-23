package dev.acemagex.qualia.look;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The texture route's arithmetic (api-sketch-0.6.md section 18 a, api-sketch-0.7.md section 3): {@code colourise},
 * {@code hue_shift} and, since 0.7.0, the multiply on ARGB pixels, pure, so plain JUnit checks it on arrays ({@code prototypes/qualia-tint-modes/recolour.js} measured the same
 * rules over every 8-bit colour). Both keep each pixel's alpha and leave a pixel with alpha 0 exactly as it is; channels
 * are worked in doubles and rounded once at the end, {@code floor(v * 255 + 0.5)} clamped to 0..255. Internal.
 */
public final class Recolour {

    /** A tint entry's {@code mode}: the built multiply, or one of the two texture modes. */
    public enum Mode {
        MULTIPLY("multiply"), COLOURISE("colourise"), HUE_SHIFT("hue_shift");

        public final String id;

        Mode(final String id) {
            this.id = id;
        }

        /**
         * Whether the mode is one of the two texture modes. Since 0.7.0 a multiply is made into the texture too, but as
         * a cache key's multiply part, not as its mode (api-sketch-0.7.md section 4).
         */
        public boolean texture() {
            return this != MULTIPLY;
        }
    }

    /** The modes' words, in the spelling the code keeps ({@code colorize} is read as {@code colourise}). */
    public static final Set<String> MODES = Arrays.stream(Mode.values()).map(m -> m.id).collect(Collectors.toUnmodifiableSet());

    /** The middle grey that {@code colourise} maps to the entry's colour exactly: (128, 128, 128). */
    private static final double MIDDLE = 128.0 / 255.0;

    private Recolour() {
    }

    /**
     * A copy of {@code argb} recoloured.
     *
     * @param mode {@link Mode#COLOURISE} or {@link Mode#HUE_SHIFT}
     * @param arg the colour (0xRRGGBB) for {@code colourise}; the degrees, 0 to 359, for {@code hue_shift}
     */
    public static int[] apply(final int[] argb, final Mode mode, final int arg) {
        final int[] out = new int[argb.length];
        if (mode == Mode.COLOURISE) {
            final double[] c = hsl((arg >> 16) & 0xFF, (arg >> 8) & 0xFF, arg & 0xFF);
            for (int i = 0; i < argb.length; i++) out[i] = colourise(argb[i], c[0], c[1], c[2]);
        } else if (mode == Mode.HUE_SHIFT) {
            for (int i = 0; i < argb.length; i++) out[i] = hueShift(argb[i], arg);
        } else {
            throw new IllegalArgumentException("not a texture mode: " + mode);
        }
        return out;
    }

    /**
     * A copy of {@code argb} recoloured for a cache key's parts (api-sketch-0.7.md section 4): the texture mode first
     * (none when {@code mode} is {@link Mode#MULTIPLY}), then the multiply by {@code multiply} (none when it is
     * {@link LookPlan#NO_TINT}), in one pass over a copy.
     */
    public static int[] apply(final int[] argb, final Mode mode, final int arg, final int multiply) {
        final int[] out = mode.texture() ? apply(argb, mode, arg) : argb.clone();
        if (multiply != LookPlan.NO_TINT) for (int i = 0; i < out.length; i++) out[i] = multiply(out[i], multiply);
        return out;
    }

    /**
     * One pixel multiplied by 0xRRGGBB, channel by channel with {@link LookPlan#multiplyChannel} (exactly
     * {@code round(p * c / 255)}, half up: the colour route's arithmetic before lighting), alpha kept, alpha 0 untouched.
     */
    static int multiply(final int argb, final int rgb) {
        if (argb >>> 24 == 0) return argb;
        return argb & 0xFF000000 | LookPlan.multiplyRgb(argb & 0xFFFFFF, rgb);
    }

    /** One pixel colourised by a colour given as HSL: its luma kept, on the line black, middle grey to the colour, white. */
    static int colourise(final int argb, final double hc, final double sc, final double lc) {
        final int a = argb >>> 24;
        if (a == 0) return argb;
        final double y = (2126 * ((argb >> 16) & 0xFF) + 7152 * ((argb >> 8) & 0xFF) + 722 * (argb & 0xFF)) / 10000.0 / 255.0;
        final double l = y <= MIDDLE ? y / MIDDLE * lc : lc + (y - MIDDLE) / (1 - MIDDLE) * (1 - lc);
        return a << 24 | rgb(hc, sc, l);
    }

    /** One pixel's HSL hue turned by {@code degrees}; its saturation and lightness kept. */
    static int hueShift(final int argb, final int degrees) {
        final int a = argb >>> 24;
        if (a == 0) return argb;
        final double[] h = hsl((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF);
        return a << 24 | rgb(((h[0] + degrees) % 360 + 360) % 360, h[1], h[2]);
    }

    /** 8-bit channels to {hue in degrees, saturation, lightness}, the usual HSL. */
    static double[] hsl(final int r8, final int g8, final int b8) {
        final double r = r8 / 255.0, g = g8 / 255.0, b = b8 / 255.0;
        final double max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        final double l = (max + min) / 2;
        if (max == min) return new double[] {0, 0, l};
        final double d = max - min;
        final double s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
        final double h;
        if (max == r) h = (g - b) / d + (g < b ? 6 : 0);
        else if (max == g) h = (b - r) / d + 2;
        else h = (r - g) / d + 4;
        return new double[] {h * 60, s, l};
    }

    /** HSL to 0xRRGGBB, rounded. */
    static int rgb(final double h, final double s, final double l) {
        if (s == 0) {
            final int v = channel(l);
            return v << 16 | v << 8 | v;
        }
        final double q = l < 0.5 ? l * (1 + s) : l + s - l * s;
        final double p = 2 * l - q;
        final double t = h / 360;
        return channel(hue(p, q, t + 1.0 / 3)) << 16 | channel(hue(p, q, t)) << 8 | channel(hue(p, q, t - 1.0 / 3));
    }

    private static double hue(final double p, final double q, final double t0) {
        double t = t0;
        if (t < 0) t += 1;
        if (t > 1) t -= 1;
        if (t < 1.0 / 6) return p + (q - p) * 6 * t;
        if (t < 1.0 / 2) return q;
        if (t < 2.0 / 3) return p + (q - p) * (2.0 / 3 - t) * 6;
        return p;
    }

    private static int channel(final double v) {
        return Math.min(255, Math.max(0, (int) Math.floor(v * 255 + 0.5)));
    }
}
