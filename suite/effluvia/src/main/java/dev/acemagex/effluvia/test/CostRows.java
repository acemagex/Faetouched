package dev.acemagex.effluvia.test;

import static dev.acemagex.effluvia.test.TestCommand.require;

import dev.acemagex.effluvia.engine.Pos;
import dev.acemagex.effluvia.world.ChunkTables;
import dev.acemagex.effluvia.world.GasTable;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMaps;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;

/** What moves and tables cost on the server thread. The rows print times and judge none of them. */
final class CostRows {

    private static final int MOVES = 1000;
    private static final int WARM = 20;
    private static final int ROUNDS = 21;

    private CostRows() {
    }

    /**
     * 1,000 moves of a cloud one cell on (the cell it leaves becomes air, the cell it enters becomes the cloud), then 1,000
     * changes of layers alone. With no player near, so nothing is sent; light is worked out on another thread.
     */
    static String moves(final MinecraftServer server, final Block block) {
        final BlockState cloud = block.defaultBlockState();
        require(cloud.hasProperty(BlockStateProperties.LAYERS), block + " has no layers");
        final ServerLevel level = server.overworld();
        final BlockState air = Blocks.AIR.defaultBlockState();
        final BlockPos base = new BlockPos(CloudRows.CHUNK * 16, 220, CloudRows.CHUNK * 16);
        final BlockPos[] path = new BlockPos[196];
        for (int i = 0; i < path.length; i++) {
            path[i] = base.offset(1 + i % 14, 0, 1 + i / 14);
        }
        final long[] move = new long[ROUNDS];
        final long[] layers = new long[ROUNDS];
        for (int round = -WARM; round < ROUNDS; round++) {
            level.setBlock(path[0], cloud, 3);
            long start = System.nanoTime();
            for (int i = 0; i < MOVES; i++) {
                level.setBlock(path[i % path.length], air, 3);
                level.setBlock(path[(i + 1) % path.length], cloud, 3);
            }
            final long moved = System.nanoTime() - start;
            final BlockPos last = path[MOVES % path.length];
            start = System.nanoTime();
            for (int i = 0; i < MOVES; i++) {
                level.setBlock(last, cloud.setValue(BlockStateProperties.LAYERS, 2 + i % 7), 18);
            }
            final long changed = System.nanoTime() - start;
            level.setBlock(last, air, 3);
            if (round >= 0) {
                move[round] = moved;
                layers[round] = changed;
            }
        }
        return String.format(Locale.ROOT, "%s: 1,000 moves %s, 1,000 layer changes %s", block, times(move), times(layers));
    }

    /** Replacing a chunk's whole table, and turning one into what is saved, for a small, a large and a full-layer cloud. */
    static String tables(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        final LevelChunk chunk = level.getChunk(CloudRows.CHUNK, CloudRows.CHUNK);
        final StringBuilder said = new StringBuilder();
        for (final int size : new int[] {64, 512, 4096}) {
            final long[] places = new long[size];
            final Long2LongOpenHashMap waiting = new Long2LongOpenHashMap();
            for (int i = 0; i < size; i++) {
                places[i] = Pos.of((CloudRows.CHUNK << 4) + (i & 15), 64 + (i >> 8), (CloudRows.CHUNK << 4) + (i >> 4 & 15));
                waiting.put(places[i], i);
            }
            final long[] write = new long[ROUNDS];
            final long[] save = new long[ROUNDS];
            for (int round = -WARM * 20; round < ROUNDS; round++) {
                waiting.addTo(places[0], 1);
                long start = System.nanoTime();
                ChunkTables.write(chunk, GasTable.of(waiting, Long2ObjectMaps.emptyMap()));
                final long wrote = System.nanoTime() - start;
                start = System.nanoTime();
                final Tag tag = GasTable.CODEC.encodeStart(NbtOps.INSTANCE, ChunkTables.read(chunk)).getOrThrow();
                final long saved = System.nanoTime() - start;
                require(tag.sizeInBytes() > size, "an empty save");
                if (round >= 0) {
                    write[round] = wrote;
                    save[round] = saved;
                }
            }
            said.append(size).append(" cells, all graded: replaced in ").append(times(graded(chunk, size))).append("; ");
            said.append(size).append(" cells: replaced in ").append(times(write)).append(", saved form in ").append(times(save)).append("; ");
        }
        ChunkTables.write(chunk, GasTable.EMPTY);
        return said.toString();
    }

    /** One cell that waits and changes, among so many at rest that carry one of eight values. */
    private static long[] graded(final LevelChunk chunk, final int size) {
        final Long2ObjectOpenHashMap<Object> grades = new Long2ObjectOpenHashMap<>();
        for (int i = 0; i < size; i++) {
            grades.put(Pos.of((CloudRows.CHUNK << 4) + (i & 15), 64 + (i >> 8), (CloudRows.CHUNK << 4) + (i >> 4 & 15)), "value " + i % 8);
        }
        final Long2LongOpenHashMap waiting = new Long2LongOpenHashMap();
        final long[] write = new long[ROUNDS];
        for (int round = -WARM * 20; round < ROUNDS; round++) {
            waiting.put(Pos.of(CloudRows.CHUNK << 4, 64, CloudRows.CHUNK << 4), round);
            final long start = System.nanoTime();
            ChunkTables.write(chunk, GasTable.of(waiting, grades));
            if (round >= 0) {
                write[round] = System.nanoTime() - start;
            }
        }
        ChunkTables.write(chunk, GasTable.EMPTY);
        return write;
    }

    private static String times(final long[] nanos) {
        Arrays.sort(nanos);
        return String.format(Locale.ROOT, "%.1f us (%.1f to %.1f)", nanos[nanos.length / 2] / 1e3, nanos[0] / 1e3, nanos[nanos.length - 1] / 1e3);
    }
}
