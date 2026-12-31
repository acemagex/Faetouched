package wicketlook;

import dev.acemagex.wicket.room.Room;
import dev.acemagex.wicket.start.Castle;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.OptionalInt;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Hands Wicket a server that tools/headless-test.js runs, in place of the one Wicket would start: that one needs a player's yes
 * to Minecraft's terms, and no test gives it. When Wicket ends it, it only counts as ended, so that one server serves the whole scene.
 */
final class Lent implements Castle.Maker {
    final Path castle;
    volatile Borrowed process;
    volatile String failure;

    Lent(Path castle) { this.castle = castle; }

    @Override
    public Process start() throws Exception {
        WicketLook.put("go.txt", castle.toString());
        for (long end = System.nanoTime() + 300_000_000_000L; !Files.exists(WicketLook.shared("pid.txt")); Thread.sleep(100)) {
            if (System.nanoTime() > end) throw new IllegalStateException("no server was lent within 5 minutes");
        }
        return process = new Borrowed(ProcessHandle.of(Long.parseLong(Files.readString(WicketLook.shared("pid.txt")).trim())).orElseThrow());
    }

    @Override
    public OptionalInt ready() throws java.io.IOException { return Room.ready(castle); }

    @Override
    public void failed(Castle.Why why, Throwable cause) {
        failure = why + (cause == null ? "" : ", " + cause);
        WicketLook.LOG.warn("the castle failed: {}", why, cause);
    }

    static final class Borrowed extends Process {
        final ProcessHandle real;
        volatile boolean ended;
        private final CompletableFuture<Process> over = new CompletableFuture<>();

        Borrowed(ProcessHandle real) {
            this.real = real;
            real.onExit().thenRun(() -> over.complete(this));
        }

        @Override public Process destroyForcibly() { ended = true; over.complete(this); return this; }
        @Override public void destroy() { destroyForcibly(); }
        @Override public boolean isAlive() { return !ended && real.isAlive(); }
        @Override public CompletableFuture<Process> onExit() { return over; }
        @Override public long pid() { return real.pid(); }
        @Override public int exitValue() { if (isAlive()) throw new IllegalThreadStateException(); return 0; }
        @Override public int waitFor() throws InterruptedException { waitFor(1, TimeUnit.DAYS); return 0; }
        @Override public boolean waitFor(long n, TimeUnit u) throws InterruptedException {
            try { over.get(n, u); return true; } catch (TimeoutException e) { return false; } catch (ExecutionException e) { throw new IllegalStateException(e); }
        }
        @Override public OutputStream getOutputStream() { return OutputStream.nullOutputStream(); }
        @Override public InputStream getInputStream() { return InputStream.nullInputStream(); }
        @Override public InputStream getErrorStream() { return InputStream.nullInputStream(); }
    }
}
