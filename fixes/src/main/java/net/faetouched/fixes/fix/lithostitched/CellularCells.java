package net.faetouched.fixes.fix.lithostitched;

import net.faetouched.fixes.core.FixSwitches;
import net.faetouched.fixes.core.VerifyCounter;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;

/**
 * Fix {@code litho_cellular_cells}: Lithostitched's {@code lithostitched:cellular} density function
 * with its cell points remembered.
 *
 * <p>One sample of the original makes a new {@code WorldgenRandom}, re-seeds it for each of the 9
 * neighbouring cells (27 in 3D) and draws that cell's point and value, then keeps the nearest two.
 * The points and values depend only on the world seed, the function's settings and the grid cell,
 * never on the sampled position, and a chunk's lookups nearly all fall in one grid cell (this pack's
 * cells are 256 and 720 blocks wide). In the profile of 2026-12-03 the function was 19% of worldgen
 * worker time, nearly all of it in the random source.
 *
 * <p>Here the points of a 3x3 (or 3x3x3) neighbourhood are drawn once, by the same calls in the same
 * order as the original, and kept in a fixed-size table shared by all threads. A sample then only
 * runs the original's distance loop over the remembered points, with the same float arithmetic and
 * the same order, so ties resolve alike and the result is bit-identical. Functions with a cell
 * {@code condition} are left to the original (the mixin does not call this for them).
 *
 * <p>The table is lock-free: each entry is an immutable object published through a plain array
 * slot, a new neighbourhood simply replaces whatever shared its slot, and a reader that loses a race
 * redraws the same values. Memory is bounded by {@link #TABLE_SIZE} entries of at most 27 points.
 */
public final class CellularCells {

    public static final String FIX_ID = "litho_cellular_cells";

    /** Verify mode: the original runs and this class's answer is compared with it. */
    public static final boolean VERIFY = FixSwitches.verify(FIX_ID);
    public static final VerifyCounter VERIFIED = new VerifyCounter(FIX_ID);

    /** Slots in the table (a power of two). */
    public static final int TABLE_SIZE = 1 << 12;

    // CellularDensityFunction.ReturnType's constants, by ordinal (Lithostitched 1.8.1).
    public static final int CELL_VALUE = 0;
    public static final int DISTANCE_1 = 1;
    public static final int DISTANCE_2 = 2;
    public static final int DISTANCE_2_ADD = 3;
    public static final int DISTANCE_2_SUB = 4;
    public static final int DISTANCE_2_MUL = 5;
    public static final int DISTANCE_2_DIV = 6;

    private static final Neighbourhood[] TABLE = new Neighbourhood[TABLE_SIZE];

    /** The points and values of the cells around one grid cell, in the original's loop order. */
    private static final class Neighbourhood {
        final long seed;
        final int salt;
        final int horizontal;
        final int vertical; // 0 for a 2D function
        final int jitterBits;
        final int gridX;
        final int gridY;
        final int gridZ;
        final int[] x;
        final int[] y; // null for a 2D function
        final int[] z;
        final float[] value;

        Neighbourhood(long seed, int salt, int horizontal, int vertical, int jitterBits, int gridX, int gridY, int gridZ,
                int[] x, int[] y, int[] z, float[] value) {
            this.seed = seed;
            this.salt = salt;
            this.horizontal = horizontal;
            this.vertical = vertical;
            this.jitterBits = jitterBits;
            this.gridX = gridX;
            this.gridY = gridY;
            this.gridZ = gridZ;
            this.x = x;
            this.y = y;
            this.z = z;
            this.value = value;
        }

        boolean is(long seed, int salt, int horizontal, int vertical, int jitterBits, int gridX, int gridY, int gridZ) {
            return this.gridX == gridX && this.gridZ == gridZ && this.gridY == gridY && this.salt == salt
                    && this.horizontal == horizontal && this.vertical == vertical && this.jitterBits == jitterBits
                    && this.seed == seed;
        }
    }

    private CellularCells() {
    }

    /** Verify mode: records one comparison of this class's answer with the original's at a position. */
    public static void verified(double ours, double original, Object function, int blockX, int blockY, int blockZ) {
        VERIFIED.check(ours, original, () -> function + " at " + blockX + ", " + blockY + ", " + blockZ);
    }

    /** Forgets every remembered neighbourhood (the mod calls this when a server stops). */
    public static void clear() {
        java.util.Arrays.fill(TABLE, null);
    }

    private static int slot(int salt, int gridX, int gridY, int gridZ) {
        int h = gridX * 0x9E3779B1 ^ gridZ * 0x85EBCA6B ^ gridY * 0xC2B2AE35 ^ salt * 0x27D4EB2F;
        h ^= h >>> 15;
        return h & (TABLE_SIZE - 1);
    }

    /** {@code CellularDensityFunction.sample2D} for a function without a condition. */
    public static double sample2D(long seed, int horizontal, float jitter, int salt, int returnType, int blockX, int blockZ) {
        final int spacedGridX = Math.floorDiv(blockX, horizontal);
        final int spacedGridZ = Math.floorDiv(blockZ, horizontal);
        final int jitterBits = Float.floatToRawIntBits(jitter);
        final int slot = slot(salt, spacedGridX, 0, spacedGridZ);
        Neighbourhood cells = TABLE[slot];
        if (cells == null || !cells.is(seed, salt, horizontal, 0, jitterBits, spacedGridX, 0, spacedGridZ)) {
            cells = draw2D(seed, horizontal, jitter, salt, spacedGridX, spacedGridZ);
            TABLE[slot] = cells;
        }
        final int[] xs = cells.x;
        final int[] zs = cells.z;
        final float[] values = cells.value;

        float distance1 = Float.MAX_VALUE;
        float distance2 = Float.MAX_VALUE;
        float nearestCellValue = Float.MAX_VALUE;
        for (int i = 0; i < 9; i++) {
            int dx = xs[i] - blockX;
            int dz = zs[i] - blockZ;
            float distance = (float) Mth.length(dx, dz);

            if (distance < distance2) {
                if (distance < distance1) {
                    distance2 = distance1;
                    distance1 = distance;
                    nearestCellValue = values[i];
                } else {
                    distance2 = distance;
                }
            }
        }
        return result(returnType, nearestCellValue, distance1, distance2);
    }

    /** {@code CellularDensityFunction.sample3D} for a function without a condition. */
    public static double sample3D(long seed, int horizontal, int vertical, float jitter, int salt, int returnType, int blockX,
            int blockY, int blockZ) {
        final int spacedGridX = Math.floorDiv(blockX, horizontal);
        final int spacedGridY = Math.floorDiv(blockY, vertical);
        final int spacedGridZ = Math.floorDiv(blockZ, horizontal);
        final int jitterBits = Float.floatToRawIntBits(jitter);
        final int slot = slot(salt, spacedGridX, spacedGridY, spacedGridZ);
        Neighbourhood cells = TABLE[slot];
        if (cells == null || !cells.is(seed, salt, horizontal, vertical, jitterBits, spacedGridX, spacedGridY, spacedGridZ)) {
            cells = draw3D(seed, horizontal, vertical, jitter, salt, spacedGridX, spacedGridY, spacedGridZ);
            TABLE[slot] = cells;
        }
        final int[] xs = cells.x;
        final int[] ys = cells.y;
        final int[] zs = cells.z;
        final float[] values = cells.value;

        float distance1 = Float.MAX_VALUE;
        float distance2 = Float.MAX_VALUE;
        float nearestCellValue = Float.MAX_VALUE;
        for (int i = 0; i < 27; i++) {
            int dx = xs[i] - blockX;
            int dy = ys[i] - blockY;
            int dz = zs[i] - blockZ;
            float distance = (float) Mth.length(dx, dy, dz);

            if (distance < distance2) {
                if (distance < distance1) {
                    distance2 = distance1;
                    distance1 = distance;
                    nearestCellValue = values[i];
                } else {
                    distance2 = distance;
                }
            }
        }
        return result(returnType, nearestCellValue, distance1, distance2);
    }

    // The original's `switch (this.returnType)`, expression for expression (float maths, then widened).
    private static double result(int returnType, float nearestCellValue, float distance1, float distance2) {
        return switch (returnType) {
            case CELL_VALUE -> nearestCellValue;
            case DISTANCE_1 -> distance1;
            case DISTANCE_2 -> distance2;
            case DISTANCE_2_ADD -> (distance2 + distance1) * 0.5;
            case DISTANCE_2_SUB -> distance2 - distance1;
            case DISTANCE_2_MUL -> distance2 * distance1 * 0.5;
            case DISTANCE_2_DIV -> distance1 / distance2;
            default -> throw new IllegalArgumentException("unknown cellular return type " + returnType);
        };
    }

    // The draws of the original's 2D loop: xo outer, zo inner, one re-seed and three draws per cell.
    private static Neighbourhood draw2D(long seed, int horizontal, float jitter, int salt, int spacedGridX, int spacedGridZ) {
        final int[] xs = new int[9];
        final int[] zs = new int[9];
        final float[] values = new float[9];
        final WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        int i = 0;
        for (int xo = -1; xo <= 1; xo++) {
            for (int zo = -1; zo <= 1; zo++) {
                random.setLargeFeatureWithSalt(seed, spacedGridX + xo, spacedGridZ + zo, salt);

                xs[i] = (spacedGridX + xo) * horizontal + random.nextIntBetweenInclusive(0, (int) (horizontal * jitter));
                zs[i] = (spacedGridZ + zo) * horizontal + random.nextIntBetweenInclusive(0, (int) (horizontal * jitter));
                values[i] = random.nextFloat();
                i++;
            }
        }
        return new Neighbourhood(seed, salt, horizontal, 0, Float.floatToRawIntBits(jitter), spacedGridX, 0, spacedGridZ, xs, null, zs,
                values);
    }

    // The draws of the original's 3D loop: xo, then yo, then zo, one re-seed and four draws per cell.
    private static Neighbourhood draw3D(long seed, int horizontal, int vertical, float jitter, int salt, int spacedGridX,
            int spacedGridY, int spacedGridZ) {
        final int[] xs = new int[27];
        final int[] ys = new int[27];
        final int[] zs = new int[27];
        final float[] values = new float[27];
        final WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        int i = 0;
        for (int xo = -1; xo <= 1; xo++) {
            for (int yo = -1; yo <= 1; yo++) {
                for (int zo = -1; zo <= 1; zo++) {
                    random.setSeed(
                            (spacedGridX + xo) * 341873128712L
                                    + (spacedGridY + yo) * 297845856431L
                                    + (spacedGridZ + zo) * 132897987541L
                                    + seed
                                    + salt);

                    xs[i] = (spacedGridX + xo) * horizontal + random.nextIntBetweenInclusive(0, (int) (horizontal * jitter));
                    ys[i] = (spacedGridY + yo) * vertical + random.nextIntBetweenInclusive(0, (int) (vertical * jitter));
                    zs[i] = (spacedGridZ + zo) * horizontal + random.nextIntBetweenInclusive(0, (int) (horizontal * jitter));
                    values[i] = random.nextFloat();
                    i++;
                }
            }
        }
        return new Neighbourhood(seed, salt, horizontal, vertical, Float.floatToRawIntBits(jitter), spacedGridX, spacedGridY,
                spacedGridZ, xs, ys, zs, values);
    }
}
