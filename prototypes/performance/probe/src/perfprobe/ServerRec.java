package perfprobe;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** The server thread's side of the recorder: ticks, waits for chunks with who asked, and KubeJS events. */
public final class ServerRec {
    private ServerRec() {
    }

    private static long head, cpuHead, children, blockStart, kubeInTick, wait, levels;
    private static int blockDepth;
    private static final long[] row = new long[Rec.T.length];

    public static void tickHead() {
        long t = System.nanoTime();
        Rec.serverThread = Thread.currentThread();
        Rec.inTick = true;
        row[7] = Rec.lastTickEnd == 0 ? 0 : t - Rec.lastTickEnd;
        head = t;
        cpuHead = Rec.THREADS.getCurrentThreadCpuTime();
        Rec.tickStart = t;
        kubeInTick = wait = levels = 0;
        blockDepth = 0;
    }

    public static void childrenHead() {
        children = System.nanoTime();
    }

    public static void childrenEnd() {
        levels += System.nanoTime() - children;
    }

    public static void tickEnd() {
        long t = System.nanoTime();
        Rec.inTick = false;
        Rec.lastTickEnd = t;
        row[0] = head;
        row[1] = t - head;
        row[2] = kubeInTick;
        row[3] = levels;
        row[4] = wait;
        row[5] = Rec.CHUNKS.sum();
        row[6] = Rec.NEW_CHUNKS.sum();
        row[9] = Rec.THREADS.getCurrentThreadCpuTime() - cpuHead;
        Rec.tickRow(row);
    }

    public static void blockHead() {
        if (Thread.currentThread() != Rec.serverThread || !Rec.inTick) return;
        if (blockDepth++ == 0) blockStart = System.nanoTime();
    }

    public static void blockEnd() {
        if (Thread.currentThread() != Rec.serverThread || !Rec.inTick || blockDepth == 0) return;
        if (--blockDepth > 0) return;
        long ns = System.nanoTime() - blockStart;
        wait += ns;
        if (ns > 1_000_000) Rec.sum("wait " + asker(), ns);
    }

    /** The first five callers that are not the chunk store itself, nor the ways into it, nor this recorder. */
    private static String asker() {
        return StackWalker.getInstance().walk(s -> s
                .filter(f -> !f.getClassName().startsWith("perfprobe.") && !f.getClassName().startsWith("java.") && !f.getClassName().startsWith("com.ishland.")
                        && !f.getMethodName().contains("managedBlock") && !f.getMethodName().contains("mixinextras$") && !f.getMethodName().startsWith("wrapMethod$")
                        && !f.getMethodName().contains("perfprobe$")
                        && !(f.getClassName().endsWith("Level") && f.getMethodName().startsWith("getChunk"))
                        && !(f.getClassName().endsWith(".ServerChunkCache") && !f.getMethodName().contains("tick")))
                .limit(5).map(f -> f.getClassName().substring(f.getClassName().lastIndexOf('.') + 1) + "." + f.getMethodName()).reduce((x, y) -> x + " < " + y).orElse("?"));
    }

    // KubeJS events nest and come from both threads
    private static final ThreadLocal<long[]> kube = ThreadLocal.withInitial(() -> new long[33]);
    private static final Map<Object, String> names = new ConcurrentHashMap<>();

    public static void kubeHead() {
        long[] k = kube.get();
        if (k[0] < 32) k[(int) ++k[0]] = System.nanoTime();
    }

    public static void kubeEnd(Object handler) {
        long[] k = kube.get();
        if (k[0] == 0) return;
        long ns = System.nanoTime() - k[(int) k[0]--];
        String n = names.computeIfAbsent(handler, h -> "kubejs " + h);
        Rec.sum(n, ns);
        if (k[0] == 0 && Rec.inTick && Thread.currentThread() == Rec.serverThread) kubeInTick += ns;
    }
}
