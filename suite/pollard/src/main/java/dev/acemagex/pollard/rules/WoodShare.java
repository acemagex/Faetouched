package dev.acemagex.pollard.rules;

import java.util.Arrays;
import java.util.function.IntUnaryOperator;

/**
 * What the broken branches give. Dynamic Trees gives a log for every 4096 voxels of wood and a stick for every eighth of
 * one left over, each kind of wood by itself; the sticks here make the kept wood and the broken wood come to just what the
 * whole tree would have given.
 */
public final class WoodShare {

    /** The voxels in a log. */
    public static final int LOG = 4096;
    /** The sticks a log is worth. */
    public static final int STICKS = 8;

    /** The voxels in a stick. */
    public static final int STICK = LOG / STICKS;

    private WoodShare() {
    }

    /** The voxels in one block of a branch this thick (its radius in pixels). */
    public static int voxels(final int radius) {
        return radius * radius * 64;
    }

    /** The sticks still owed once the kept wood has given its logs and sticks: both by kind of wood, in voxels. */
    public static int sticks(final int[] whole, final int[] kept) {
        int owed = 0;
        for (int i = 0; i < whole.length; i++) owed += eighths(whole[i]) - (i < kept.length ? eighths(kept[i]) : 0);
        return Math.max(owed, 0);
    }

    /**
     * One piece of a tree that comes apart bit by bit, both by kind of wood, in voxels. Every bit alone would lose what is too
     * little for a stick, and the last one could not know how much that was, once a tool's luck is in it. So a piece gives
     * what the tree gives up to and with it, less what the tree gives up to it: all the pieces give what the whole gives.
     *
     * @param before the wood that had come off the tree before this piece
     * @param own    the wood in it
     */
    public record Piece(int[] before, int[] own) {

        /** All that has come off once this has. */
        public int[] after() {
            final int[] out = Arrays.copyOf(before, Math.max(before.length, own.length));
            for (int i = 0; i < own.length; i++) out[i] += own[i];
            return out;
        }

        /** What it gives with no luck, by kind, in the smallest things given: so many voxels each. */
        public int[] things(final int least) {
            final int[] out = after();
            for (int i = 0; i < out.length; i++) out[i] = out[i] / least - (i < before.length ? before[i] / least : 0);
            return out;
        }

        /**
         * The wood to have Dynamic Trees give for, so that it gives what is this piece's: at times a stick more than its own
         * wood by itself would come to.
         *
         * @param worked what becomes of so many voxels by the tool's luck and the server's settings, which is what is given for
         * @param least  the voxels of the smallest thing given
         */
        public int[] asked(final IntUnaryOperator worked, final int least) {
            final int[] after = after();
            final int[] out = new int[after.length];
            for (int i = 0; i < out.length; i++) {
                out[i] = fewest(worked.applyAsInt(after[i]) / least - (i < before.length ? worked.applyAsInt(before[i]) / least : 0), after[i], worked, least);
            }
            return out;
        }

        /** The fewest voxels that come to so many of the smallest thing. */
        private static int fewest(final int things, final int most, final IntUnaryOperator worked, final int least) {
            int low = 0;
            int high = most;
            while (low < high) {
                final int middle = (low + high) / 2;
                if (worked.applyAsInt(middle) / least >= things) high = middle;
                else low = middle + 1;
            }
            return low;
        }
    }

    private static int eighths(final int voxels) {
        return (int) ((long) voxels * STICKS / LOG);
    }
}
