package dev.acemagex.lode.api;

import java.util.List;
import java.util.Objects;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Reading what Lode placed (sketch section 8). Server side. A prospecting system attaches here: it reads the records of
 * the chunks round a player.
 */
public final class LodeApi {

    /** Lode's side of this api. Only Lode implements it, once, at startup. */
    public interface Backend {
        List<VeinRecord> veinsIn(LevelChunk chunk);

        boolean pending(LevelChunk chunk);

        GeneratorStats stats();
    }

    private static volatile Backend backend;

    private LodeApi() {
    }

    /** Lode's own startup hands its backend over here; a second call is refused. */
    public static void install(final Backend b) {
        if (backend != null) {
            throw new IllegalStateException("Lode's backend is already installed");
        }
        backend = Objects.requireNonNull(b);
    }

    private static Backend backend() {
        final Backend b = backend;
        if (b == null) {
            throw new IllegalStateException("Lode is not loaded yet");
        }
        return b;
    }

    /** The veins Lode placed in this chunk when it was made, in order; empty for a chunk with none or made before Lode. */
    public static List<VeinRecord> veinsIn(final LevelChunk chunk) {
        return backend().veinsIn(chunk);
    }

    /** True while the chunk carries the mark of a placement still to finish. */
    public static boolean pending(final LevelChunk chunk) {
        return backend().pending(chunk);
    }

    /** The generator's numbers since the server started. */
    public static GeneratorStats stats() {
        return backend().stats();
    }
}
