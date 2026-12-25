package dev.acemagex.effluvia.engine;

/**
 * The gas someone looks at. The game's own look passes through clouds, which have no shape.
 *
 * @param cell what the cell holds, as {@link CellAccess} codes it
 */
public record Sight(int x, int y, int z, int cell) {

    /** What a cell holds, as {@link CellAccess} codes it. */
    @FunctionalInterface
    public interface Cells {
        int at(int x, int y, int z);
    }

    /** More cells than any reach passes. */
    private static final int MOST = 64;

    /**
     * The first cell of gas on a line, or null. The line passes air and permeable blocks and ends at any other.
     *
     * @param eye   where it starts: x, y and z
     * @param look  which way it goes, of any length
     * @param range how far, in blocks
     */
    public static Sight along(final Cells cells, final double[] eye, final double[] look, final double range) {
        final double length = Math.sqrt(look[0] * look[0] + look[1] * look[1] + look[2] * look[2]);
        if (!(length > 0)) {
            return null;
        }
        final int[] at = new int[3];
        final int[] step = new int[3];
        // How far along the line the next border of each axis is, and how far apart two of them are.
        final double[] next = new double[3];
        final double[] apart = new double[3];
        for (int a = 0; a < 3; a++) {
            final double d = look[a] / length;
            at[a] = (int) Math.floor(eye[a]);
            step[a] = (int) Math.signum(d);
            apart[a] = d == 0 ? Double.POSITIVE_INFINITY : 1 / Math.abs(d);
            next[a] = d == 0 ? Double.POSITIVE_INFINITY : (d > 0 ? at[a] + 1 - eye[a] : eye[a] - at[a]) * apart[a];
        }
        double gone = 0;
        for (int n = 0; n < MOST && gone <= range; n++) {
            final int cell = cells.at(at[0], at[1], at[2]);
            if (cell >= 0) {
                return new Sight(at[0], at[1], at[2], cell);
            }
            if (cell == CellAccess.BLOCKED) {
                return null;
            }
            final int a = next[0] < next[1] ? next[0] < next[2] ? 0 : 2 : next[1] < next[2] ? 1 : 2;
            gone = next[a];
            next[a] += apart[a];
            at[a] += step[a];
        }
        return null;
    }
}
