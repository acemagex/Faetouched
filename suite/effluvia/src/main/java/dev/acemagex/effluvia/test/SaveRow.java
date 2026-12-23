package dev.acemagex.effluvia.test;

import static dev.acemagex.effluvia.test.TestCommand.require;

import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.world.ChunkTables;
import dev.acemagex.effluvia.world.GasTable;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Two chunks whose tables are replaced on every tick. In the first, blocks and table change for 100 ticks, the server
 * saves everything, and the table alone changes for 100 more; then the chunk is let go, waited for until it is really
 * unloaded, loaded again and read. The second goes on changing until the server stops, for {@link #afterRestart} to read
 * on the next start.
 */
final class SaveRow implements Predicate<MinecraftServer> {

    private static final int UNLOADED = 340;
    private static final int LASTING = 400;
    private static final int Y = 180;
    private static final int CELLS = 256;
    private static final int WITH_BLOCKS = 100;
    private static final int TICKS = 200;
    private static final int UNLOAD_LIMIT = 20 * 90;

    private enum Stage { LOAD, WRITE, UNLOAD, LINGER, LASTING_ONLY }

    private Stage stage = Stage.LOAD;
    private int tick;
    private int waited;
    private LevelChunk before;

    @Override
    public boolean test(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        if (stage == Stage.LOAD) {
            level.setChunkForced(UNLOADED, UNLOADED, true);
            level.setChunkForced(LASTING, LASTING, true);
            if (level.shouldTickBlocksAt(spot(UNLOADED)) && level.shouldTickBlocksAt(spot(LASTING))) {
                stage = Stage.WRITE;
            }
            return false;
        }
        tick++;
        step(level, LASTING, tick, true);
        switch (stage) {
            case WRITE -> {
                step(level, UNLOADED, tick, tick <= WITH_BLOCKS);
                if (tick == WITH_BLOCKS) {
                    server.saveEverything(true, true, true);
                }
                if (tick == TICKS) {
                    before = level.getChunk(UNLOADED, UNLOADED);
                    level.setChunkForced(UNLOADED, UNLOADED, false);
                    stage = Stage.UNLOAD;
                }
            }
            case UNLOAD -> {
                if (level.getChunkSource().getChunkNow(UNLOADED, UNLOADED) == null) {
                    waited = 0;
                    stage = Stage.LINGER;
                } else if (waited++ > UNLOAD_LIMIT) {
                    TestCommand.say("save", s -> {
                        throw new IllegalStateException("the chunk never unloaded");
                    }, server);
                    stage = Stage.LASTING_ONLY;
                }
            }
            // A dropped chunk waits a while in memory, and asked for then it comes back unread.
            case LINGER -> {
                if (waited++ > 200) {
                    TestCommand.say("save", s -> {
                        final LevelChunk again = level.getChunk(UNLOADED, UNLOADED);
                        require(again != before, "the same chunk came back: it was never unloaded");
                        final int n = check(level, UNLOADED);
                        require(n == TICKS, "the table is from tick " + n + ", not " + TICKS);
                        require(layers(level, UNLOADED) == layersAt(WITH_BLOCKS), "the cloud holds " + layers(level, UNLOADED) + " layers");
                        return CELLS + " cells written on " + TICKS + " ticks came back from an unloaded chunk";
                    }, server);
                    before = null;
                    stage = Stage.LASTING_ONLY;
                }
            }
            default -> { }
        }
        return false;
    }

    static String afterRestart(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        final int first = check(level, UNLOADED);
        require(first == TICKS, "the unloaded chunk's table is from tick " + first + ", not " + TICKS);
        final int last = check(level, LASTING);
        require(last > TICKS, "the lasting chunk's table is from tick " + last);
        require(layers(level, LASTING) == layersAt(last), "the table is from tick " + last + " but the cloud holds " + layers(level, LASTING) + " layers");
        level.setChunkForced(LASTING, LASTING, false);
        return "both tables came through the restart, the second from tick " + last + " with its cloud";
    }

    private static BlockPos spot(final int chunk) {
        return new BlockPos(chunk * 16, Y, chunk * 16);
    }

    private static int layersAt(final int tick) {
        return tick % 8 + 1;
    }

    private static void step(final ServerLevel level, final int chunk, final int tick, final boolean block) {
        final int[] cells = new int[CELLS];
        final long[] due = new long[CELLS];
        for (int i = 0; i < CELLS; i++) {
            cells[i] = GasTable.cell(i & 15, Y, i >> 4);
            due[i] = tick * 1000L + i;
        }
        ChunkTables.write(level.getChunk(chunk, chunk), GasTable.of(cells, due));
        if (block) {
            level.setBlock(spot(chunk), TestClouds.SINKING.get().defaultBlockState().setValue(CloudBlock.LAYERS, layersAt(tick)), 18);
        }
    }

    /** The tick a chunk's table was written on; throws if its cells are not all from the same one. */
    private static int check(final ServerLevel level, final int chunk) {
        final GasTable table = ChunkTables.read(level.getChunk(chunk, chunk));
        require(table.size() == CELLS, "chunk " + chunk + " lists " + table.size() + " cells, not " + CELLS);
        final long tick = table.dueAt(0) / 1000;
        for (int i = 0; i < CELLS; i++) {
            require(table.due(GasTable.cell(i & 15, Y, i >> 4), -1) == tick * 1000 + i, "cell " + i + " is from another tick");
        }
        return (int) tick;
    }

    private static int layers(final ServerLevel level, final int chunk) {
        final BlockState state = level.getBlockState(spot(chunk));
        require(state.is(TestClouds.SINKING.get()), "the cloud is gone: " + state);
        return state.getValue(CloudBlock.LAYERS);
    }
}
