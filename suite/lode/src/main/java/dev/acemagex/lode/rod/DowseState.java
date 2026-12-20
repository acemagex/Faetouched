package dev.acemagex.lode.rod;

import net.minecraft.core.BlockPos;

/**
 * The client's copy of the last {@link DowsePayload} (B-173). Common code, written by the payload's handler and read by
 * the rods' drawing in {@code dev.acemagex.lode.client}; holds no client class, so a dedicated server may load it.
 */
public final class DowseState {

    private static volatile Snapshot current = new Snapshot(null, false, 0, 0, null, 0);

    private DowseState() {
    }

    /**
     * One answer: the target (null for none), whether the server found the player over it, the rod file's {@code over}
     * and {@code close} (B-191), with which the client works out how far the rods have closed, and the nearest other
     * drawing vein (null for none) with the file's {@code blend} (B-193), with which it eases between the two.
     */
    public record Snapshot(BlockPos target, boolean over, int overCols, int close, BlockPos second, int blend) {

        /** An answer with no second vein (blend 0: the target alone). */
        public Snapshot(final BlockPos target, final boolean over, final int overCols, final int close) {
            this(target, over, overCols, close, null, 0);
        }
    }

    static void set(final Snapshot s) {
        current = s;
    }

    public static Snapshot get() {
        return current;
    }
}
