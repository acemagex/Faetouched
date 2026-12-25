package dev.acemagex.effluvia.engine;

/** A cell's place as one number, laid out as Minecraft's {@code BlockPos.asLong} lays it out. */
public final class Pos {

    /** The six neighbours in the order every search takes them: up, down, north, east, south, west. */
    static final int[] DX = {0, 0, 0, 1, 0, -1};
    static final int[] DY = {1, -1, 0, 0, 0, 0};
    static final int[] DZ = {0, 0, -1, 0, 1, 0};
    /** Where the four sides start in those. */
    static final int SIDES = 2;

    private Pos() {
    }

    public static long of(final int x, final int y, final int z) {
        return (x & 0x3FFFFFFL) << 38 | (z & 0x3FFFFFFL) << 12 | y & 0xFFFL;
    }

    public static int x(final long pos) {
        return (int) (pos >> 38);
    }

    public static int y(final long pos) {
        return (int) (pos << 52 >> 52);
    }

    public static int z(final long pos) {
        return (int) (pos << 26 >> 38);
    }

    /** The chunk a cell is in, as Minecraft's {@code ChunkPos.asLong} numbers it. */
    public static long chunk(final long pos) {
        return x(pos) >> 4 & 0xFFFFFFFFL | (z(pos) >> 4 & 0xFFFFFFFFL) << 32;
    }

    static long offset(final long pos, final int dx, final int dy, final int dz) {
        return of(x(pos) + dx, y(pos) + dy, z(pos) + dz);
    }

    /** The neighbour on side {@code s}, 0 to 3: north, east, south, west. */
    static long side(final long pos, final int s) {
        return offset(pos, DX[SIDES + s], 0, DZ[SIDES + s]);
    }
}
