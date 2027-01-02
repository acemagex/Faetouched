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

    /** How long a row may be where the words stand so far from the crosshair. */
    static int room(final int screenWide, final int from) {
        return Math.max(40, Math.min(WIDEST, screenWide / 2 - from - EDGE));
    }

    /** So far to one side of the crosshair, clear of what is there. */
    static WordBox beside(final int screenWide, final int screenHigh, final int widest, final int rows, final int from, final boolean left) {
        final WordBox b = of(screenWide, screenHigh, widest, rows);
        return new WordBox(left ? Math.max(EDGE, screenWide / 2 - from - widest) : screenWide / 2 + from, b.y(), widest, b.high());
    }

    /** The least room a row gets beside a part, even if its end then covers some of the part. */
    private static final int LEAST = 90;

    /** How long a row may be that begins at {@code x}. */
    static int roomAt(final int screenWide, final int x) {
        return Math.max(LEAST, Math.min(WIDEST, screenWide - EDGE - x));
    }

    /** Beginning at {@code x}, with their middle at {@code y}, but never off the screen. */
    static WordBox at(final int screenWide, final int screenHigh, final int widest, final int rows, final int x, final int y) {
        final int high = rows * ROW;
        return new WordBox(Math.max(EDGE, Math.min(x, screenWide - EDGE - widest)), Math.max(EDGE, Math.min(y - high / 2, screenHigh - EDGE - high)), widest, high);
    }

    /** The same left of the crosshair and clear of it, for a part seen there. */
    static WordBox left(final int screenWide, final int screenHigh, final int widest, final int rows, final int x, final int y) {
        return at(screenWide, screenHigh, widest, rows, Math.min(x, screenWide / 2 - GAP - widest), y);
    }

    static WordBox of(final int screenWide, final int screenHigh, final int widest, final int rows) {
        final int high = rows * ROW;
        final int y = Math.max(EDGE, Math.min(screenHigh / 2 - high / 2, screenHigh - EDGE - high));
        return new WordBox(screenWide / 2 + GAP, y, widest, high);
    }
}
