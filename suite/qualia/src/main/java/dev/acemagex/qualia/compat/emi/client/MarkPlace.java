package dev.acemagex.qualia.compat.emi.client;

import java.util.List;

/**
 * Where the recipe mark goes (0.8.1): the first 8 by 9 box, inside the recipe, that touches no slot. Tried in order: the
 * four corners (top-right, top-left, bottom-right, bottom-left), every spot along the top edge and then the bottom edge
 * (right to left), then every spot of the whole area (top to bottom, right to left). When none is free it stays in the
 * top-right corner, as in 0.8.0: the slots' own lines still say what they demand, so only the mark's tooltip is shadowed.
 * Plain arithmetic, so the plain tests check it without EMI.
 */
final class MarkPlace {

    static final int W = 8;
    static final int H = 9;

    private MarkPlace() {
    }

    /** {x, y} of the mark's box in a recipe of {@code width} by {@code height}, avoiding {@code slots} ({x, y, w, h} each). */
    static int[] find(final int width, final int height, final List<int[]> slots) {
        final int right = Math.max(0, width - W);
        final int bottom = Math.max(0, height - H);
        final int[][] corners = {{right, 0}, {0, 0}, {right, bottom}, {0, bottom}};
        for (final int[] c : corners) {
            if (free(c[0], c[1], slots)) return c;
        }
        for (final int y : new int[] {0, bottom}) {
            for (int x = right; x >= 0; x--) {
                if (free(x, y, slots)) return new int[] {x, y};
            }
        }
        for (int y = 0; y <= bottom; y++) {
            for (int x = right; x >= 0; x--) {
                if (free(x, y, slots)) return new int[] {x, y};
            }
        }
        return new int[] {right, 0};
    }

    private static boolean free(final int x, final int y, final List<int[]> slots) {
        for (final int[] s : slots) {
            if (x < s[0] + s[2] && s[0] < x + W && y < s[1] + s[3] && s[1] < y + H) return false;
        }
        return true;
    }
}
