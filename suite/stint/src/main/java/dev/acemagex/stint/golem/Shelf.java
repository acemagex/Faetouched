package dev.acemagex.stint.golem;

import com.mojang.logging.LogUtils;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintRecording;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;

/**
 * The world's recordings, one file each ({@code <world>/data/stint/recordings/<id>.dat}): too large for an item, and never sent to or taken from
 * a client. Read and written away from the server's thread; asked on it only.
 */
public final class Shelf {

    private static final Logger LOG = LogUtils.getLogger();
    private static Shelf current;

    private final MinecraftServer server;
    private final Path folder;
    /** One thread: a file is written before it is read or thrown away. */
    private final ExecutorService clerk = Executors.newSingleThreadExecutor(r -> {
        final Thread t = new Thread(r, "Stint recordings");
        t.setDaemon(true);
        return t;
    });
    /** What golems use now, once in memory however many of them do. */
    private final Map<UUID, WeakReference<StintRecording>> known = new HashMap<>();
    private final Map<UUID, CompletableFuture<Optional<StintRecording>>> coming = new HashMap<>();
    private CompletableFuture<Void> last = CompletableFuture.completedFuture(null);

    private Shelf(final MinecraftServer server) {
        this.server = server;
        this.folder = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("stint").resolve("recordings");
    }

    public static Shelf of(final MinecraftServer server) {
        if (current == null || current.server != server) {
            close();
            current = new Shelf(server);
        }
        return current;
    }

    /** Waits for what is being written, so that no save holds an item without its file. */
    public static void settle() {
        if (current != null) current.last.join();
    }

    public static void close() {
        if (current == null) return;
        final Shelf old = current;
        current = null;
        old.clerk.shutdown();
        try {
            if (!old.clerk.awaitTermination(30, TimeUnit.SECONDS)) LOG.error("Stint: recordings were still being written after 30 seconds");
        } catch (final InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private Path file(final UUID id) {
        return folder.resolve(id + ".dat");
    }

    public void put(final UUID id, final StintRecording rec) {
        known.put(id, new WeakReference<>(rec));
        last = CompletableFuture.runAsync(() -> {
            try {
                write(file(id), rec);
            } catch (final IOException | RuntimeException e) {
                LOG.error("Stint: the recording {} could not be written: {}", id, e.toString());
            }
        }, clerk);
    }

    /** One that nobody kept. */
    void forget(final UUID id) {
        known.remove(id);
        last = CompletableFuture.runAsync(() -> {
            try {
                Files.deleteIfExists(file(id));
            } catch (final IOException e) {
                LOG.warn("Stint: the recording {} could not be thrown away: {}", id, e.toString());
            }
        }, clerk);
    }

    /** The recording, once it is there: empty inside when its file is missing or cannot be read. */
    public CompletableFuture<Optional<StintRecording>> get(final UUID id) {
        final StintRecording has = Optional.ofNullable(known.get(id)).map(WeakReference::get).orElse(null);
        if (has != null) return CompletableFuture.completedFuture(Optional.of(has));
        return coming.computeIfAbsent(id, k -> {
            final CompletableFuture<Optional<StintRecording>> read = CompletableFuture.supplyAsync(() -> read(file(k)), clerk);
            read.thenAcceptAsync(r -> {
                coming.remove(k);
                r.ifPresent(rec -> known.put(k, new WeakReference<>(rec)));
            }, server);
            return read;
        });
    }

    static void write(final Path file, final StintRecording rec) throws IOException {
        final CompoundTag out = new CompoundTag();
        out.put("recording", StintApi.recordings().codec().encodeStart(NbtOps.INSTANCE, rec).getOrThrow());
        Files.createDirectories(file.getParent());
        final Path half = file.resolveSibling(file.getFileName() + ".new");
        NbtIo.writeCompressed(out, half);
        Files.move(half, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    private static Optional<StintRecording> read(final Path file) {
        if (!Files.exists(file)) return Optional.empty();
        try {
            final CompoundTag in = NbtIo.readCompressed(file, NbtAccounter.create(64L << 20));
            return Optional.of(StintApi.recordings().codec().parse(NbtOps.INSTANCE, in.get("recording")).getOrThrow());
        } catch (final IOException | RuntimeException e) {
            LOG.error("Stint: the recording {} cannot be read: {}", file.getFileName(), e.toString());
            return Optional.empty();
        }
    }
}
