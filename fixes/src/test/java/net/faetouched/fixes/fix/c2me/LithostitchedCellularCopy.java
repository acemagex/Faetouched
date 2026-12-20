package net.faetouched.fixes.fix.c2me;

import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;

/**
 * {@code CellularDensityFunction.sample2D} and {@code sample3D} of Lithostitched 1.8.1 (MIT License, Copyright
 * (c) 2023 Apollo), copied from the installed jar for the test, with the fields made parameters and the cell
 * condition left out (the translator never takes a function with one). Minecraft's own {@code WorldgenRandom}
 * and {@code Mth} do the drawing and the lengths, as in the original. The test runs without the game, which
 * cannot initialize Lithostitched's class itself (NeoForge's bootstrap needs the mod loader).
 */
final class LithostitchedCellularCopy {

    private LithostitchedCellularCopy() {
    }

    static double sample2D(long worldSeed, int horizontal, float jitter, int returnType, int salt, int blockX, int blockZ) {
        int spacedGridX = Math.floorDiv(blockX, horizontal);
        int spacedGridZ = Math.floorDiv(blockZ, horizontal);
        float distance1 = Float.MAX_VALUE;
        float distance2 = Float.MAX_VALUE;
        float nearestCellValue = Float.MAX_VALUE;
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));

        for (int xo = -1; xo <= 1; xo++) {
            for (int zo = -1; zo <= 1; zo++) {
                random.setLargeFeatureWithSalt(worldSeed, spacedGridX + xo, spacedGridZ + zo, salt);
                int targetX = (spacedGridX + xo) * horizontal + random.nextIntBetweenInclusive(0, (int) ((float) horizontal * jitter));
                int targetZ = (spacedGridZ + zo) * horizontal + random.nextIntBetweenInclusive(0, (int) ((float) horizontal * jitter));
                float cellValue = random.nextFloat();
                int dx = targetX - blockX;
                int dz = targetZ - blockZ;
                float distance = (float) Mth.length((double) dx, (double) dz);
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
        return result(returnType, nearestCellValue, distance1, distance2);
    }

    static double sample3D(long worldSeed, int horizontal, int vertical, float jitter, int returnType, int salt, int blockX, int blockY,
            int blockZ) {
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
                            (long) (spacedGridX + xo) * 341873128712L
                                    + (long) (spacedGridY + yo) * 297845856431L
                                    + (long) (spacedGridZ + zo) * 132897987541L
                                    + worldSeed
                                    + (long) salt);
                    int targetX = (spacedGridX + xo) * horizontal + random.nextIntBetweenInclusive(0, (int) ((float) horizontal * jitter));
                    int targetY = (spacedGridY + yo) * vertical + random.nextIntBetweenInclusive(0, (int) ((float) vertical * jitter));
                    int targetZ = (spacedGridZ + zo) * horizontal + random.nextIntBetweenInclusive(0, (int) ((float) horizontal * jitter));
                    float cellValue = random.nextFloat();
                    int dx = targetX - blockX;
                    int dy = targetY - blockY;
                    int dz = targetZ - blockZ;
                    float distance = (float) Mth.length((double) dx, (double) dy, (double) dz);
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
        return result(returnType, nearestCellValue, distance1, distance2);
    }

    // The original's switch on its ReturnType, by ordinal.
    private static double result(int returnType, float nearestCellValue, float distance1, float distance2) {
        return switch (returnType) {
            case 0 -> (double) nearestCellValue;
            case 1 -> (double) distance1;
            case 2 -> (double) distance2;
            case 3 -> (double) (distance2 + distance1) * 0.5;
            case 4 -> (double) (distance2 - distance1);
            case 5 -> (double) (distance2 * distance1) * 0.5;
            case 6 -> (double) (distance1 / distance2);
            default -> throw new IllegalArgumentException("return type " + returnType);
        };
    }
}
