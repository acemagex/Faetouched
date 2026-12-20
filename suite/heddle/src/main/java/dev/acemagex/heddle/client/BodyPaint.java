package dev.acemagex.heddle.client;

/**
 * How a body's faces are coloured and textured (0.13.0, api-sketch-0.13.md, sections 3.2 and 4.4), with no game class, so
 * a plain test checks it: the guide's colour where a face's cell is the guide's, the wood warmed over the guide in
 * {@code tint}, the face's shade baked into the colour, and where on the block's texture a corner falls (the second
 * trial's mapping: each cell one pixel at 16 a block, the side's grain running along y).
 */
final class BodyPaint {

    /** The colour the wood is warmed to over the guide in {@code tint} (the trial's). */
    static final int TINT = 0xFFFFC890;

    private BodyPaint() {
    }

    /** A face's colour before shade. */
    static int colour(final int face, final int guideArgb, final boolean tint) {
        final int flags = CellMesher.flags(face);
        if ((flags & CellMesher.FLAG_GUIDE) != 0) return guideArgb | 0xFF000000;
        if (tint && (flags & CellMesher.FLAG_BEHIND) != 0) return TINT;
        return 0xFFFFFFFF;
    }

    /** A colour darkened by a face's shade (the block renderer's way of shading faces), its alpha kept. */
    static int scale(final int argb, final float shade) {
        final int r = Math.round((argb >> 16 & 255) * shade);
        final int g = Math.round((argb >> 8 & 255) * shade);
        final int b = Math.round((argb & 255) * shade);
        return argb & 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** A corner's place on the block's texture, 0 to 1 each way. */
    static float[] uv(final float[] p, final int[] n, final int cx, final int cy, final int cz, final int res, final boolean top) {
        if (top) return new float[] {(p[0] - Math.floorDiv(cx, res) * res) / res, (p[2] - Math.floorDiv(cz, res) * res) / res};
        final float along = n[0] != 0 ? p[2] - Math.floorDiv(cz, res) * res : p[0] - Math.floorDiv(cx, res) * res;
        return new float[] {along / res, 1F - (p[1] - Math.floorDiv(cy, res) * res) / res};
    }
}
