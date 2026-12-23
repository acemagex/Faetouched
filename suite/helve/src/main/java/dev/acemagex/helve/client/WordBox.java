package dev.acemagex.helve.client;

/**
 * Where the words beside the crosshair stand, in GUI pixels: to its right, with their middle at its height, inside the screen.
 *
 * @param x the words' left edge
 * @param y the first row's top
 */
record WordBox(int x, int y, int wide, int high) {

    static final int ROW = 10;
    /** From the crosshair's middle to the words. */
    private static final int GAP = 14;
    /** Kept free at the screen's edge, the backing's own rim included. */
    private static final int EDGE = 6;
    /** A row longer than this is slow to read, however wide the screen. */
    private static final int WIDEST = 260;

    /** How long a row may be before it wraps. */
    static int room(final int screenWide) {
        return Math.max(40, Math.min(WIDEST, screenWide / 2 - GAP - EDGE));
    }

    static WordBox of(final int screenWide, final int screenHigh, final int widest, final int rows) {
        final int high = rows * ROW;
        final int y = Math.max(EDGE, Math.min(screenHigh / 2 - high / 2, screenHigh - EDGE - high));
        return new WordBox(screenWide / 2 + GAP, y, widest, high);
    }
}
