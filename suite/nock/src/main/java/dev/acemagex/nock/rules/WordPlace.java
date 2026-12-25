package dev.acemagex.nock.rules;

/**
 * Where a word stands on the screen, in GUI pixels: its middle over the place it is about, never off the screen and never on the crosshair,
 * which is on the part a hand is working.
 *
 * @param x the word's left edge
 * @param y the word's top
 */
public record WordPlace(int x, int y) {

    /** Kept free at the screen's edge, the backing's own rim included. */
    static final int EDGE = 4;
    /** Kept free around the crosshair's middle. */
    static final int CROSS = 10;

    /** Whether its place has gone out of view to the side. Above or below it a word stays: one works a tall thing close by. */
    public static boolean aside(final int screenWide, final int atX) {
        return atX < 0 || atX > screenWide;
    }

    /**
     * @param wide how wide the word is
     * @param high how high the word is
     * @param atX  where its place is seen
     * @param atY  where its place is seen
     */
    public static WordPlace of(final int screenWide, final int screenHigh, final int wide, final int high, final int atX, final int atY) {
        final int x = Math.max(EDGE, Math.min(atX - wide / 2, screenWide - EDGE - wide));
        int y = atY - high / 2;
        final int midX = screenWide / 2;
        final int midY = screenHigh / 2;
        if (x < midX + CROSS && x + wide > midX - CROSS && y < midY + CROSS && y + high > midY - CROSS) {
            y = atY <= midY ? midY - CROSS - high : midY + CROSS;
        }
        return new WordPlace(x, Math.max(EDGE, Math.min(y, screenHigh - EDGE - high)));
    }
}
