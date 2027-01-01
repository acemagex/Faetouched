package net.faetouched.fixes.fix.c2me;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

import com.ishland.c2me.opts.dfc.common.gen.opencl.OpenCLCEmitter;
import com.ishland.c2me.opts.dfc.common.gen.opencl.OpenCLCGenContext;
import com.ishland.c2me.opts.dfc.common.gen.opencl.OpenCLCGenFunctionContext;
import dev.worldgen.lithostitched.impl.LithostitchedInternalHooks;
import dev.worldgen.lithostitched.impl.worldgen.densityfunction.CellularDensityFunction;
import net.faetouched.fixes.fix.lithostitched.StandInSeed;

/**
 * OpenCL translator for Lithostitched's cellular density function without a cell condition (B-231): the same
 * random draws (Java's 48-bit linear congruential generator, re-seeded per cell as {@code WorldgenRandom} does),
 * the same float distances and the same return-type arithmetic as {@code CellularDensityFunction.sample2D} and
 * {@code sample3D} in Lithostitched 1.8.1 (MIT). {@link CellularTwin} is the same code in Java, tested against
 * Lithostitched's own function.
 *
 * <p>Exactness: integer steps use unsigned arithmetic so they wrap as Java's do; every float operation is done in
 * double and rounded to float once, which gives the correctly rounded float result for a sum, difference,
 * product, quotient and square root (a double carries more than twice a float's precision plus two bits), so the
 * card's single-precision rounding modes and denormal flushing never matter; the square root is the double one,
 * which OpenCL requires to be correctly rounded, as Java's is. One exception, found on the card: NVIDIA's compiler
 * folds {@code (float) ((double) a / (double) b)} back into a float division, which OpenCL rounds correctly only
 * with {@code -cl-fp32-correctly-rounded-divide-sqrt}. The add-on 0.4.0-alpha.0.124 passes that option on every
 * build ({@code OpenCLDevice}); without it the {@code distance_2_div} return type was one unit in the last place
 * off in 4% of samples (prototypes/c2me-opencl/README.md, 2026-12-17). This pack uses {@code cell_value} and no
 * division.
 */
public final class CellularOpenCl implements OpenCLCEmitter<LithoCellularNode> {

    public static final CellularOpenCl INSTANCE = new CellularOpenCl();

    /** Programs the helpers were already added to. */
    private static final Map<OpenCLCGenContext, Boolean> HELPERS_ADDED = Collections.synchronizedMap(new WeakHashMap<>());

    private CellularOpenCl() {
    }

    // CellularDensityFunction.ReturnType's constants, by ordinal (Lithostitched 1.8.1); the same as CellularCells.
    static final int CELL_VALUE = 0;
    static final int DISTANCE_1 = 1;
    static final int DISTANCE_2 = 2;
    static final int DISTANCE_2_ADD = 3;
    static final int DISTANCE_2_SUB = 4;
    static final int DISTANCE_2_MUL = 5;
    static final int DISTANCE_2_DIV = 6;

    /** A long as OpenCL C, any value (Long.MIN_VALUE has no plain literal). */
    static String longLiteral(long value) {
        return "as_long((ulong) 0x" + Long.toHexString(value) + "UL)";
    }

    /** The bound Lithostitched draws a point's offset under: {@code (int) ((float) spacing * jitter)}. */
    static int jitterBound(int spacing, float jitter) {
        return (int) ((float) spacing * jitter);
    }

    @Override
    public String doCLGen(LithoCellularNode node, OpenCLCGenFunctionContext context, String storeTo) {
        final CellularDensityFunction f = node.cellular;
        final OpenCLCGenContext global = context.getGlobalContext();
        if (HELPERS_ADDED.putIfAbsent(global, Boolean.TRUE) == null) {
            global.appendRaw(HELPERS);
        }
        final long seed = StandInSeed.of(f, LithostitchedInternalHooks.WORLD_SEED);
        final int h = f.gridDimensions().horizontal();
        final int v = f.gridDimensions().vertical();
        final int returnType = f.returnType().ordinal();
        if (returnType > DISTANCE_2_DIV) {
            throw new UnsupportedOperationException("Faetouched Fixes: unknown Lithostitched cellular return type " + f.returnType());
        }
        if (f.gridDimensions().is2d()) {
            return storeTo + " = ftf_cellular_2d(" + longLiteral(seed) + ", " + h + ", " + jitterBound(h, f.jitter()) + ", " + f.salt() + ", "
                    + returnType + ", ctx.x, ctx.z);\n";
        }
        return storeTo + " = ftf_cellular_3d(" + longLiteral(seed) + ", " + h + ", " + v + ", " + jitterBound(h, f.jitter()) + ", "
                + jitterBound(v, f.jitter()) + ", " + f.salt() + ", " + returnType + ", ctx.x, ctx.y, ctx.z);\n";
    }

    /**
     * The helpers, added once per program. Written for this fix from Lithostitched's Java (MIT) and Minecraft's
     * random source behaviour; the names start with {@code ftf_} so they cannot meet the add-on's.
     */
    static final String HELPERS = """
            // Faetouched Fixes (B-231): Lithostitched's cellular density function, exactly as on the processor.
            #pragma OPENCL FP_CONTRACT OFF
            typedef struct { ulong seed; } ftf_lcg_t;

            static void ftf_lcg_set_seed(ftf_lcg_t *r, const ulong s) {
                r->seed = (s ^ 0x5DEECE66DUL) & 0xFFFFFFFFFFFFUL;
            }

            static int ftf_lcg_next(ftf_lcg_t *r, const int bits) {
                r->seed = (r->seed * 0x5DEECE66DUL + 0xBUL) & 0xFFFFFFFFFFFFUL;
                return (int) (r->seed >> (48 - bits));
            }

            // RandomSource.nextInt(bound), bound >= 1.
            static int ftf_lcg_next_int(ftf_lcg_t *r, const int bound) {
                if ((bound & (bound - 1)) == 0) {
                    return (int) (((long) bound * (long) ftf_lcg_next(r, 31)) >> 31);
                }
                int i;
                int j;
                do {
                    i = ftf_lcg_next(r, 31);
                    j = i % bound;
                } while (as_int((uint) i - (uint) j + (uint) (bound - 1)) < 0);
                return j;
            }

            static float ftf_lcg_next_float(ftf_lcg_t *r) {
                return (float) ((double) ftf_lcg_next(r, 24) * 0x1.0p-24);
            }

            static int ftf_floor_div(const int a, const int b) {
                int q = a / b;
                if ((a % b) != 0 && ((a ^ b) < 0)) {
                    q--;
                }
                return q;
            }

            static int ftf_wrap_add(const int a, const int b) {
                return as_int((uint) a + (uint) b);
            }

            static int ftf_wrap_sub(const int a, const int b) {
                return as_int((uint) a - (uint) b);
            }

            static int ftf_wrap_mul(const int a, const int b) {
                return as_int((uint) a * (uint) b);
            }

            static float ftf_f_add(const float a, const float b) { return (float) ((double) a + (double) b); }
            static float ftf_f_sub(const float a, const float b) { return (float) ((double) a - (double) b); }
            static float ftf_f_mul(const float a, const float b) { return (float) ((double) a * (double) b); }
            static float ftf_f_div(const float a, const float b) { return (float) ((double) a / (double) b); }

            static double ftf_cellular_result(const int returnType, const float nearest, const float d1, const float d2) {
                switch (returnType) {
                    case 0: return (double) nearest;
                    case 1: return (double) d1;
                    case 2: return (double) d2;
                    case 3: return (double) ftf_f_add(d2, d1) * 0.5;
                    case 4: return (double) ftf_f_sub(d2, d1);
                    case 5: return (double) ftf_f_mul(d2, d1) * 0.5;
                    default: return (double) ftf_f_div(d1, d2);
                }
            }

            static double ftf_cellular_2d(const long seed, const int h, const int jitterBound, const int salt, const int returnType,
                    const int blockX, const int blockZ) {
                const int gx = ftf_floor_div(blockX, h);
                const int gz = ftf_floor_div(blockZ, h);
                float d1 = as_float(0x7F7FFFFFU);
                float d2 = as_float(0x7F7FFFFFU);
                float nearest = as_float(0x7F7FFFFFU);
                ftf_lcg_t r;
                for (int xo = -1; xo <= 1; xo++) {
                    for (int zo = -1; zo <= 1; zo++) {
                        const int cx = ftf_wrap_add(gx, xo);
                        const int cz = ftf_wrap_add(gz, zo);
                        ftf_lcg_set_seed(&r, (ulong) (long) cx * 341873128712UL + (ulong) (long) cz * 132897987541UL
                                + (ulong) seed + (ulong) (long) salt);
                        const int tx = ftf_wrap_add(ftf_wrap_mul(cx, h), ftf_lcg_next_int(&r, jitterBound + 1));
                        const int tz = ftf_wrap_add(ftf_wrap_mul(cz, h), ftf_lcg_next_int(&r, jitterBound + 1));
                        const float value = ftf_lcg_next_float(&r);
                        const double dx = (double) ftf_wrap_sub(tx, blockX);
                        const double dz = (double) ftf_wrap_sub(tz, blockZ);
                        const float distance = (float) sqrt(dx * dx + dz * dz);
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
                return ftf_cellular_result(returnType, nearest, d1, d2);
            }

            static double ftf_cellular_3d(const long seed, const int h, const int v, const int jitterBoundH, const int jitterBoundV,
                    const int salt, const int returnType, const int blockX, const int blockY, const int blockZ) {
                const int gx = ftf_floor_div(blockX, h);
                const int gy = ftf_floor_div(blockY, v);
                const int gz = ftf_floor_div(blockZ, h);
                float d1 = as_float(0x7F7FFFFFU);
                float d2 = as_float(0x7F7FFFFFU);
                float nearest = as_float(0x7F7FFFFFU);
                ftf_lcg_t r;
                for (int xo = -1; xo <= 1; xo++) {
                    for (int yo = -1; yo <= 1; yo++) {
                        for (int zo = -1; zo <= 1; zo++) {
                            const int cx = ftf_wrap_add(gx, xo);
                            const int cy = ftf_wrap_add(gy, yo);
                            const int cz = ftf_wrap_add(gz, zo);
                            ftf_lcg_set_seed(&r, (ulong) (long) cx * 341873128712UL + (ulong) (long) cy * 297845856431UL
                                    + (ulong) (long) cz * 132897987541UL + (ulong) seed + (ulong) (long) salt);
                            const int tx = ftf_wrap_add(ftf_wrap_mul(cx, h), ftf_lcg_next_int(&r, jitterBoundH + 1));
                            const int ty = ftf_wrap_add(ftf_wrap_mul(cy, v), ftf_lcg_next_int(&r, jitterBoundV + 1));
                            const int tz = ftf_wrap_add(ftf_wrap_mul(cz, h), ftf_lcg_next_int(&r, jitterBoundH + 1));
                            const float value = ftf_lcg_next_float(&r);
                            const double dx = (double) ftf_wrap_sub(tx, blockX);
                            const double dy = (double) ftf_wrap_sub(ty, blockY);
                            const double dz = (double) ftf_wrap_sub(tz, blockZ);
                            const float distance = (float) sqrt(dx * dx + dy * dy + dz * dz);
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
                return ftf_cellular_result(returnType, nearest, d1, d2);
            }

            """;
}
