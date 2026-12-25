package dev.acemagex.effluvia.cloud;

import java.util.Objects;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;

/**
 * Where clouds send their wakes. The engine's own writes are made through {@link #quietly}, so a move does not wake the
 * cells it writes a second time: the engine wakes what a move touches by its own rules.
 */
public final class Wakes {

    private static volatile WakeSink sink = WakeSink.NONE;
    private static volatile WakeSink gone = WakeSink.NONE;
    /** Read and written on the server thread only. */
    private static boolean quiet;

    private Wakes() {
    }

    /** @return where they went until now */
    public static WakeSink sink(final WakeSink s) {
        final WakeSink before = sink;
        sink = Objects.requireNonNull(s);
        return before;
    }

    /** Where it is told that something other than the engine took a cloud away. */
    public static void goneSink(final WakeSink s) {
        gone = Objects.requireNonNull(s);
    }

    static void wake(final Level level, final BlockPos pos) {
        if (level instanceof ServerLevel server && server.getServer().isSameThread() && !quiet) {
            sink.wake(server, pos.immutable());
        }
    }

    static void gone(final Level level, final BlockPos pos) {
        if (level instanceof ServerLevel server && server.getServer().isSameThread() && !quiet) {
            gone.wake(server, pos.immutable());
        }
    }

    /** Runs one engine write with wakes off. */
    public static boolean quietly(final BooleanSupplier write) {
        final boolean before = quiet;
        quiet = true;
        try {
            return write.getAsBoolean();
        } finally {
            quiet = before;
        }
    }
}
