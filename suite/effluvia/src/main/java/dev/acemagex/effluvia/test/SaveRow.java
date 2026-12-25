package dev.acemagex.effluvia.test;

import static dev.acemagex.effluvia.test.TestCommand.require;

import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.engine.GasLevel;
import dev.acemagex.effluvia.world.ChunkTables;
import dev.acemagex.effluvia.world.GasService;
import dev.acemagex.effluvia.world.GasTable;
import dev.acemagex.effluvia.world.Gradings;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Two chunks in which one more cell waits, far ahead, on every tick. In the first, a cloud's layers change too for 100
 * ticks, the server saves everything, and only the queue grows for 100 more; then the chunk is let go, waited for until it
 * is really unloaded, loaded again and read. The cloud in it was due while the chunk was away: it must move at once when
 * the chunk ticks again. The second goes on until the server stops, for {@link #afterRestart} to read on the next start.
 */
final class SaveRow implements Predicate<MinecraftServer> {

    private static final int UNLOADED = 340;
    private static final int LASTING = 400;
    private static final int Y = 180;
    /** The value of both clouds. */
    private static final int PERCENT = 40;
    private static final int CELLS = 256;
    private static final int WITH_BLOCKS = 100;
    private static final int TICKS = 200;
    private static final int UNLOAD_LIMIT = 20 * 90;
    /** So far ahead that nothing here comes due, and not so far that the queue brings it nearer. */
    private static final int AHEAD = 20000;
    /** Ticks after the start at which the first chunk's cloud is due: once the chunk has been let go. */
    private static final int CLOUD_DUE = 260;

    private enum Stage { LOAD, WRITE, UNLOAD, LINGER, MOVE, LASTING_ONLY }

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
            if (ticks(level, UNLOADED) && ticks(level, LASTING)) {
                stage = Stage.WRITE;
                // Before the clouds are placed: a cell that waits keeps its place.
                wake(level, UNLOADED, 0, CLOUD_DUE);
                wake(level, LASTING, 0, AHEAD);
            }
            return false;
        }
        tick++;
        step(level, LASTING, tick, true);
        try {
            go(server, level);
        } catch (final RuntimeException e) {
            TestCommand.say("save", s -> {
                throw e;
            }, server);
            stage = Stage.LASTING_ONLY;
        }
        return false;
    }

    private void go(final MinecraftServer server, final ServerLevel level) {
        switch (stage) {
            case WRITE -> {
                step(level, UNLOADED, tick, tick <= WITH_BLOCKS);
                if (tick == WITH_BLOCKS) {
                    server.saveEverything(true, true, true);
                }
                // One tick later, for the last cell to be written into the table.
                if (tick == TICKS + 1) {
                    before = level.getChunk(UNLOADED, UNLOADED);
                    level.setChunkForced(UNLOADED, UNLOADED, false);
                    stage = Stage.UNLOAD;
                }
            }
            case UNLOAD -> {
                if (level.getChunkSource().getChunkNow(UNLOADED, UNLOADED) == null) {
                    waited = 0;
                    stage = Stage.LINGER;
                } else {
                    require(waited++ < UNLOAD_LIMIT, "the chunk never unloaded");
                }
            }
            // A dropped chunk waits a while in memory, and asked for then it comes back unread.
            case LINGER -> {
                if (waited++ > 200) {
                    require(gas(level).dueAt(UNLOADED * 16, Y, UNLOADED * 16, -1) == -1, "the queue still holds cells of an unloaded chunk");
                    final LevelChunk again = level.getChunk(UNLOADED, UNLOADED);
                    require(again != before, "the same chunk came back: it was never unloaded");
                    before = null;
                    final int n = check(level, UNLOADED);
                    require(n == TICKS, "the table is from tick " + n + ", not " + TICKS);
                    require(layers(level, UNLOADED) == layersAt(WITH_BLOCKS), "the cloud holds " + layers(level, UNLOADED) + " layers");
                    level.setChunkForced(UNLOADED, UNLOADED, true);
                    waited = 0;
                    stage = Stage.MOVE;
                }
            }
            case MOVE -> {
                if (!ticks(level, UNLOADED)) {
                    require(waited++ < UNLOAD_LIMIT, "the chunk never ticked again");
                } else if (level.getBlockState(spot(UNLOADED)).isAir()) {
                    level.setChunkForced(UNLOADED, UNLOADED, false);
                    TestCommand.say("save", s -> TICKS + " cells that began to wait on " + TICKS
                            + " ticks came back from an unloaded chunk, and its cloud moved at once", server);
                    stage = Stage.LASTING_ONLY;
                } else {
                    waited = Math.max(waited, UNLOAD_LIMIT - 5);
                    require(waited++ < UNLOAD_LIMIT, "the chunk ticks again and its cloud, long due, does not move");
                }
            }
            default -> { }
        }
    }

    /** The last a server does before it saves: what waits by then must come through as well. Told before the service is. */
    static void stopping(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        final BlockPos last = spot(LASTING).above();
        if (ticks(level, LASTING)) {
            gas(level).wake(last.getX(), last.getY(), last.getZ(), level.getGameTime() + AHEAD);
        }
    }

    static String afterRestart(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        final int first = check(level, UNLOADED);
        require(first == TICKS, "the unloaded chunk's table is from tick " + first + ", not " + TICKS);
        final int last = check(level, LASTING);
        require(last > TICKS, "the lasting chunk's table is from tick " + last);
        layers(level, LASTING);
        final BlockPos late = spot(LASTING).above();
        require(gas(level).dueAt(late.getX(), late.getY(), late.getZ(), -1) != -1, "the cell woken as the server stopped is lost");
        level.setChunkForced(LASTING, LASTING, false);
        return "both tables came through the restart and their cells wait again, the second's from tick " + last + " with its cloud";
    }

    private static boolean ticks(final ServerLevel level, final int chunk) {
        return level.getChunkSource().isPositionTicking(ChunkPos.asLong(chunk, chunk));
    }

    private static GasLevel gas(final ServerLevel level) {
        return GasService.INSTANCE.of(level);
    }

    /** The place of cell {@code i} of the row's plane; the cloud is at 0. */
    private static BlockPos place(final int chunk, final int i) {
        return new BlockPos(chunk * 16 + (i & 15), Y, chunk * 16 + (i >> 4));
    }

    private static BlockPos spot(final int chunk) {
        return place(chunk, 0);
    }

    private static int layersAt(final int tick) {
        return tick % 8 + 1;
    }

    private static void wake(final ServerLevel level, final int chunk, final int i, final int ahead) {
        final BlockPos pos = place(chunk, i);
        gas(level).wake(pos.getX(), pos.getY(), pos.getZ(), level.getGameTime() + ahead);
    }

    private static void step(final ServerLevel level, final int chunk, final int tick, final boolean block) {
        if (tick < CELLS && (chunk == LASTING || tick <= TICKS)) {
            wake(level, chunk, tick, AHEAD);
        }
        if (block) {
            level.setBlock(spot(chunk), TestClouds.SINKING.get().defaultBlockState().setValue(CloudBlock.LAYERS, layersAt(tick)), 18);
            gas(level).restoreGrade(spot(chunk).asLong(), TestValues.grade(Fluids.LAVA, PERCENT));
        }
    }

    /** The tick a chunk's table was written on, which is the number of its last cell; the cells before it must all be there, and wait. */
    private static int check(final ServerLevel level, final int chunk) {
        final GasTable table = ChunkTables.read(level.getChunk(chunk, chunk));
        int last = 0;
        for (int i = 1; i < CELLS; i++) {
            final BlockPos pos = place(chunk, i);
            final long due = table.due(GasTable.cell(pos.getX(), Y, pos.getZ()), -1);
            if (due < 0) {
                continue;
            }
            require(i == last + 1, "chunk " + chunk + " lists cell " + i + " but not the one before it");
            require(gas(level).dueAt(pos.getX(), Y, pos.getZ(), -1) == due, "cell " + i + " of chunk " + chunk + " is listed as due at " + due
                    + ", and the queue says " + gas(level).dueAt(pos.getX(), Y, pos.getZ(), -1));
            last = i;
        }
        return last;
    }

    private static int layers(final ServerLevel level, final int chunk) {
        final BlockState state = level.getBlockState(spot(chunk));
        require(state.is(TestClouds.SINKING.get()), "the cloud is gone: " + state);
        final FluidStack shown = new FluidStack(Fluids.LAVA, 1000);
        Gradings.current().intoTank(gas(level).gradeAt(spot(chunk).getX(), Y, spot(chunk).getZ()), shown);
        require(TestValues.shows(shown, PERCENT), "the cloud came back with " + shown);
        return state.getValue(CloudBlock.LAYERS);
    }
}
