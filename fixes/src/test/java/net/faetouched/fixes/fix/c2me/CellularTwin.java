package net.faetouched.fixes.fix.c2me;

/**
 * {@link CellularOpenCl#HELPERS} line for line in Java, with OpenCL C's types and operations spelled out
 * (unsigned wrapping, conversions through double), so a test can hold the C's arithmetic against
 * Lithostitched's own function. Keep the two in step: any change to the C is made here too.
 */
final class CellularTwin {

    private long seed; // ulong

    private CellularTwin() {
    }

    private void setSeed(long s) {
        seed = (s ^ 0x5DEECE66DL) & 0xFFFFFFFFFFFFL;
    }

    private int next(int bits) {
        seed = (seed * 0x5DEECE66DL + 0xBL) & 0xFFFFFFFFFFFFL;
        return (int) (seed >>> (48 - bits));
    }

    private int nextInt(int bound) {
        if ((bound & (bound - 1)) == 0) {
            return (int) (((long) bound * (long) next(31)) >> 31);
        }
        int i;
        int j;
        do {
            i = next(31);
            j = i % bound;
        } while (i - j + (bound - 1) < 0); // as_int of the unsigned sum: Java's int wrap is the same bits
        return j;
    }

    private float nextFloat() {
        return (float) ((double) next(24) * 0x1.0p-24);
    }

    private static int floorDiv(int a, int b) {
        int q = a / b;
        if ((a % b) != 0 && ((a ^ b) < 0)) {
            q--;
        }
        return q;
    }

    private static float fAdd(float a, float b) {
        return (float) ((double) a + (double) b);
    }

    private static float fSub(float a, float b) {
        return (float) ((double) a - (double) b);
    }

    private static float fMul(float a, float b) {
        return (float) ((double) a * (double) b);
    }

    private static float fDiv(float a, float b) {
        return (float) ((double) a / (double) b);
    }

    static double result(int returnType, float nearest, float d1, float d2) {
        switch (returnType) {
            case 0: return (double) nearest;
            case 1: return (double) d1;
            case 2: return (double) d2;
            case 3: return (double) fAdd(d2, d1) * 0.5;
            case 4: return (double) fSub(d2, d1);
            case 5: return (double) fMul(d2, d1) * 0.5;
            default: return (double) fDiv(d1, d2);
        }
    }

    static double cellular2d(long worldSeed, int h, int jitterBound, int salt, int returnType, int blockX, int blockZ) {
        final int gx = floorDiv(blockX, h);
        final int gz = floorDiv(blockZ, h);
        float d1 = Float.intBitsToFloat(0x7F7FFFFF);
        float d2 = Float.intBitsToFloat(0x7F7FFFFF);
        float nearest = Float.intBitsToFloat(0x7F7FFFFF);
        final CellularTwin r = new CellularTwin();
        for (int xo = -1; xo <= 1; xo++) {
            for (int zo = -1; zo <= 1; zo++) {
                final int cx = gx + xo;
                final int cz = gz + zo;
                r.setSeed((long) cx * 341873128712L + (long) cz * 132897987541L + worldSeed + (long) salt);
                final int tx = cx * h + r.nextInt(jitterBound + 1);
                final int tz = cz * h + r.nextInt(jitterBound + 1);
                final float value = r.nextFloat();
                final double dx = (double) (tx - blockX);
                final double dz = (double) (tz - blockZ);
                final float distance = (float) Math.sqrt(dx * dx + dz * dz);
                if (distance < d2) {
                    if (distance < d1) {
                        d2 = d1;
                        d1 = distance;
                        nearest = value;
                    } else {
                        d2 = distance;
                    }
                }
            }
        }
        return result(returnType, nearest, d1, d2);
    }

    static double cellular3d(long worldSeed, int h, int v, int jitterBoundH, int jitterBoundV, int salt, int returnType, int blockX,
            int blockY, int blockZ) {
        final int gx = floorDiv(blockX, h);
        final int gy = floorDiv(blockY, v);
        final int gz = floorDiv(blockZ, h);
        float d1 = Float.intBitsToFloat(0x7F7FFFFF);
        float d2 = Float.intBitsToFloat(0x7F7FFFFF);
        float nearest = Float.intBitsToFloat(0x7F7FFFFF);
        final CellularTwin r = new CellularTwin();
        for (int xo = -1; xo <= 1; xo++) {
            for (int yo = -1; yo <= 1; yo++) {
                for (int zo = -1; zo <= 1; zo++) {
                    final int cx = gx + xo;
                    final int cy = gy + yo;
                    final int cz = gz + zo;
                    r.setSeed((long) cx * 341873128712L + (long) cy * 297845856431L + (long) cz * 132897987541L + worldSeed
                            + (long) salt);
                    final int tx = cx * h + r.nextInt(jitterBoundH + 1);
                    final int ty = cy * v + r.nextInt(jitterBoundV + 1);
                    final int tz = cz * h + r.nextInt(jitterBoundH + 1);
                    final float value = r.nextFloat();
                    final double dx = (double) (tx - blockX);
                    final double dy = (double) (ty - blockY);
                    final double dz = (double) (tz - blockZ);
                    final float distance = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (distance < d2) {
                        if (distance < d1) {
                            d2 = d1;
                            d1 = distance;
                            nearest = value;
                        } else {
                            d2 = distance;
                        }
                    }
                }
            }
        }
        return result(returnType, nearest, d1, d2);
    }
}
