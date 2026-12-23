package perfprobe;

import com.sun.management.GarbageCollectionNotificationInfo;

import javax.management.Notification;
import javax.management.NotificationEmitter;
import javax.management.openmbean.CompositeData;
import java.io.PrintWriter;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.lang.management.ThreadMXBean;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Two threads of their own. One looks at the game every few milliseconds: when a frame or a server tick runs long it writes down
 * what that thread is doing (that thread only: this does not stop the others). The other writes the machine's state once a second.
 */
public final class Watch {
    private Watch() {
    }

    /** A frame older than this, or a tick begun longer ago than this, is a hitch. */
    static final long FRAME_NS = 30_000_000L, TICK_NS = 60_000_000L;
    static final long EVERY_MS = 5;
    /** Set by the step "sampler on": writes both threads down all the time, for shares of the ordinary frame and tick. */
    public static volatile boolean always;
    private static PrintWriter out, stacks, meter, collections;
    /** By a fingerprint of the stack, so that hours of play do not fill the game's memory with texts. */
    private static final Map<Long, Integer> ids = new HashMap<>();
    static volatile boolean stop;
    /** dimension, open screen, speed, on foot or flying: Recorder.context writes it once a second. */
    static volatile String context = "-,-,0,-";

    static void start() throws Exception {
        out = new PrintWriter(Files.newBufferedWriter(Rec.DIR.resolve("samples.csv")));
        out.println("ns,phase,thread,kind,ageMs,stack,state");
        stacks = new PrintWriter(Files.newBufferedWriter(Rec.DIR.resolve("stacks.txt")));
        meter = new PrintWriter(Files.newBufferedWriter(Rec.DIR.resolve("meter.csv")));
        meter.println("ns,phase,heapUsedMb,heapCommittedMb,gcMs,gcCount,gcs,machineCpu,gameCpu,threads,dimension,screen,speed,how");
        collections = new PrintWriter(Files.newBufferedWriter(Rec.DIR.resolve("gc.csv")));
        collections.println("startMs,ms,collector,cause");
        for (GarbageCollectorMXBean b : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (b instanceof NotificationEmitter n) n.addNotificationListener((note, x) -> collection(note), null, null);
        }
        thread(Watch::hitches, "perfprobe hitches", Thread.MAX_PRIORITY);
        thread(Watch::meter, "perfprobe meter", Thread.NORM_PRIORITY);
    }

    /** One line for every collection, with its start counted from the start of the program. */
    private static synchronized void collection(Notification note) {
        if (stop || !note.getType().equals(GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION)) return;
        var g = GarbageCollectionNotificationInfo.from((CompositeData) note.getUserData());
        collections.println(g.getGcInfo().getStartTime() + "," + g.getGcInfo().getDuration() + "," + g.getGcName() + "," + g.getGcCause());
        collections.flush();
    }

    private static void thread(Runnable r, String name, int priority) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        t.setPriority(priority);
        t.start();
    }

    private static void hitches() {
        int n = 0;
        while (!stop) {
            try {
                Thread.sleep(EVERY_MS);
                if (Rec.light) continue;
                long t = System.nanoTime();
                boolean pace = always && (++n & 1) == 0; // every 10 ms
                Thread r = Rec.renderThread, s = Rec.serverThread;
                if (r != null) one(r, "render", t, t - Rec.frameStart, FRAME_NS, pace);
                if (s != null && s.isAlive()) one(s, "server", t, t - Rec.tickStart, TICK_NS, pace);
                if ((n & 255) == 0) {
                    out.flush();
                    stacks.flush();
                }
            } catch (Throwable e) {
                Recorder.LOG.error("STEP FAILED hitches", e);
                return;
            }
        }
        out.flush();
        stacks.flush();
    }

    private static void one(Thread th, String name, long t, long age, long limit, boolean pace) {
        boolean late = age > limit;
        if (!late && !pace) return;
        Thread.State state = th.getState();
        StackTraceElement[] st = th.getStackTrace();
        if (st.length == 0) return;
        out.println(t + "," + Rec.phase + "," + name + "," + (late ? "hitch" : "pace") + "," + age / 1_000_000 + "," + id(st) + "," + state);
        Rec.WRITTEN.add(48);
    }

    private static int id(StackTraceElement[] st) {
        StringBuilder b = new StringBuilder(st.length * 80);
        for (StackTraceElement e : st) {
            String m = e.getModuleName();
            b.append(m == null ? "-" : m).append('/').append(e.getClassName()).append('.').append(e.getMethodName()).append(':').append(e.getLineNumber()).append('\n');
        }
        String s = b.toString();
        long key = 0xcbf29ce484222325L;
        for (int c = 0; c < s.length(); c++) key = (key ^ s.charAt(c)) * 0x100000001b3L;
        Integer i = ids.get(key);
        if (i == null) {
            i = ids.size();
            ids.put(key, i);
            stacks.println("#" + i);
            stacks.print(s);
            Rec.WRITTEN.add(s.length());
        }
        return i;
    }

    private static final Map<Long, Long> cpu = new HashMap<>();

    private static void meter() {
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        var os = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        long gc0 = 0, n0 = 0;
        boolean stale = false; // the first look after a pause covers more than a second: it only sets the counters
        while (!stop) {
            try {
                Thread.sleep(1000);
                if (Rec.light) {
                    stale = true;
                    continue;
                }
                MemoryUsage h = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
                long gc = 0, n = 0;
                StringBuilder g = new StringBuilder();
                for (GarbageCollectorMXBean b : ManagementFactory.getGarbageCollectorMXBeans()) {
                    gc += b.getCollectionTime();
                    n += b.getCollectionCount();
                    g.append(b.getName().replace(' ', '_')).append('=').append(b.getCollectionCount()).append('/').append(b.getCollectionTime()).append(' ');
                }
                Map<String, Long> by = new TreeMap<>();
                for (long id : threads.getAllThreadIds()) {
                    long c = threads.getThreadCpuTime(id);
                    if (c < 0) continue;
                    Long old = cpu.put(id, c);
                    if (old == null || c - old < 1_000_000) continue;
                    var info = threads.getThreadInfo(id);
                    if (info == null) continue;
                    by.merge(group(info.getThreadName()), (c - old) / 1_000_000, Long::sum);
                }
                StringBuilder t = new StringBuilder();
                by.forEach((k, v) -> t.append(k).append('=').append(v).append(' '));
                if (!stale) meter.println(System.nanoTime() + "," + Rec.phase + "," + (h.getUsed() >> 20) + "," + (h.getCommitted() >> 20) + "," + (gc - gc0) + "," + (n - n0) + "," + g.toString().trim()
                        + "," + String.format(Locale.ROOT, "%.3f,%.3f", os.getCpuLoad(), os.getProcessCpuLoad()) + "," + t.toString().trim() + "," + context);
                Rec.WRITTEN.add(400);
                if (Rec.full()) {
                    Recorder.LOG.info("recording ended at its limit");
                    Recorder.stop();
                }
                meter.flush();
                gc0 = gc;
                n0 = n;
                stale = false;
            } catch (Throwable e) {
                Recorder.LOG.error("STEP FAILED meter", e);
                return;
            }
        }
    }

    /** "c2me-worker-3" and "Worker-Main-12" count with their kind. */
    static String group(String name) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc != null && mc.getUser() != null && !mc.getUser().getName().isEmpty()) name = name.replace(mc.getUser().getName(), "player");
        return name.replaceAll("[-# ]*\\d+", "").replace(' ', '_').replace(',', '_').replace('=', '_');
    }
}
