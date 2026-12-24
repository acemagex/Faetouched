package dev.acemagex.effluvia.gear;

import dev.acemagex.effluvia.engine.GasLevel;
import dev.acemagex.effluvia.engine.Reading;
import dev.acemagex.effluvia.world.ReadyBlocks;
import dev.acemagex.effluvia.world.Writes;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Reads the gas for the blocks that a sensor file names. Such a block is any mod's and has no tick for this, so each tick
 * looks through the block entities of a twentieth of the loaded chunks. Server thread only.
 */
public final class Sensing {

    /** Ticks in which every chunk has its turn once. */
    static final int ROUND = 20;
    /** Begin the keys a sensor's block entity keeps its last reading under, in its persistent data. */
    static final String MET = "effluvia:met/";
    static final String LAYERS = "effluvia:layers/";

    /** The loaded chunks of each level, by the tick of a round in which they have their turn. */
    private final Map<ServerLevel, List<LongOpenHashSet>> chunks = new HashMap<>();

    /** The rounds between two readings of a sensor that asks for one every so many ticks. */
    static int rounds(final int every) {
        return Math.max(1, Math.ceilDiv(every, ROUND));
    }

    public void loaded(final ServerLevel level, final ChunkPos chunk) {
        chunks.computeIfAbsent(level, l -> IntStream.range(0, ROUND).mapToObj(i -> new LongOpenHashSet()).toList())
                .get(turn(chunk.toLong())).add(chunk.toLong());
    }

    public void unloaded(final ServerLevel level, final ChunkPos chunk) {
        final List<LongOpenHashSet> of = chunks.get(level);
        if (of != null) {
            of.get(turn(chunk.toLong())).remove(chunk.toLong());
        }
    }

    public void forget(final Object level) {
        chunks.remove(level);
    }

    public void keepOnly(final Set<ServerLevel> levels) {
        chunks.keySet().retainAll(levels);
    }

    public void clear() {
        chunks.clear();
    }

    private static int turn(final long chunk) {
        return Math.floorMod(Long.hashCode(chunk), ROUND);
    }

    public void tick(final ServerLevel level, final GasLevel gas, final Gear gear, final long now) {
        if (gear.sensors().isEmpty() || !chunks.containsKey(level)) {
            return;
        }
        final List<BlockEntity> found = new ArrayList<>();
        for (final long at : chunks.get(level).get((int) (now % ROUND))) {
            final LevelChunk chunk = ReadyBlocks.ticks(level, at) ? level.getChunkSource().getChunkNow(ChunkPos.getX(at), ChunkPos.getZ(at)) : null;
            if (chunk != null) {
                for (final BlockEntity e : chunk.getBlockEntities().values()) {
                    if (gear.sensors().containsKey(e.getBlockState().getBlock())) {
                        found.add(e);
                    }
                }
            }
        }
        // Only now: what a changed block sets off may add or take block entities.
        for (final BlockEntity e : found) {
            for (final Gear.Sensor s : gear.sensors().getOrDefault(e.getBlockState().getBlock(), List.of())) {
                if (!e.isRemoved() && now / ROUND % s.rounds() == 0) {
                    read(level, gas, e, s, now);
                }
            }
        }
    }

    private static void read(final ServerLevel level, final GasLevel gas, final BlockEntity e, final Gear.Sensor s, final long now) {
        final BlockPos pos = e.getBlockPos();
        final Reading r = Reading.take(gas, pos.getX(), pos.getY(), pos.getZ(), s.ask(), now);
        final CompoundTag data = e.getPersistentData();
        if (!data.contains(MET + s.id()) || data.getBoolean(MET + s.id()) != r.met() || data.getInt(LAYERS + s.id()) != r.layers()) {
            data.putBoolean(MET + s.id(), r.met());
            data.putInt(LAYERS + s.id(), r.layers());
            e.setChanged();
        }
        final BlockState state = level.getBlockState(pos);
        if (s.property() != null && state.getBlock().getStateDefinition().getProperty(s.property()) instanceof final BooleanProperty shows
                && state.getValue(shows) != r.met()) {
            Writes.set(level, pos, state.setValue(shows, r.met()), Block.UPDATE_ALL);
        }
    }
}
