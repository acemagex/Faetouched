package net.faetouched.fixes.fix.neoforge;

import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidInteractionRegistry;
import net.neoforged.neoforge.fluids.FluidType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fix {@code neoforge_edge_reactions}. Lava that turns to stone updates its neighbours, the next lava reacts, and the
 * game runs the whole chain within one tick ({@code CollectingNeighborUpdater} loops, up to a million updates). Where
 * new land holds water against lava that has not reacted yet, one water tick can run such a chain for several chunks,
 * into land that isn't made: each block read there holds the server until it is (seconds in one tick, 2026-12-29).
 *
 * <p>{@link #putOff} stops the chain where the next block lies in a chunk that {@code getChunkNow} does not have. The
 * liquid stays as it is and gets a scheduled block tick. The game saves that tick with the chunk and runs it only once
 * the chunk ticks blocks, which needs all eight chunks around it: {@link #onTick} then does what the put-off
 * neighbour update would have done. No liquid moves meanwhile: a chunk that holds a block beside this one also borders
 * the unmade chunk, so it does not tick either, and block ticks run before fluid ticks.
 */
public final class EdgeReaction {

    private static final Logger LOG = LoggerFactory.getLogger("faetouched_fixes");

    /** Reactions put off; the log names the count each time it doubles. */
    private static final AtomicLong PUT_OFF = new AtomicLong();

    private EdgeReaction() {
    }

    /** Whether the chunk at these chunk coordinates can be read without waiting. */
    @FunctionalInterface
    public interface Made {
        boolean at(int chunkX, int chunkZ);
    }

    /** Whether a block lies on the edge of its chunk, so that a block beside it lies in another. */
    public static boolean onChunkEdge(int blockX, int blockZ) {
        final int x = blockX & 15;
        final int z = blockZ & 15;
        return x == 0 || x == 15 || z == 0 || z == 15;
    }

    /** Whether a block east, west, north or south of this one lies in a chunk that isn't made. */
    public static boolean besideUnmadeLand(int blockX, int blockZ, Made made) {
        final int chunkX = blockX >> 4;
        final int chunkZ = blockZ >> 4;
        final int x = blockX & 15;
        final int z = blockZ & 15;
        return x == 0 && !made.at(chunkX - 1, chunkZ) || x == 15 && !made.at(chunkX + 1, chunkZ)
                || z == 0 && !made.at(chunkX, chunkZ - 1) || z == 15 && !made.at(chunkX, chunkZ + 1);
    }

    /**
     * Whether the look for a reaction of the liquid here is put off to a later tick. Off the server thread nothing is
     * put off: there {@code getChunkNow} answers null for every chunk.
     *
     * @param reacting the fluid types that have a reaction in NeoForge's registry
     */
    public static boolean putOff(Level level, BlockPos pos, Set<FluidType> reacting) {
        // most blocks lie inside their chunk, where nothing is asked
        if (!onChunkEdge(pos.getX(), pos.getZ()) || !(level instanceof ServerLevel server)
                || !server.getServer().isSameThread()) {
            return false;
        }
        final ServerChunkCache land = server.getChunkSource();
        if (!besideUnmadeLand(pos.getX(), pos.getZ(), (x, z) -> land.getChunkNow(x, z) != null)) {
            return false;
        }
        final BlockState state = server.getBlockState(pos);
        if (!(state.getBlock() instanceof LiquidBlock) || !reacting.contains(state.getFluidState().getFluidType())) {
            return false;
        }
        server.scheduleTick(pos, state.getBlock(), 1);
        // a tick alone does not mark its chunk for saving: without this, a spot still pending could be lost
        server.getChunkAt(pos).setUnsaved(true);
        final long count = PUT_OFF.incrementAndGet();
        if (Long.bitCount(count) == 1) {
            LOG.info("A liquid's reaction beside land that is not made yet was put off until it is ({} so far)", count);
        }
        return true;
    }

    /** The put-off neighbour update, as {@code LiquidBlock.neighborChanged} does it. */
    public static void onTick(ServerLevel level, BlockPos pos, Set<FluidType> reacting) {
        final BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof LiquidBlock) || !reacting.contains(state.getFluidState().getFluidType())
                || FluidInteractionRegistry.canInteract(level, pos)) {
            return;
        }
        final Fluid fluid = state.getFluidState().getType();
        level.scheduleTick(pos, fluid, fluid.getTickDelay(level));
    }
}
