package dev.acemagex.haftandhelm.client;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the sides of a flat item stand that is drawn from several layers. All layers seen on a stretch of side share that one
 * cut, so their faces get the same four corners and the later layer covers the earlier. Two faces in one plane with other
 * corners would flicker through each other.
 */
final class SideCuts {

    /** Which way a side looks, as a step on the picture: x to the right, y down. */
    enum Way {
        UP(0, -1), DOWN(0, 1), LEFT(-1, 0), RIGHT(1, 0);

        private final int dx;
        private final int dy;

        Way(final int dx, final int dy) {
            this.dx = dx;
            this.dy = dy;
        }

        /** Whether it runs along a row of the picture, not a column. */
        boolean alongRow() {
            return dy != 0;
        }
    }

    /** The side of the pixels {@code from} up to, but not with, {@code to} of one row or column. Bit n of {@code layers} is layer n. */
    record Cut(Way way, int line, int from, int to, int layers) {

        boolean shows(final int layer) {
            return (layers >> layer & 1) != 0;
        }
    }

    /** Which layers have something at a pixel, as bits. Asked only for pixels within the picture. */
    @FunctionalInterface
    interface Picture {
        int at(int x, int y);
    }

    private SideCuts() {
    }

    /** A pixel has a side where the item ends: where no layer has anything next to it. A mark within the tool has none. */
    static List<Cut> of(final int width, final int height, final Picture picture) {
        final List<Cut> cuts = new ArrayList<>();
        for (final Way way : Way.values()) {
            final int lines = way.alongRow() ? height : width;
            final int length = way.alongRow() ? width : height;
            for (int line = 0; line < lines; line++) {
                int from = 0;
                int run = 0;
                for (int i = 0; i <= length; i++) {
                    final int x = way.alongRow() ? i : line;
                    final int y = way.alongRow() ? line : i;
                    final int here = i < length && at(picture, width, height, x + way.dx, y + way.dy) == 0 ? picture.at(x, y) : 0;
                    if (here == run) continue;
                    if (run != 0) cuts.add(new Cut(way, line, from, i, run));
                    from = i;
                    run = here;
                }
            }
        }
        return cuts;
    }

    private static int at(final Picture picture, final int width, final int height, final int x, final int y) {
        return x < 0 || y < 0 || x >= width || y >= height ? 0 : picture.at(x, y);
    }
}
