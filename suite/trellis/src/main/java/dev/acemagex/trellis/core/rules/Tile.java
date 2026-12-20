package dev.acemagex.trellis.core.rules;

/** A tile by board coordinates: x across, z down, from the board's corner; the edge is either end of either axis. */
public record Tile(int x, int z) {

    public static final int[][] DIRS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

    public boolean adjacent(final Tile o) {
        return Math.abs(x - o.x) + Math.abs(z - o.z) == 1;
    }
}
