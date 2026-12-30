package dev.acemagex.heddle.client;

/**
 * Where the HUD row's pieces go (suite/heddle/docs/client-cues-and-hud.md), with no game: one row near the crosshair, centred,
 * pieces in order with a gap between them, in the row's own coordinates before the scale. Internal.
 */
final class HudLayout {

    /** GUI pixels between two pieces. */
    static final int GAP = 4;

    private HudLayout() {
    }

    /**
     * The top-left corner of each piece, in GUI pixels of a pose scaled by {@code scale} about the screen's origin: the
     * row is centred on the screen's middle column; a positive {@code offset} puts its top edge that many GUI pixels
     * below the screen's middle row (the crosshair), a negative one puts its bottom edge (the tallest piece,
     * {@code rowHeight}, scaled) that many above, whatever the scale. Negative widths count as 0. Each answer is {x, y}.
     */
    static int[][] place(final int[] widths, final int rowHeight, final int screenWidth, final int screenHeight, final int offset, final float scale) {
        int total = 0;
        for (int i = 0; i < widths.length; i++) total += Math.max(0, widths[i]) + (i > 0 ? GAP : 0);
        final float s = scale > 0 ? scale : 1;
        // in the scaled pose, a point (sx, sy) on screen is (sx / s, sy / s)
        final float centre = screenWidth / 2F / s;
        final float middle = screenHeight / 2F;
        final int top = offset >= 0 ? Math.round((middle + offset) / s) : Math.round((middle + offset) / s) - Math.max(0, rowHeight);
        int x = Math.round(centre - total / 2F);
        final int[][] out = new int[widths.length][];
        for (int i = 0; i < widths.length; i++) {
            out[i] = new int[] {x, top};
            x += Math.max(0, widths[i]) + GAP;
        }
        return out;
    }
}
