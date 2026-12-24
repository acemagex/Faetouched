package dev.acemagex.haftandhelm.client;

import java.util.ArrayList;
import java.util.List;

/**
 * Which layers of a flat item are drawn at a pixel, and how a layer's broad face is cut where a later layer hides it. No two
 * solid pixels may lie in one place: which one is drawn last is not ours to say. With shaders on, Iris's longer vertices
 * mislead the game's sorting of faces, and the order is any.
 */
final class FrontCuts {

    /** The pixels {@code x0} up to {@code x1} and {@code y0} up to {@code y1}, without the last ones. */
    record Piece(int x0, int y0, int x1, int y1) {
    }

    /** What to do with a pixel of the layer. */
    enum Need {
        /** Seen: exactly one piece holds it. */
        DRAWN,
        /** Clear in the layer's picture, so a piece may hold it or not. */
        CLEAR,
        /** Under a later layer: no piece holds it. */
        HIDDEN
    }

    @FunctionalInterface
    interface Layer {
        Need at(int x, int y);
    }

    private FrontCuts() {
    }

    /** From the top layer down to the first solid one. Layers are bits, bit n is layer n; {@code solid} ones hide all below. */
    static int drawn(final int seen, final int solid) {
        final int top = Integer.highestOneBit(seen & solid);
        return top == 0 ? seen : seen & -top;
    }

    /** Row by row, from one hidden pixel to the next; the same stretch in the next row belongs to the same piece. */
    static List<Piece> of(final int width, final int height, final Layer layer) {
        final List<Piece> pieces = new ArrayList<>();
        final List<Piece> open = new ArrayList<>();
        for (int y = 0; y < height; y++) {
            final List<Piece> row = new ArrayList<>();
            int from = 0;
            boolean any = false;
            for (int x = 0; x <= width; x++) {
                final Need need = x < width ? layer.at(x, y) : Need.HIDDEN;
                if (need == Need.HIDDEN) {
                    if (any) row.add(new Piece(from, y, x, y + 1));
                    from = x + 1;
                    any = false;
                } else if (need == Need.DRAWN) {
                    any = true;
                }
            }
            for (int i = 0; i < row.size(); i++) {
                final Piece now = row.get(i);
                for (final Piece above : open) if (above.x0() == now.x0() && above.x1() == now.x1()) row.set(i, new Piece(now.x0(), above.y0(), now.x1(), now.y1()));
            }
            for (final Piece above : open) if (row.stream().noneMatch(p -> p.y0() == above.y0() && p.x0() == above.x0())) pieces.add(above);
            open.clear();
            open.addAll(row);
        }
        pieces.addAll(open);
        return pieces;
    }
}
