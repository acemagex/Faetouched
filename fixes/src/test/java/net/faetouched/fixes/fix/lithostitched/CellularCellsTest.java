package net.faetouched.fixes.fix.lithostitched;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.Random;

import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import org.junit.jupiter.api.Test;

/**
 * {@link CellularCells} against the original: the reference methods below are the loops of
 * Lithostitched 1.8.1's {@code CellularDensityFunction.sample2D} and {@code sample3D} (MIT, Apollo;
 * the installed jar's bytecode was read against them on 2026-12-03), with the function's fields as
 * arguments and the cell condition left out, which {@link CellularCells} never handles. Results are
 * compared by their bits.
 */
class CellularCellsTest {

    private static final long SEED = 7637826658531608882L;

    @Test
    void packFunctionsMatchOverTheBenchmarkLand() {
        // The pack's three functions, sampled where the benchmark generates (x and z about 200,000),
        // at the quart positions a chunk's biome lookups use and at odd block positions.
        Random r = new Random(1);
        for (int n = 0; n < 60_000; n++) {
            int x = 199_000 + r.nextInt(3_000);
            int z = 199_000 + r.nextInt(3_000);
            int y = -64 + r.nextInt(384);
            for (int type = 0; type <= 6; type++) {
                assertSame2D(SEED, 720, 0.4f, 7731, type, x, z);
                assertSame3D(SEED, 256, 96, 0.4f, 4417, type, x, y, z);
            }
        }
    }

    @Test
    void anySettingsMatchIncludingNegativeLandAndEvictions() {
        // Far more neighbourhoods than the table holds, so entries are replaced and drawn again, with
        // random settings, seeds and positions on both sides of zero.
        Random r = new Random(2);
        for (int n = 0; n < 300_000; n++) {
            long seed = r.nextInt(4) == 0 ? r.nextLong() : SEED;
            int horizontal = 1 + r.nextInt(r.nextBoolean() ? 16 : 1024);
            int vertical = 1 + r.nextInt(r.nextBoolean() ? 16 : 256);
            float jitter = r.nextInt(8) == 0 ? (r.nextBoolean() ? 0f : 1f) : r.nextFloat();
            int salt = r.nextInt();
            int type = r.nextInt(7);
            int x = r.nextInt(2_000_000) - 1_000_000;
            int y = r.nextInt(1024) - 512;
            int z = r.nextInt(2_000_000) - 1_000_000;
            assertSame2D(seed, horizontal, jitter, salt, type, x, z);
            assertSame3D(seed, horizontal, vertical, jitter, salt, type, x, y, z);
        }
    }

    @Test
    void neighbouringPositionsShareOneNeighbourhoodAndStillMatch() {
        // A walk across cell borders, a block at a time: every sample but the first of a cell is a hit.
        for (int x = -2_000; x < 2_000; x++) {
            assertSame2D(SEED, 720, 0.4f, 7731, CellularCells.DISTANCE_1, x, 3 * x);
            assertSame2D(SEED, 720, 0.4f, 7731, CellularCells.CELL_VALUE, x, 3 * x);
            assertSame3D(SEED, 256, 96, 0.4f, 4417, CellularCells.CELL_VALUE, x, x / 4, -x);
        }
    }

    @Test
    void clearingForgetsAndTheAnswerStaysTheSame() {
        double before = CellularCells.sample2D(SEED, 720, 0.4f, 7731, CellularCells.DISTANCE_2, 200_008, 200_008);
        CellularCells.clear();
        assertEquals(Double.doubleToRawLongBits(before),
                Double.doubleToRawLongBits(CellularCells.sample2D(SEED, 720, 0.4f, 7731, CellularCells.DISTANCE_2, 200_008, 200_008)));
    }

    @Test
    void theReferenceItselfDependsOnSeedSaltAndSettings() {
        // A control: the comparison above would also pass if both sides ignored their inputs.
        double base = reference2D(SEED, 720, 0.4f, 7731, CellularCells.DISTANCE_1, 200_008, 200_008);
        assertNotEquals(base, reference2D(SEED + 1, 720, 0.4f, 7731, CellularCells.DISTANCE_1, 200_008, 200_008));
        assertNotEquals(base, reference2D(SEED, 720, 0.4f, 7732, CellularCells.DISTANCE_1, 200_008, 200_008));
        assertNotEquals(base, reference2D(SEED, 721, 0.4f, 7731, CellularCells.DISTANCE_1, 200_008, 200_008));
        assertNotEquals(base, reference2D(SEED, 720, 0.5f, 7731, CellularCells.DISTANCE_1, 200_008, 200_008));
        assertNotEquals(base, CellularCells.sample2D(SEED + 1, 720, 0.4f, 7731, CellularCells.DISTANCE_1, 200_008, 200_008));
        assertNotEquals(base, CellularCells.sample2D(SEED, 720, 0.4f, 7732, CellularCells.DISTANCE_1, 200_008, 200_008));
        assertNotEquals(base, CellularCells.sample2D(SEED, 721, 0.4f, 7731, CellularCells.DISTANCE_1, 200_008, 200_008));
        assertNotEquals(base, CellularCells.sample2D(SEED, 720, 0.5f, 7731, CellularCells.DISTANCE_1, 200_008, 200_008));
    }

    private static void assertSame2D(long seed, int horizontal, float jitter, int salt, int type, int x, int z) {
        double expected = reference2D(seed, horizontal, jitter, salt, type, x, z);
        double actual = CellularCells.sample2D(seed, horizontal, jitter, salt, type, x, z);
        if (Double.doubleToRawLongBits(expected) != Double.doubleToRawLongBits(actual)) {
            assertEquals(expected, actual, 0.0, "2D seed " + seed + " h " + horizontal + " jitter " + jitter + " salt " + salt
                    + " type " + type + " at " + x + ", " + z);
        }
    }

    private static void assertSame3D(long seed, int horizontal, int vertical, float jitter, int salt, int type, int x, int y, int z) {
        double expected = reference3D(seed, horizontal, vertical, jitter, salt, type, x, y, z);
        double actual = CellularCells.sample3D(seed, horizontal, vertical, jitter, salt, type, x, y, z);
        if (Double.doubleToRawLongBits(expected) != Double.doubleToRawLongBits(actual)) {
            assertEquals(expected, actual, 0.0, "3D seed " + seed + " h " + horizontal + " v " + vertical + " jitter " + jitter
                    + " salt " + salt + " type " + type + " at " + x + ", " + y + ", " + z);
        }
    }

    // ---- the original, from Lithostitched 1.8.1 ----

    private static double reference2D(long worldSeed, int horizontal, float jitter, int salt, int returnType, int blockX, int blockZ) {
        int spacedGridX = Math.floorDiv(blockX, horizontal);
        int spacedGridZ = Math.floorDiv(blockZ, horizontal);

        float distance1 = Float.MAX_VALUE;
        float distance2 = Float.MAX_VALUE;
        float nearestCellValue = Float.MAX_VALUE;

        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        for (int xo = -1; xo <= 1; xo++) {
            for (int zo = -1; zo <= 1; zo++) {
                random.setLargeFeatureWithSalt(
                        worldSeed,
                        spacedGridX + xo,
                        spacedGridZ + zo,
                        salt
                );

                int targetX = (spacedGridX + xo) * horizontal + random.nextIntBetweenInclusive(0, (int) (horizontal * jitter));
                int targetZ = (spacedGridZ + zo) * horizontal + random.nextIntBetweenInclusive(0, (int) (horizontal * jitter));
                float cellValue = random.nextFloat();

                int dx = targetX - blockX;
                int dz = targetZ - blockZ;
                float distance = (float) Mth.length(dx, dz);

                if (distance < distance2) {
                    if (distance < distance1) {
                        distance2 = distance1;
                        distance1 = distance;
                        nearestCellValue = cellValue;
                    } else {
                        distance2 = distance;
                    }
                }
            }
        }
        return referenceResult(returnType, nearestCellValue, distance1, distance2);
    }

    private static double reference3D(long worldSeed, int horizontal, int vertical, float jitter, int salt, int returnType, int blockX,
            int blockY, int blockZ) {
        int spacedGridX = Math.floorDiv(blockX, horizontal);
        int spacedGridY = Math.floorDiv(blockY, vertical);
        int spacedGridZ = Math.floorDiv(blockZ, horizontal);

        float distance1 = Float.MAX_VALUE;
        float distance2 = Float.MAX_VALUE;
        float nearestCellValue = Float.MAX_VALUE;

        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        for (int xo = -1; xo <= 1; xo++) {
            for (int yo = -1; yo <= 1; yo++) {
                for (int zo = -1; zo <= 1; zo++) {
                    random.setSeed(
                            (spacedGridX + xo) * 341873128712L +
                                    (spacedGridY + yo) * 297845856431L +
                                    (spacedGridZ + zo) * 132897987541L +
                                    worldSeed +
                                    salt
                    );

                    int targetX = (spacedGridX + xo) * horizontal + random.nextIntBetweenInclusive(0, (int) (horizontal * jitter));
                    int targetY = (spacedGridY + yo) * vertical + random.nextIntBetweenInclusive(0, (int) (vertical * jitter));
                    int targetZ = (spacedGridZ + zo) * horizontal + random.nextIntBetweenInclusive(0, (int) (horizontal * jitter));
                    float cellValue = random.nextFloat();

                    int dx = targetX - blockX;
                    int dy = targetY - blockY;
                    int dz = targetZ - blockZ;
                    float distance = (float) Mth.length(dx, dy, dz);

                    if (distance < distance2) {
                        if (distance < distance1) {
                            distance2 = distance1;
                            distance1 = distance;
                            nearestCellValue = cellValue;
                        } else {
                            distance2 = distance;
                        }
                    }
                }
            }
        }
        return referenceResult(returnType, nearestCellValue, distance1, distance2);
    }

    private static double referenceResult(int returnType, float nearestCellValue, float distance1, float distance2) {
        return switch (returnType) {
            case 0 -> nearestCellValue;
            case 1 -> distance1;
            case 2 -> distance2;
            case 3 -> (distance2 + distance1) * 0.5;
            case 4 -> distance2 - distance1;
            case 5 -> distance2 * distance1 * 0.5;
            case 6 -> distance1 / distance2;
            default -> throw new IllegalArgumentException();
        };
    }
}
