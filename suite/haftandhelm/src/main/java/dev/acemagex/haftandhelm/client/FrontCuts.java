package dev.acemagex.haftandhelm.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Which layers of a flat item are drawn at a pixel, and how the broad faces are cut for it: the layers drawn together share their
 * pieces, and no other layer has a face there, not even a clear one, since an enchantment's glint shows on that too. Nothing then
 * depends on which face is drawn last.
 */
final class FrontCuts {

    /** The pixels {@code x0} up to {@code x1} and {@code y0} up to {@code y1}, without the last ones. Bit n of {@code layers} is layer n. */
    record Piece(int x0, int y0, int x1, int y1, int layers) {

        boolean shows(final int layer) {
            return (layers >> layer & 1) != 0;
        }
    }

    private FrontCuts() {
    }

    /** From the top layer down to the first solid one. Layers are bits, bit n is layer n; {@code solid} ones hide all below. */
    static int drawn(final int seen, final int solid) {
        final int top = Integer.highestOneBit(seen & solid);
        return top == 0 ? seen : seen & -top;
    }

    /** The pieces for each set of layers that is drawn together somewhere. A piece may run over pixels where nothing is drawn. */
    static List<Piece> of(final int width, final int height, final SideCuts.Picture picture) {
        final Set<Integer> sets = new TreeSet<>();
        for (int x = 0; x < width; x++) for (int y = 0; y < height; y++) sets.add(picture.at(x, y));
        sets.remove(0);
        final List<Piece> pieces = new ArrayList<>();
        for (final int layers : sets) cut(width, height, picture, layers, pieces);
        return pieces;
    }

    /** Row by row, from one pixel of another set to the next; the same stretch in the next row belongs to the same piece. */
    private static void cut(final int width, final int height, final SideCuts.Picture picture, final int layers, final List<Piece> pieces) {
        final List<Piece> open = new ArrayList<>();
        for (int y = 0; y < height; y++) {
            final List<Piece> row = new ArrayList<>();
            int from = 0;
            boolean any = false;
            for (int x = 0; x <= width; x++) {
                final int here = x < width ? picture.at(x, y) : 0;
                if (x == width || here != 0 && here != layers) {
                    if (any) row.add(new Piece(from, y, x, y + 1, layers));
                    from = x + 1;
                    any = false;
                } else if (here == layers) {
                    any = true;
                }
            }
            for (int i = 0; i < row.size(); i++) {
                final Piece now = row.get(i);
                for (final Piece above : open) if (above.x0() == now.x0() && above.x1() == now.x1()) row.set(i, new Piece(now.x0(), above.y0(), now.x1(), now.y1(), layers));
            }
            for (final Piece above : open) if (row.stream().noneMatch(p -> p.y0() == above.y0() && p.x0() == above.x0())) pieces.add(above);
            open.clear();
            open.addAll(row);
        }
        pieces.addAll(open);
    }
}
