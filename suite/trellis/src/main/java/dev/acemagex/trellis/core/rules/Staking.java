package dev.acemagex.trellis.core.rules;

/**
 * Where a plot may be staked (the contract's "The plot and the board's two layers"): every ground position of the board
 * is dirt (the world side asks {@code #trellis:plot_ground}: dirt, and an old garden's soil), level with the first corner's, and the two positions above
 * each are air or replaceable; the interior is 4 to 24 a side. Pure: the world side reads the columns and hands them in.
 */
public final class Staking {

    private Staking() {
    }

    /** One column of the board as the world side found it. */
    public record Column(boolean dirt, int groundY, boolean clearAbove) {
    }

    /**
     * Null when the rectangle may be staked; otherwise the reason key. {@code columns} row by row, {@code width} across;
     * {@code cornerY} and {@code otherCornerY} the two corners' heights: the board is built at the first, both must be
     * the same, and every column's ground must be at it (a corner given a block above the ground is refused, never a
     * board built in the air).
     */
    public static String check(final int width, final int depth, final Column[] columns, final int cornerY, final int otherCornerY) {
        if (cornerY != otherCornerY) return "trellis.stake.level";
        if (width - 2 < BeginCheck.MIN_INTERIOR || depth - 2 < BeginCheck.MIN_INTERIOR) return "trellis.stake.small";
        if (width - 2 > BeginCheck.MAX_INTERIOR || depth - 2 > BeginCheck.MAX_INTERIOR) return "trellis.stake.large";
        if (columns.length != width * depth) throw new IllegalArgumentException("columns " + columns.length + " for " + width + " x " + depth);
        if (columns[0].groundY() != cornerY) return "trellis.stake.corner";
        for (final Column c : columns) {
            if (c.groundY() != cornerY) return "trellis.stake.uneven";
            if (!c.dirt()) return "trellis.stake.ground";
            if (!c.clearAbove()) return "trellis.stake.above";
        }
        return null;
    }
}
