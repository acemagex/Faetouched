package net.faetouched.fixes.fix.zombieawareness;

import java.util.concurrent.atomic.AtomicLong;

import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fix {@code zombieawareness_no_chunk_wait}. Zombie Awareness 1.21.0-1.13.2 puts a waypoint for wandering hordes at
 * a random spot up to 64 blocks from a player, and asks the game for the ground height there. {@code Level.getHeight}
 * and {@code Level.isLoaded} both go by {@code ServerChunkCache.hasChunk}, which answers from the chunk's ticket
 * level: land that is ordered but still being made counts as there, and reading it then holds the server thread until
 * it is made. In new land that was up to 1.9 s (measured 2026-12-26).
 *
 * <p>{@link #there} asks whether the chunk is made, with {@code getChunkNow}, which never waits. The mod is told such
 * land isn't there, the answer it already gets for land nobody has ordered, and leaves it out: no waypoint, no scent,
 * no light to walk to, this time. Off the server thread {@code getChunkNow} answers null too, so nothing is read
 * from there either, where reading would have held that thread until the server thread fetched the chunk.
 */
public final class NoChunkWait {

    private static final Logger LOG = LoggerFactory.getLogger("faetouched_fixes");

    /** Looks left out where the game would have waited; the log names the count each time it doubles. */
    private static final AtomicLong LEFT_OUT = new AtomicLong();

    private NoChunkWait() {
    }

    /** Whether the land at these block coordinates can be read without waiting. A client's land always can. */
    public static boolean there(Level level, int blockX, int blockZ) {
        if (!(level instanceof ServerLevel server)) {
            return true;
        }
        final int x = SectionPos.blockToSectionCoord(blockX);
        final int z = SectionPos.blockToSectionCoord(blockZ);
        if (server.getChunkSource().getChunkNow(x, z) != null) {
            return true;
        }
        if (server.getChunkSource().hasChunk(x, z)) {
            final long count = LEFT_OUT.incrementAndGet();
            if (Long.bitCount(count) == 1) {
                LOG.info("Zombie Awareness looked at land that is still being made; it was left out rather than "
                        + "waited for ({} so far)", count);
            }
        }
        return false;
    }
}
