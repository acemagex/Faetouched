package perfdrive;

import net.minecraft.client.server.IntegratedServer;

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

    /** Four times as many threads as processors, all at the highest rank, while the drawing thread wants to work a little. */
    private static void busy(int ms) {
        for (int i = 0; i < 4 * Runtime.getRuntime().availableProcessors(); i++) {
            Thread t = new Thread(() -> work(ms), "perfdrive load " + i);
            t.setPriority(Thread.MAX_PRIORITY);
            t.setDaemon(true);
            t.start();
        }
        work(ms);
    }
}
