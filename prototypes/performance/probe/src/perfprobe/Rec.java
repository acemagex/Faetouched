package perfprobe;

import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL33C;

import java.io.PrintWriter;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/** The recorder: every frame and every server tick as fixed-size rows of longs, written by a thread of its own. */
public final class Rec {
    private Rec() {
    }

    // ---- frames: one row per pass of Minecraft.runTick
    /** Column order of frames.bin; analyze.js reads the names from columns.txt. */
    public static final String[] F = {"start", "tasks", "tick", "render", "level", "sky", "terrain", "entities", "blockEntities", "translucent",
            "particles", "weather", "hud", "screen", "swap", "limiter", "gpuFrame", "gpuLevel", "gpuTerrain", "gpuEntities", "gpuTranslucent", "phase", "cpu"};
    public static final int TASKS = 1, TICK = 2, RENDER = 3, LEVEL = 4, SKY = 5, TERRAIN = 6, ENTITIES = 7, BLOCK_ENTITIES = 8, TRANSLUCENT = 9, PARTICLES = 10,
            WEATHER = 11, HUD = 12, SCREEN = 13, SWAP = 14, LIMITER = 15, GPU_FRAME = 16, GPU_LEVEL = 17, GPU_TERRAIN = 18, GPU_ENTITIES = 19, GPU_TRANSLUCENT = 20,
            PHASE = 21, CPU = 22;
    private static final long[] now = new long[F.length];
    private static final long[] began = new long[F.length];
    private static long stageMark, cpuMark;
    static final java.lang.management.ThreadMXBean THREADS = java.lang.management.ManagementFactory.getThreadMXBean();

    // ---- server ticks: one row per tick
    public static final String[] T = {"start", "length", "kubejs", "levels", "chunkWait", "chunksLoaded", "chunksNew", "between", "phase", "cpu"};

    /** Set by -Dperfprobe.light=true: only when a frame and a tick began, to find out what the rest of the recording costs. */
    public static final boolean LIGHT = Boolean.getBoolean("perfprobe.light");
    /** The same, switched while the game runs (step "light on"), so that both can be compared within one run. */
    public static volatile boolean light = LIGHT;
    public static Path DIR;
    static long mostBytes = Long.MAX_VALUE, longestNs = Long.MAX_VALUE, opened;
    static final LongAdder WRITTEN = new LongAdder();
    private static volatile boolean closed = true;
    private static final int ROWS = 4096;
    private static Out frames, ticks;
    private static PrintWriter phases;
    public static volatile int phase;
    public static volatile String phaseName = "start";
    public static volatile long frameStart, tickStart;
    public static volatile Thread renderThread, serverThread;
    public static volatile boolean inTick;

    /** Time by name (HUD layers, KubeJS events, who waited for a chunk), counted per phase: nanoseconds and calls. */
    public static final Map<String, LongAdder[]> SUMS = new ConcurrentHashMap<>();

    static void open(Path dir) throws Exception {
        DIR = dir;
        opened = System.nanoTime();
        Files.createDirectories(DIR);
        frames = new Out(DIR.resolve("frames.bin"), F.length);
        ticks = new Out(DIR.resolve("ticks.bin"), T.length);
        Files.write(DIR.resolve("columns.txt"), List.of("frames " + String.join(",", F), "ticks " + String.join(",", T),
                // the garbage collector's log counts from the start of the program: this line ties the two clocks together
                "clock " + System.nanoTime() + "," + java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime()));
        phases = new PrintWriter(Files.newBufferedWriter(DIR.resolve("phases.csv")), true);
        phases.println("id,name,startNs,startMs");
        phases.println("0,start," + System.nanoTime() + "," + System.currentTimeMillis());
        closed = false;
    }

    public static void phase(String name) {
        flushSums();
        phaseName = name;
        phases.println((phase + 1) + "," + name + "," + System.nanoTime() + "," + System.currentTimeMillis());
        phase++;
    }

    private static void flushSums() {
        if (SUMS.isEmpty()) return;
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(DIR.resolve("sums.csv"), StandardOpenOption.CREATE, StandardOpenOption.APPEND))) {
            for (var e : SUMS.entrySet()) {
                long ns = e.getValue()[0].sumThenReset(), n = e.getValue()[1].sumThenReset();
                if (n > 0) w.println(phase + "\t" + phaseName + "\t" + e.getKey() + "\t" + ns + "\t" + n);
            }
        } catch (Exception x) {
            Recorder.LOG.error("STEP FAILED sums", x);
        }
    }

    public static void sum(String key, long ns) {
        if (closed || light) return;
        LongAdder[] a = SUMS.get(key);
        if (a == null) a = SUMS.computeIfAbsent(key, k -> new LongAdder[]{new LongAdder(), new LongAdder()});
        a[0].add(ns);
        a[1].increment();
    }

    /** On the render thread. The marks set before the switch are dropped: their ends would come seconds later. */
    public static void light(boolean on) {
        light = on;
        java.util.Arrays.fill(began, 0);
    }

    static boolean full() {
        return WRITTEN.sum() > mostBytes || System.nanoTime() - opened > longestNs;
    }

    static synchronized void close() {
        if (closed) return;
        closed = true;
        Gpu.on = false;
        flushSums();
        frames.close();
        ticks.close();
        phases.close();
        Recorder.LOG.info("recording closed, {} MB written", WRITTEN.sum() >> 20);
    }

    // ---- frame marks, all on the render thread

    public static void frameHead() {
        if (closed) return;
        long t = System.nanoTime();
        if (renderThread == null) renderThread = Thread.currentThread();
        long cpu = LIGHT ? 0 : THREADS.getCurrentThreadCpuTime();
        if (now[0] != 0) {
            now[PHASE] = phase;
            now[CPU] = cpu - cpuMark; // how long this thread really ran: far less than the length means it waited, or got no processor
            Gpu.frameDone();
            frames.row(now);
        }
        java.util.Arrays.fill(now, 0);
        now[0] = t;
        frameStart = t;
        cpuMark = cpu;
    }

    public static void begin(int c) {
        if (light) return;
        began[c] = System.nanoTime();
    }

    public static void end(int c) {
        if (light) return;
        if (began[c] != 0) now[c] += System.nanoTime() - began[c];
        began[c] = 0;
    }

    public static void levelHead() {
        begin(LEVEL);
        stageMark = began[LEVEL];
        Gpu.mark(1);
    }

    public static void levelEnd() {
        end(LEVEL);
        Gpu.mark(4);
    }

    public static void beforeSwap() {
        Gpu.mark(5);
        begin(SWAP);
    }

    public static void stage(int c) {
        if (light) return;
        long t = System.nanoTime();
        now[c] += t - stageMark;
        stageMark = t;
    }

    /**
     * The graphics card's own clock at six places of the frame, read back some frames later so nothing waits for it: the frame's start,
     * the level's start, after the solid terrain, after the block entities, the level's end, before the swap.
     */
    static final class Gpu {
        private static final int RING = 8, MARKS = 6;
        private static int[][] q;
        private static final boolean[][] set = new boolean[RING][MARKS];
        private static int slot;
        static volatile boolean on = true;

        static void mark(int m) {
            if (!on || light || !RenderSystem.isOnRenderThread()) return;
            if (q == null) {
                q = new int[RING][MARKS];
                for (int[] r : q) GL15C.glGenQueries(r);
            }
            if (set[slot][m]) return; // a second level pass in one frame (a portal) keeps the first mark
            GL33C.glQueryCounter(q[slot][m], GL33C.GL_TIMESTAMP);
            set[slot][m] = true;
        }

        /** Fills the row that is about to be written with the numbers of the frame RING - 1 before it. */
        static void frameDone() {
            if (!on || q == null) return;
            slot = (slot + 1) % RING;
            boolean[] s = set[slot];
            long[] v = new long[MARKS];
            boolean ready = s[0] && s[5];
            if (ready) ready = GL15C.glGetQueryObjecti(q[slot][5], GL15C.GL_QUERY_RESULT_AVAILABLE) != 0;
            if (ready) for (int i = 0; i < MARKS; i++) if (s[i]) v[i] = GL33C.glGetQueryObjectui64(q[slot][i], GL15C.GL_QUERY_RESULT);
            java.util.Arrays.fill(s, false);
            if (!ready) return;
            now[GPU_FRAME] = v[5] - v[0];
            if (v[1] != 0 && v[4] != 0) {
                now[GPU_LEVEL] = v[4] - v[1];
                if (v[2] != 0) now[GPU_TERRAIN] = v[2] - v[1];
                if (v[2] != 0 && v[3] != 0) {
                    now[GPU_ENTITIES] = v[3] - v[2];
                    now[GPU_TRANSLUCENT] = v[4] - v[3];
                }
            }
        }
    }

    // ---- server ticks, on the server thread
    static long lastTickEnd;
    public static final LongAdder CHUNKS = new LongAdder(), NEW_CHUNKS = new LongAdder();

    static void tickRow(long[] row) {
        if (closed) return;
        row[8] = phase;
        ticks.row(row);
    }

    /** Rows of longs into a file, handed over in blocks so the game threads never touch the disk. */
    static final class Out {
        private final int width;
        private ByteBuffer cur;
        private final BlockingQueue<ByteBuffer> full = new ArrayBlockingQueue<>(64), free = new ArrayBlockingQueue<>(64);
        private final Thread writer;
        private volatile boolean done;
        private long handed = System.nanoTime();

        Out(Path file, int width) throws Exception {
            this.width = width;
            FileChannel ch = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
            for (int i = 0; i < 4; i++) free.add(ByteBuffer.allocateDirect(ROWS * width * 8).order(ByteOrder.LITTLE_ENDIAN));
            cur = free.take();
            writer = new Thread(() -> {
                try {
                    while (true) {
                        ByteBuffer b = full.poll(200, java.util.concurrent.TimeUnit.MILLISECONDS);
                        if (b == null) {
                            if (done) break;
                            continue;
                        }
                        b.flip();
                        WRITTEN.add(b.remaining());
                        while (b.hasRemaining()) ch.write(b);
                        b.clear();
                        free.offer(b);
                    }
                    ch.close();
                } catch (Exception e) {
                    Recorder.LOG.error("STEP FAILED writer", e);
                }
            }, "perfprobe writer");
            writer.setDaemon(true);
            writer.start();
        }

        synchronized void row(long[] v) {
            if (done) return;
            for (long x : v) cur.putLong(x);
            // every five seconds at the latest, so that a crash of the game loses no more than that
            if (cur.remaining() < width * 8 || v[0] - handed > 5_000_000_000L) {
                handed = v[0];
                swap();
            }
        }

        private void swap() {
            full.offer(cur);
            ByteBuffer n = free.poll();
            cur = n != null ? n : ByteBuffer.allocateDirect(ROWS * width * 8).order(ByteOrder.LITTLE_ENDIAN);
        }

        synchronized void close() {
            if (done) return;
            full.offer(cur);
            done = true;
            try {
                writer.join(5000);
            } catch (InterruptedException ignored) {
            }
        }
    }
}
