package perfdrive;

import net.minecraft.client.server.IntegratedServer;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.system.APIUtil;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.locks.LockSupport;

/** Hitches made on purpose, each of a known cause, to see whether a recorder finds and names them. Called on the drawing thread. */
final class Plant {
    private static final Object DOOR = new Object();

    private Plant() {
    }

    static void hitch(IntegratedServer server, String kind, int ms) throws Exception {
        long clock = System.currentTimeMillis(), begun = System.nanoTime();
        switch (kind) {
            case "drawing" -> work(ms);
            case "wait" -> { // a wake-up left over from before ends the first one at once, so it waits again until the time is over
                long until = begun + ms * 1_000_000L;
                for (long left = until - begun; left > 0; left = until - System.nanoTime()) LockSupport.parkNanos(left);
            }
            case "helper" -> helper(ms);
            case "memory" -> System.gc();
            case "file" -> file(ms);
            case "busy" -> busy(ms);
            case "card" -> card(ms);
            case "call" -> call(ms);
            case "world" -> server.execute(() -> {
                long at = System.currentTimeMillis();
                work(ms);
                PerfDrive.LOG.info("PLANTED world {} {}", at, ms);
            });
            default -> throw new IllegalArgumentException(kind);
        }
        if (!kind.equals("world")) PerfDrive.LOG.info("PLANTED {} {} {}", kind, clock, (System.nanoTime() - begun) / 1_000_000);
    }

    private static void work(int ms) {
        long until = System.nanoTime() + ms * 1_000_000L;
        double x = 1;
        while (System.nanoTime() < until) x = Math.sin(x) + 1;
        if (x == 42) throw new IllegalStateException();
    }

    /** A helper thread holds a lock the drawing thread wants, as Flywheel's did. */
    private static void helper(int ms) throws InterruptedException {
        CountDownLatch shut = new CountDownLatch(1);
        Thread t = new Thread(() -> {
            synchronized (DOOR) {
                shut.countDown();
                work(ms);
            }
        }, "perfdrive helper #1");
        t.start();
        shut.await();
        synchronized (DOOR) {
            LockSupport.parkNanos(1);
        }
    }

    /** Asks the graphics card for the picture it has just drawn, again and again: each time the thread waits inside the driver. */
    private static void card(int ms) {
        long until = System.nanoTime() + ms * 1_000_000L;
        ByteBuffer b = MemoryUtil.memAlloc(1024 * 512 * 4);
        try {
            while (System.nanoTime() < until) GL11C.glReadPixels(0, 0, 1024, 512, GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE, b);
        } finally {
            MemoryUtil.memFree(b);
        }
    }

    /** Windows' own sleep, called from Java: the thread's state says "running" all the while. */
    private static void call(int ms) {
        JNI.invokeV(ms, APIUtil.apiCreateLibrary("kernel32").getFunctionAddress("Sleep"));
    }

    /** Writes a file through to the disk, again and again. */
    private static void file(int ms) throws IOException {
        long until = System.nanoTime() + ms * 1_000_000L;
        Path f = Path.of("plant.bin");
        ByteBuffer b = ByteBuffer.allocateDirect(1 << 20);
        try (FileChannel c = FileChannel.open(f, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            while (System.nanoTime() < until) {
                b.clear();
                c.write(b, 0);
                c.force(true);
            }
        }
        Files.deleteIfExists(f);
    }

    /**
     * Four times as many threads as processors, all at the highest rank, while the drawing thread has 30 ms of work to do. That is measured in
     * rounds, not by the clock: on a quiet computer it is done in 30 ms and nothing is late, so only the missing processor makes the hitch.
     */
    private static void busy(int ms) {
        long begun = System.nanoTime(), rounds = 0;
        double x = 1;
        for (; System.nanoTime() - begun < 5_000_000L; rounds++) x = turn(x);
        for (int i = 0; i < 4 * Runtime.getRuntime().availableProcessors(); i++) {
            Thread t = new Thread(() -> work(ms), "perfdrive load " + i);
            t.setPriority(Thread.MAX_PRIORITY);
            t.setDaemon(true);
            t.start();
        }
        for (long i = 0; i < 6 * rounds; i++) {
            x = turn(x);
            if (System.nanoTime() == begun) break; // the same work as in the measured rounds
        }
        if (x == 0) PerfDrive.LOG.info("never");
    }

    private static double turn(double x) {
        for (int i = 0; i < 100; i++) x = Math.sin(x) + 1;
        return x;
    }
}
