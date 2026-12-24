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
final class Writes {

    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<String> WARNED = new HashSet<>();

    private Writes() {
    }

    /** @return whether the world took the write */
    static boolean set(final ServerLevel level, final BlockPos pos, final BlockState state, final int flags) {
        return Wakes.quietly(() -> {
            try {
                return level.setBlock(pos, state, flags);
            } catch (final RuntimeException e) {
                warnOnce("a block beside changed gas", pos, e);
                // The write itself comes before anything beside it is told.
                return level.getBlockState(pos) == state;
            }
        });
    }

    /** Said once for each place in the code that throws. */
    static void warnOnce(final String what, final BlockPos pos, final RuntimeException e) {
        final StackTraceElement[] from = e.getStackTrace();
        if (WARNED.add(e.getClass().getName() + (from.length == 0 ? "" : from[0]))) {
            LOG.warn("{} failed at {}; this is said once", what, pos.toShortString(), e);
        }
    }
}
