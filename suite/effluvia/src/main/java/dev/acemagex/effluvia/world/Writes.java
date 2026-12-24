package dev.acemagex.effluvia.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.effluvia.cloud.Wakes;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;

/**
 * The engine's block writes. They wake no cloud, and a block of another mod that throws when it is told of a change beside
 * it does not stop the gas, or the server. Server thread only.
 */
public final class Writes {

    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<String> WARNED = new HashSet<>();

    private Writes() {
    }

    /** @return whether the world took the write */
    public static boolean set(final ServerLevel level, final BlockPos pos, final BlockState state, final int flags) {
        return Wakes.quietly(() -> {
            final BlockState before = level.getBlockState(pos);
            try {
                return level.setBlock(pos, state, flags);
            } catch (final RuntimeException | LinkageError e) {
                warnOnce("a block beside changed gas", pos, e);
                // The write itself comes before anything beside it is told, and one told earlier may have taken some of the gas.
                return level.getBlockState(pos) != before;
            }
        });
    }

    /** Does something in which another mod's code may run, and goes on if that throws. */
    static void guarded(final String what, final BlockPos pos, final Runnable work) {
        try {
            work.run();
        } catch (final RuntimeException | LinkageError thrown) {
            warnOnce(what, pos, thrown);
        }
    }

    private static void warnOnce(final String what, final BlockPos pos, final Throwable e) {
        if (WARNED.add(cause(e))) {
            LOG.warn("{} failed at {}; this is said once", what, pos.toShortString(), e);
        }
    }

    /** Where it was first thrown. The game wraps what a neighbour throws, always in the same place, so the wrapper tells nothing. */
    static String cause(final Throwable e) {
        Throwable first = e;
        while (first.getCause() != null) {
            first = first.getCause();
        }
        final StackTraceElement[] from = first.getStackTrace();
        return first.getClass().getName() + (from.length == 0 ? "" : from[0]);
    }
}
