package net.faetouched.fixes.fix.c2me;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

/**
 * B-231: the OpenCL cellular translator's arithmetic ({@link CellularTwin}, the C in Java) gives Lithostitched's
 * cellular function's answer ({@link LithostitchedCellularCopy}, its code with Minecraft's own random source) bit
 * for bit, in 2D and 3D, for every return type, over random seeds, grid sizes, jitters, salts and positions, the
 * huge and negative included; and a twin given a different salt does not (the control: the comparison can fail).
 */
class CellularOpenClTest {

    private static final int RETURN_TYPES = 7;
    private static final int[] SPACINGS = {256, 720, 1, 7, 64, 1000};
    private static final float[] JITTERS = {1.0f, 0.0f, 0.5f, 0.37f, 0.999f};

    private static int position(SplittableRandom random) {
        return switch (random.nextInt(4)) {
            case 0 -> random.nextInt(-5000, 5000);
            case 1 -> random.nextInt(-30_000_000, 30_000_000);
            case 2 -> random.nextInt();
            default -> random.nextInt(-64, 320);
        };
    }

    @Test
    void twinMatchesLithostitchedIn2d() {
        final SplittableRandom random = new SplittableRandom(231);
        long compared = 0;
        long controlDiffers = 0;
        for (int round = 0; round < 400; round++) {
            final long seed = round == 0 ? Long.MIN_VALUE : round == 1 ? 7637826658531608882L : random.nextLong();
            final int h = SPACINGS[random.nextInt(SPACINGS.length)];
            final float jitter = JITTERS[random.nextInt(JITTERS.length)];
            final int salt = random.nextInt();
            for (int type = 0; type < RETURN_TYPES; type++) {
                for (int i = 0; i < 20; i++) {
                    final int x = position(random);
                    final int z = position(random);
                    final double theirs = LithostitchedCellularCopy.sample2D(seed, h, jitter, type, salt, x, z);
                    final double ours = CellularTwin.cellular2d(seed, h, CellularOpenCl.jitterBound(h, jitter), salt, type, x, z);
                    final int t = type;
                    assertEquals(Double.doubleToRawLongBits(theirs), Double.doubleToRawLongBits(ours),
                            () -> "2D type " + t + " h=" + h + " jitter=" + jitter + " salt=" + salt + " seed=" + seed + " at " + x + "," + z
                                    + ": theirs " + theirs + ", ours " + ours);
                    compared++;
                    if (type == CellularOpenCl.CELL_VALUE) {
                        final double control = CellularTwin.cellular2d(seed, h, CellularOpenCl.jitterBound(h, jitter), salt + 1, type, x, z);
                        if (Double.doubleToRawLongBits(control) != Double.doubleToRawLongBits(theirs)) {
                            controlDiffers++;
                        }
                    }
                }
            }
        }
        assertEquals(400L * RETURN_TYPES * 20, compared);
        assertTrue(controlDiffers > 7000, "the control (another salt) differed only " + controlDiffers + " times in 8000");
    }

    @Test
    void twinMatchesLithostitchedIn3d() {
        final SplittableRandom random = new SplittableRandom(1231);
        long compared = 0;
        for (int round = 0; round < 200; round++) {
            final long seed = random.nextLong();
            final int h = SPACINGS[random.nextInt(SPACINGS.length)];
            final int v = SPACINGS[random.nextInt(SPACINGS.length)];
            final float jitter = JITTERS[random.nextInt(JITTERS.length)];
            final int salt = random.nextInt();
            for (int type = 0; type < RETURN_TYPES; type++) {
                for (int i = 0; i < 10; i++) {
                    final int x = position(random);
                    final int y = position(random);
                    final int z = position(random);
                    final double theirs = LithostitchedCellularCopy.sample3D(seed, h, v, jitter, type, salt, x, y, z);
                    final double ours = CellularTwin.cellular3d(seed, h, v, CellularOpenCl.jitterBound(h, jitter),
                            CellularOpenCl.jitterBound(v, jitter), salt, type, x, y, z);
                    final int t = type;
                    assertEquals(Double.doubleToRawLongBits(theirs), Double.doubleToRawLongBits(ours),
                            () -> "3D type " + t + " h=" + h + " v=" + v + " jitter=" + jitter + " salt=" + salt + " at " + x + "," + y + ","
                                    + z + ": theirs " + theirs + ", ours " + ours);
                    compared++;
                }
            }
        }
        assertEquals(200L * RETURN_TYPES * 10, compared);
    }

    @Test
    void literalsKeepEveryBit() {
        assertEquals("as_double((ulong) 0x8000000000000000UL)", ClSource.literal(-0.0));
        assertEquals("as_double((ulong) 0x3ff0000000000000UL)", ClSource.literal(1.0));
        assertEquals("as_float((uint) 0x7f7fffffU)", ClSource.literal(Float.MAX_VALUE));
        assertEquals("as_long((ulong) 0x8000000000000000UL)", CellularOpenCl.longLiteral(Long.MIN_VALUE));
        assertEquals("as_long((ulong) 0xffffffffffffffffUL)", CellularOpenCl.longLiteral(-1L));
        assertEquals("convert_int_sat_rtz(v)", ClSource.javaDoubleToInt("v"));
    }

    @Test
    void helpersDefineWhatTheTranslatorCalls() {
        assertTrue(CellularOpenCl.HELPERS.contains("static double ftf_cellular_2d("));
        assertTrue(CellularOpenCl.HELPERS.contains("static double ftf_cellular_3d("));
        assertTrue(CellularOpenCl.HELPERS.contains("#pragma OPENCL FP_CONTRACT OFF"));
    }
}
