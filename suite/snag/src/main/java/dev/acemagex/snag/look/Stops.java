package dev.acemagex.snag.look;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Java's own count of the moments in which it stopped every thread of the program at once, and of the time that took.
 *
 * <p>Java keeps such figures in a small file in the computer's folder for temporary files, for tools like {@code jstat}. The
 * program may read its own: one reading is one look into memory. Without that file (the option {@code PerfDisableSharedMem},
 * or another Java) nothing is known, and the {@link Watcher} falls back to noticing that it stood still itself.
 */
public final class Stops {

    private static final int MAGIC = 0xcafec0c0;
    /** From the first request to stop until the last thread has halted. On a full computer this is nearly all of it. */
    private static final String REACHING = "sun.rt.safepointSyncTime";
    /** From then on until all may go on. Both are nanoseconds. */
    private static final String STANDING = "sun.rt.safepointTime";
    private static final String COUNT = "sun.rt.safepoints";
    /** spark's own profiler, wherever it can't use a native one. Its default is a look at the server every 10 ms, all the time. */
    private static final String SPARK = "spark-java-sampler";

    /** Null when nothing is known. */
    private final ByteBuffer file;
    private final int reaching;
    private final int standing;
    private final int count;

    private Stops(final ByteBuffer file, final int reaching, final int standing, final int count) {
        this.file = file;
        this.reaching = reaching;
        this.standing = standing;
        this.count = count;
    }

    public static Stops open() {
        try {
            final String name = "hsperfdata_" + System.getProperty("user.name");
            for (final String temp : Stream.of(System.getenv("TMP"), System.getenv("TEMP"), System.getProperty("java.io.tmpdir"), "/tmp").filter(Objects::nonNull).toList()) {
                final Path path = Path.of(temp, name, Long.toString(ProcessHandle.current().pid()));
                if (Files.isReadable(path)) return read(path);
            }
        } catch (final IOException | RuntimeException e) {
            // not known, as if the file were not there
        }
        return new Stops(null, 0, 0, 0);
    }

    /** The file is a head and a list of entries, each with its name and one value. */
    private static Stops read(final Path path) throws IOException {
        final ByteBuffer file;
        try (FileChannel channel = FileChannel.open(path, StandardOpenOption.READ)) {
            file = channel.map(FileChannel.MapMode.READ_ONLY, 0, channel.size());
        }
        if (file.getInt(0) != MAGIC || file.get(5) != 2) return new Stops(null, 0, 0, 0);
        file.order(file.get(4) == 0 ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN);
        int reaching = 0;
        int standing = 0;
        int count = 0;
        int at = file.getInt(24);
        for (int left = file.getInt(28); left > 0; left--) {
            final int name = at + file.getInt(at + 4);
            final int value = at + file.getInt(at + 16);
            if (is(file, name, REACHING)) reaching = value;
            if (is(file, name, STANDING)) standing = value;
            if (is(file, name, COUNT)) count = value;
            at += file.getInt(at);
        }
        return reaching == 0 || standing == 0 || count == 0 ? new Stops(null, 0, 0, 0) : new Stops(file, reaching, standing, count);
    }

    private static boolean is(final ByteBuffer file, final int at, final String name) {
        for (int i = 0; i < name.length(); i++) if (file.get(at + i) != name.charAt(i)) return false;
        return file.get(at + name.length()) == 0;
    }

    public boolean known() {
        return file != null;
    }

    /** How long all stops since the program began took together, in nanoseconds, or 0 when not known. */
    public long time() {
        return file == null ? 0 : file.getLong(reaching) + file.getLong(standing);
    }

    public long count() {
        return file == null ? 0 : file.getLong(count);
    }

    /** The mod whose profiler is running and asks Java for a stop again and again, or null. */
    public static String asker() {
        for (final Thread thread : Watcher.all()) if (thread != null && thread.getName().startsWith(SPARK)) return "spark";
        return null;
    }
}
