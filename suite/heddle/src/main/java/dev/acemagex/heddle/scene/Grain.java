package dev.acemagex.heddle.scene;

import net.minecraft.world.phys.Vec3;

/**
 * The uneven dark of a darkened mark (0.20.0, B-223; the author: "The darkening could also use some noise, so it's not
 * all the same darkness"), pure, so a plain test checks it: how strongly each pixel of the pattern darkens, and which
 * pixel lies on which place. The pattern is laid by place in the world, on the pixels a block's own texture has, so it
 * does not move when the viewer, the ribbon or the marks do. Internal.
 */
public final class Grain {

    /** The pattern covers this many blocks each way, then repeats. */
    public static final int BLOCKS = 4;
    /** Pixels in a block, as the game's own textures have. */
    private static final int PIXELS = 16;

    private Grain() {
    }

    /** How strongly a pixel darkens: {@code strength} in the middle of a band {@code grain} wide, a lighter grey less; 0 to 1. */
    static float strength(final float strength, final float grain, final int grey) {
        return Math.max(0, Math.min(1, strength + grain * (0.5F - (grey & 0xFF) / 255F)));
    }

    /** The colour each of the pattern's greys is drawn in, for a colour as {@code Blend} reads it: laid over, or made ready for the crack blend. */
    public static int[] pixels(final int[] greys, final int argb, final float grain, final boolean darken) {
        final int[] out = new int[greys.length];
        for (int i = 0; i < out.length; i++) {
            final int at = Math.round(strength((argb >>> 24) / 255F, grain, greys[i]) * 255) << 24 | argb & 0xFFFFFF;
            out[i] = darken ? Darkening.source(at) : at;
        }
        return out;
    }

    /** A square picture at half its size, each pixel the mean of four: what is drawn from afar, so it does not glitter. */
    public static int[] half(final int[] pixels, final int size) {
        final int to = size / 2;
        final int[] out = new int[to * to];
        for (int y = 0; y < to; y++) {
            for (int x = 0; x < to; x++) {
                final int[] four = {pixels[2 * y * size + 2 * x], pixels[2 * y * size + 2 * x + 1], pixels[(2 * y + 1) * size + 2 * x], pixels[(2 * y + 1) * size + 2 * x + 1]};
                int all = 0;
                for (final int shift : new int[] {24, 16, 8, 0}) {
                    int sum = 2;
                    for (final int p : four) sum += (p >>> shift) & 0xFF;
                    all |= sum / 4 << shift;
                }
                out[y * to + x] = all;
            }
        }
        return out;
    }

    /**
     * The texture coordinates of a quad's corners, u and v in turn: where they lie in the world, on the two axes the
     * surface runs along. Taken from the pattern's copy the first corner is in, since a float holds no pixel far from the
     * world's middle; a whole copy more or less reads the same. Each plane has the pattern moved by whole pixels, so
     * faces behind one another do not match.
     */
    public static float[] uv(final RibbonGeometry.Quad q) {
        final Vec3 n = q.b().subtract(q.a()).cross(q.d().subtract(q.a()));
        final double x = Math.abs(n.x);
        final double y = Math.abs(n.y);
        final double z = Math.abs(n.z);
        final int axis = x >= y && x >= z ? 0 : y >= z ? 1 : 2;
        // to the nearest pixel: a ribbon is lifted off its plane by less than half of one
        final long plane = Math.round(of(q.a(), axis) * PIXELS);
        final int tile = BLOCKS * PIXELS;
        final double du = Math.floorMod(plane * 37 + axis * 13L, tile) / (double) tile;
        final double dv = Math.floorMod(plane * 23 + axis * 29L, tile) / (double) tile;
        final int u = axis == 0 ? 2 : 0;
        final int v = axis == 1 ? 2 : 1;
        final double u0 = Math.floor(of(q.a(), u) / BLOCKS) * BLOCKS;
        final double v0 = Math.floor(of(q.a(), v) / BLOCKS) * BLOCKS;
        final float[] out = new float[8];
        final Vec3[] corners = {q.a(), q.b(), q.c(), q.d()};
        for (int i = 0; i < 4; i++) {
            out[2 * i] = (float) ((of(corners[i], u) - u0) / BLOCKS + du);
            out[2 * i + 1] = (float) ((of(corners[i], v) - v0) / BLOCKS + dv);
        }
        return out;
    }

    private static double of(final Vec3 p, final int axis) {
        return axis == 0 ? p.x : axis == 1 ? p.y : p.z;
    }
}
