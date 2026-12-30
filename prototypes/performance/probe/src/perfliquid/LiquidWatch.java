package perfliquid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.material.Fluid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Says why a liquid made the server wait for land: which liquid tick was running, which chunk it asked for, how far that is from
 * its own, and how its own chunk and the eight around it stood at that moment. Also how much of the liquid ticks run farther from
 * every player than the simulation distance. Server thread only; it reads and never changes anything.
 */
public final class LiquidWatch {
    private LiquidWatch() {
    }

    private static final Logger LOG = LoggerFactory.getLogger("perfliquid");
    /** A wait shorter than this is counted and not written out. */
    private static final long SLOW = 5_000_000;
    private static final int SUMMARY_TICKS = 400;

    private static Thread server;
    // the liquid tick from the tick list that is running
    private static ServerLevel tickLevel;
    private static BlockPos tickPos;
    private static Fluid tickFluid;
    private static long tickStart, waitedInTick;
    // the liquid's look at its neighbours that is running (a neighbour update or a new block)
    private static BlockPos lookPos;
    private static int lookDepth, reactions;
    // the outermost chunk request made inside either
    private static int depth;
    private static long asked;
    private static String seen;
    // totals since the start
    private static long ticks, tickNs, farTicks, farNs, waits, waitNs, missing, serverTicks, serverNs, serverStart;

    private static boolean here() {
        return Thread.currentThread() == server;
    }

    public static void serverTickStart() {
        server = Thread.currentThread();
        serverStart = System.nanoTime();
        // a tick that ended in an error would leave these behind
        tickPos = null;
        lookDepth = 0;
        depth = 0;
    }

    public static void serverTickEnd() {
        serverNs += System.nanoTime() - serverStart;
        if (++serverTicks % SUMMARY_TICKS == 0) summary();
    }

    public static void summary() {
        LOG.info("totals serverTicks={} serverMs={} liquidTicks={} liquidMsWithoutWaits={} farLiquidTicks={} farLiquidMsWithoutWaits={} requestsForMissingLand={} waits={} waitMs={}",
                serverTicks, serverNs / 1_000_000, ticks, tickNs / 1_000_000, farTicks, farNs / 1_000_000, missing, waits, waitNs / 1_000_000);
    }

    public static void tickHead(ServerLevel level, BlockPos pos, Fluid fluid) {
        if (!here()) return;
        tickLevel = level;
        tickPos = pos.immutable();
        tickFluid = fluid;
        reactions = 0;
        waitedInTick = 0;
        tickStart = System.nanoTime();
    }

    public static void tickEnd() {
        if (!here() || tickPos == null) return;
        long ns = System.nanoTime() - tickStart - waitedInTick;
        ticks++;
        tickNs += ns;
        if (chunksFromPlayer(tickLevel, tickPos) > tickLevel.getServer().getPlayerList().getSimulationDistance()) {
            farTicks++;
            farNs += ns;
        }
        tickPos = null;
    }

    public static void lookHead(BlockPos pos) {
        if (!here()) return;
        if (lookDepth++ == 0) lookPos = pos.immutable();
    }

    public static void lookEnd(boolean reacted) {
        if (!here() || lookDepth == 0) return;
        lookDepth--;
        if (reacted) reactions++;
    }

    public static void askHead(ServerChunkCache cache, int x, int z, boolean create) {
        if (!here() || tickPos == null && lookDepth == 0) return;
        if (depth++ > 0) return;
        seen = null;
        asked = System.nanoTime();
        if (create && cache.getChunkNow(x, z) == null) {
            missing++;
            seen = describe(cache, x, z);
        }
    }

    public static void askEnd() {
        if (!here() || depth == 0) return;
        if (--depth > 0) return;
        long ns = System.nanoTime() - asked;
        if (ns < SLOW) return;
        waits++;
        waitNs += ns;
        waitedInTick += ns;
        LOG.info("wait ms={} {}", String.format(java.util.Locale.ROOT, "%.1f", ns / 1e6), seen == null ? "for land that getChunkNow had" : seen);
    }

    private static String describe(ServerChunkCache cache, int x, int z) {
        BlockPos from = tickPos != null ? tickPos : lookPos;
        int cx = from.getX() >> 4, cz = from.getZ() >> 4;
        StringBuilder s = new StringBuilder();
        s.append("from=").append(tickPos != null ? "tick-list" : "update-outside-a-liquid-tick");
        if (tickPos != null) s.append(" liquid=").append(BuiltInRegistries.FLUID.getKey(tickFluid));
        s.append(" at=").append(from.getX()).append(',').append(from.getY()).append(',').append(from.getZ());
        if (lookDepth > 0) {
            s.append(" lookingFrom=").append(lookPos.getX()).append(',').append(lookPos.getY()).append(',').append(lookPos.getZ());
        }
        s.append(" reactionsBefore=").append(reactions);
        s.append(" chunk=").append(cx).append(',').append(cz).append(" wanted=").append(x).append(',').append(z);
        s.append(" wantedOffset=").append(x - cx).append(',').append(z - cz);
        s.append(" chunksFromPlayer=").append(chunksFromPlayer(cache.level, from));
        s.append(" wantedState=").append(state(cache, x, z));
        s.append(" around=");
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                s.append('[').append(dx).append(',').append(dz).append(' ').append(state(cache, cx + dx, cz + dz)).append(']');
            }
        }
        return s.toString();
    }

    /** full: the chunk can be read without waiting. level: its ticket level (31 entity, 32 block ticking, 33 full). */
    private static String state(ServerChunkCache cache, int x, int z) {
        long key = ChunkPos.asLong(x, z);
        ChunkHolder holder = ((Holders) cache).perfliquid$holder(key);
        return "full=" + (cache.getChunkNow(x, z) != null ? 'y' : 'n') + ",level=" + (holder == null ? "none" : String.valueOf(holder.getTicketLevel()))
                + ",ticking=" + (cache.isPositionTicking(key) ? 'y' : 'n');
    }

    private static int chunksFromPlayer(ServerLevel level, BlockPos pos) {
        int best = Integer.MAX_VALUE;
        for (ServerPlayer p : level.players()) {
            ChunkPos at = p.chunkPosition();
            best = Math.min(best, Math.max(Math.abs(at.x - (pos.getX() >> 4)), Math.abs(at.z - (pos.getZ() >> 4))));
        }
        return best;
    }
}
