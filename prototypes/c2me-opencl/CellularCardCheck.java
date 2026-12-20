package net.faetouched.fixes.fix.c2me;

import java.nio.ByteBuffer;
import java.nio.DoubleBuffer;
import java.nio.IntBuffer;
import java.util.SplittableRandom;

import org.lwjgl.BufferUtils;
import org.lwjgl.PointerBuffer;
import org.lwjgl.opencl.CL10;
import org.lwjgl.system.MemoryStack;

/**
 * B-231: runs Faetouched Fixes' OpenCL cellular helpers ({@link CellularOpenCl#HELPERS}) on a real OpenCL GPU and
 * compares every answer, bit for bit, with {@link CellularTwin} (the same arithmetic in Java, which the unit test
 * CellularOpenClTest holds against Lithostitched's own cellular function). Not part of the build: run by hand with
 * prototypes/c2me-opencl/run-card-check.js (README.md beside this file). Exit 0: every answer equal; 1: a
 * difference; 2: no GPU or a build error.
 */
public final class CellularCardCheck {

    private static final int N = 1 << 16;

    private CellularCardCheck() {
    }

    private static void check(int err, String what) {
        if (err != CL10.CL_SUCCESS) {
            throw new IllegalStateException(what + " failed: " + err);
        }
    }

    public static void main(String[] args) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            final IntBuffer count = stack.mallocInt(1);
            check(CL10.clGetPlatformIDs(null, count), "clGetPlatformIDs");
            final PointerBuffer platforms = stack.mallocPointer(count.get(0));
            check(CL10.clGetPlatformIDs(platforms, (IntBuffer) null), "clGetPlatformIDs");
            long device = 0;
            long platform = 0;
            for (int p = 0; p < platforms.capacity() && device == 0; p++) {
                final IntBuffer n = stack.mallocInt(1);
                if (CL10.clGetDeviceIDs(platforms.get(p), CL10.CL_DEVICE_TYPE_GPU, null, n) != CL10.CL_SUCCESS || n.get(0) == 0) {
                    continue;
                }
                final PointerBuffer devices = stack.mallocPointer(n.get(0));
                check(CL10.clGetDeviceIDs(platforms.get(p), CL10.CL_DEVICE_TYPE_GPU, devices, (IntBuffer) null), "clGetDeviceIDs");
                for (int d = 0; d < devices.capacity(); d++) {
                    final String name = info(devices.get(d), CL10.CL_DEVICE_NAME);
                    if (args.length == 0 || name.contains(args[0])) {
                        device = devices.get(d);
                        platform = platforms.get(p);
                        System.out.println("device: " + name + " (" + info(device, CL10.CL_DEVICE_VERSION) + ")");
                        break;
                    }
                }
            }
            if (device == 0) {
                System.out.println("no OpenCL GPU found" + (args.length > 0 ? " named like " + args[0] : ""));
                System.exit(2);
            }
            final IntBuffer err = stack.mallocInt(1);
            final PointerBuffer props = stack.mallocPointer(3).put(CL10.CL_CONTEXT_PLATFORM).put(platform).put(0).flip();
            final long context = CL10.clCreateContext(props, device, null, 0, err);
            check(err.get(0), "clCreateContext");
            final long queue = CL10.clCreateCommandQueue(context, device, 0, err);
            check(err.get(0), "clCreateCommandQueue");
            final String source = CellularOpenCl.HELPERS + KERNELS;
            final long program = CL10.clCreateProgramWithSource(context, source, err);
            check(err.get(0), "clCreateProgramWithSource");
            // By default no fp32 rounding flag, which shows the helpers' one dependence on the add-on's options: there
            // NVIDIA's compiler folds the distance_2_div division into a float one, one unit in the last place off in
            // about 4% of samples (README.md); every other return type is exact either way. The second
            // argument, "addon", builds with the options the add-on 0.4.0-alpha.0.124 passed on the author's RTX 3060
            // (its log, 2026-12-17; its -D defines left out, they name its own kernels).
            final String options = args.length > 1 && args[1].equals("addon")
                    ? "-cl-std=CL1.2 -cl-fp32-correctly-rounded-divide-sqrt -cl-kernel-arg-info -cl-nv-opt-level=1 -nv-use-200772613"
                    : "-cl-std=CL1.2";
            System.out.println("build options: " + options);
            final int built = CL10.clBuildProgram(program, device, options, null, 0);
            if (built != CL10.CL_SUCCESS) {
                System.out.println("build failed (" + built + "):\n" + buildLog(program, device));
                System.exit(2);
            }
            final long k2 = CL10.clCreateKernel(program, "run2d", err);
            check(err.get(0), "clCreateKernel run2d");
            final long k3 = CL10.clCreateKernel(program, "run3d", err);
            check(err.get(0), "clCreateKernel run3d");

            final SplittableRandom random = new SplittableRandom(231);
            final int[] spacings = {256, 720, 1, 7, 64, 1000, 500};
            final float[] jitters = {1.0f, 0.0f, 0.5f, 0.37f, 0.75f};
            long compared = 0;
            long different = 0;
            for (int round = 0; round < 40; round++) {
                final long seed = round == 0 ? 7637826658531608882L : round == 1 ? Long.MIN_VALUE : random.nextLong();
                final int h = spacings[random.nextInt(spacings.length)];
                final int v = spacings[random.nextInt(spacings.length)];
                final float jitter = jitters[random.nextInt(jitters.length)];
                final int salt = round == 0 ? 1370549 : random.nextInt();
                for (int type = 0; type < 7; type++) {
                    final int[] xs = new int[N];
                    final int[] ys = new int[N];
                    final int[] zs = new int[N];
                    for (int i = 0; i < N; i++) {
                        xs[i] = position(random);
                        ys[i] = position(random);
                        zs[i] = position(random);
                    }
                    final boolean is3d = (round & 1) == 1;
                    final double[] card = run(context, queue, is3d ? k3 : k2, is3d, seed, h, v, jitter, salt, type, xs, ys, zs);
                    for (int i = 0; i < N; i++) {
                        final double java = is3d
                                ? CellularTwin.cellular3d(seed, h, v, CellularOpenCl.jitterBound(h, jitter), CellularOpenCl.jitterBound(v, jitter),
                                        salt, type, xs[i], ys[i], zs[i])
                                : CellularTwin.cellular2d(seed, h, CellularOpenCl.jitterBound(h, jitter), salt, type, xs[i], zs[i]);
                        compared++;
                        if (Double.doubleToRawLongBits(java) != Double.doubleToRawLongBits(card[i])) {
                            if (different++ < 10) {
                                System.out.println("DIFFERENT " + (is3d ? "3D" : "2D") + " type " + type + " h=" + h + " v=" + v + " jitter="
                                        + jitter + " salt=" + salt + " at " + xs[i] + "," + ys[i] + "," + zs[i] + ": card " + card[i]
                                        + ", processor " + java);
                            }
                        }
                    }
                }
            }
            System.out.println(compared + " samples compared, " + different + " different");
            System.exit(different == 0 ? 0 : 1);
        }
    }

    private static int position(SplittableRandom random) {
        return switch (random.nextInt(4)) {
            case 0 -> random.nextInt(-5000, 5000);
            case 1 -> random.nextInt(-30_000_000, 30_000_000);
            case 2 -> random.nextInt();
            default -> random.nextInt(195_000, 205_000); // the benchmark's land
        };
    }

    private static double[] run(long context, long queue, long kernel, boolean is3d, long seed, int h, int v, float jitter, int salt,
            int type, int[] xs, int[] ys, int[] zs) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            final IntBuffer err = stack.mallocInt(1);
            final long bx = buffer(context, xs, err);
            final long by = buffer(context, ys, err);
            final long bz = buffer(context, zs, err);
            final long out = CL10.clCreateBuffer(context, CL10.CL_MEM_WRITE_ONLY, (long) N * 8, err);
            check(err.get(0), "clCreateBuffer out");
            int a = 0;
            check(CL10.clSetKernelArg(kernel, a++, stack.longs(seed)), "arg seed");
            check(CL10.clSetKernelArg(kernel, a++, stack.ints(h)), "arg h");
            if (is3d) {
                check(CL10.clSetKernelArg(kernel, a++, stack.ints(v)), "arg v");
            }
            check(CL10.clSetKernelArg(kernel, a++, stack.ints(CellularOpenCl.jitterBound(h, jitter))), "arg jitter h");
            if (is3d) {
                check(CL10.clSetKernelArg(kernel, a++, stack.ints(CellularOpenCl.jitterBound(v, jitter))), "arg jitter v");
            }
            check(CL10.clSetKernelArg(kernel, a++, stack.ints(salt)), "arg salt");
            check(CL10.clSetKernelArg(kernel, a++, stack.ints(type)), "arg type");
            check(CL10.clSetKernelArg(kernel, a++, stack.pointers(bx)), "arg xs");
            if (is3d) {
                check(CL10.clSetKernelArg(kernel, a++, stack.pointers(by)), "arg ys");
            }
            check(CL10.clSetKernelArg(kernel, a++, stack.pointers(bz)), "arg zs");
            check(CL10.clSetKernelArg(kernel, a++, stack.pointers(out)), "arg out");
            check(CL10.clEnqueueNDRangeKernel(queue, kernel, 1, null, stack.pointers(N), null, null, null), "enqueue");
            final DoubleBuffer result = BufferUtils.createDoubleBuffer(N);
            check(CL10.clEnqueueReadBuffer(queue, out, true, 0, result, null, null), "read");
            CL10.clReleaseMemObject(bx);
            CL10.clReleaseMemObject(by);
            CL10.clReleaseMemObject(bz);
            CL10.clReleaseMemObject(out);
            final double[] values = new double[N];
            result.get(values);
            return values;
        }
    }

    private static long buffer(long context, int[] values, IntBuffer err) {
        final IntBuffer data = BufferUtils.createIntBuffer(values.length).put(values).flip();
        final long b = CL10.clCreateBuffer(context, CL10.CL_MEM_READ_ONLY | CL10.CL_MEM_COPY_HOST_PTR, data, err);
        check(err.get(0), "clCreateBuffer");
        return b;
    }

    private static String info(long device, int param) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            final PointerBuffer size = stack.mallocPointer(1);
            check(CL10.clGetDeviceInfo(device, param, (ByteBuffer) null, size), "clGetDeviceInfo");
            final ByteBuffer value = stack.malloc((int) size.get(0));
            check(CL10.clGetDeviceInfo(device, param, value, null), "clGetDeviceInfo");
            final byte[] bytes = new byte[value.remaining() - 1];
            value.get(bytes);
            return new String(bytes);
        }
    }

    private static String buildLog(long program, long device) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            final PointerBuffer size = stack.mallocPointer(1);
            CL10.clGetProgramBuildInfo(program, device, CL10.CL_PROGRAM_BUILD_LOG, (ByteBuffer) null, size);
            final ByteBuffer log = BufferUtils.createByteBuffer((int) size.get(0));
            CL10.clGetProgramBuildInfo(program, device, CL10.CL_PROGRAM_BUILD_LOG, log, null);
            final byte[] bytes = new byte[log.remaining()];
            log.get(bytes);
            return new String(bytes);
        }
    }

    private static final String KERNELS = """
            __kernel void run2d(const long seed, const int h, const int jb, const int salt, const int rt,
                    __global const int *xs, __global const int *zs, __global double *out) {
                const int i = get_global_id(0);
                out[i] = ftf_cellular_2d(seed, h, jb, salt, rt, xs[i], zs[i]);
            }
            __kernel void run3d(const long seed, const int h, const int v, const int jbh, const int jbv, const int salt, const int rt,
                    __global const int *xs, __global const int *ys, __global const int *zs, __global double *out) {
                const int i = get_global_id(0);
                out[i] = ftf_cellular_3d(seed, h, v, jbh, jbv, salt, rt, xs[i], ys[i], zs[i]);
            }
            """;
}
