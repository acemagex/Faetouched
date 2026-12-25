package dev.acemagex.effluvia.test;

import static dev.acemagex.effluvia.test.TestCommand.require;

import dev.acemagex.effluvia.engine.Pos;
import dev.acemagex.effluvia.world.ChunkTables;
import dev.acemagex.effluvia.world.GasTable;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMaps;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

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

    // --- A whole tick ---

    /**
     * What the listeners of a server tick take together, before its levels tick and after. First with no gas, then with what
     * {@code command} puts at 36 spots of a glass box. So the live script is timed by the same row with its own command, in the
     * same run. KubeJS fires its server tick only when {@code tickServer} returns, after every listener of NeoForge's event, so
     * the clock stops in a task that the server runs next.
     */
    static final class TickTime implements Predicate<MinecraftServer> {
        private static final BlockPos FLOOR = new BlockPos(CloudRows.CHUNK * 16, 100, CloudRows.CHUNK * 16);
        private static final int HEIGHT = 40;

        private final int ticks;
        private final String command;
        private long start;
        private long spent;
        private final Consumer<ServerTickEvent.Pre> preStarts = e -> start = System.nanoTime();
        private final Consumer<ServerTickEvent.Pre> preEnds = e -> spent = System.nanoTime() - start;
        private final Consumer<ServerTickEvent.Post> postStarts = e -> start = System.nanoTime();
        private final Consumer<ServerTickEvent.Post> postEnds = e -> e.getServer().tell(new TickTask(0, () -> took(spent + System.nanoTime() - start)));
        private final LongArrayList idle = new LongArrayList();
        private final LongArrayList busy = new LongArrayList();
        private int waited;
        private boolean listening;
        private boolean filled;

        TickTime(final int ticks, final String command) {
            this.ticks = ticks;
            this.command = command;
        }

        /** The first tick after a change holds the row's own work, and the one before it began was not heard whole. */
        private void took(final long nanos) {
            if (waited++ > 0) {
                (filled ? busy : idle).add(nanos);
            }
        }

        @Override
        public boolean test(final MinecraftServer server) {
            final ServerLevel level = server.overworld();
            if (!listening) {
                CloudRows.hold(level);
                if (!CloudRows.ready(level) && waited++ < 600) {
                    return false;
                }
                box(level, Blocks.GLASS);
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ServerTickEvent.Pre.class, preStarts);
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ServerTickEvent.Pre.class, preEnds);
                NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ServerTickEvent.Post.class, postStarts);
                NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ServerTickEvent.Post.class, postEnds);
                listening = true;
                waited = -1;
                return false;
            }
            if (!filled) {
                if (idle.size() >= ticks) {
                    filled = true;
                    waited = 0;
                    for (int i = 0; i < 36; i++) {
                        final Vec3 at = Vec3.atBottomCenterOf(FLOOR.offset(2 + i % 6 * 2, 1, 2 + i / 6 * 2));
                        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(level).withPosition(at).withSuppressedOutput(), command);
                    }
                }
                return false;
            }
            if (busy.size() < ticks) {
                return false;
            }
            for (final Consumer<?> ear : List.of(preStarts, preEnds, postStarts, postEnds)) {
                NeoForge.EVENT_BUS.unregister(ear);
            }
            final int cells = inside(level);
            box(level, Blocks.AIR);
            TestCommand.say("ticktime", s -> {
                require(cells > 0, "\"" + command + "\" left nothing in the box");
                final int quarter = ticks / 4;
                final StringBuilder quarters = new StringBuilder();
                for (int i = 0; i < 4; i++) {
                    quarters.append(String.format(Locale.ROOT, i == 0 ? "%.1f" : ", %.1f", mean(new LongArrayList(busy.subList(i * quarter, (i + 1) * quarter)))));
                }
                return String.format(Locale.ROOT, "%d ticks each: without gas mean %.1f us, %s; with \"%s\" mean %.1f us (by quarters %s), %s, 95%% under %.1f us; %d cells at the end",
                        ticks, mean(idle), times(idle.toLongArray()), command, mean(busy), quarters, times(busy.toLongArray()), under(busy.toLongArray(), 0.95) / 1e3, cells);
            }, server);
            return true;
        }

        private static void box(final ServerLevel level, final Block walls) {
            for (final BlockPos p : BlockPos.betweenClosed(FLOOR, FLOOR.offset(15, HEIGHT, 15))) {
                final boolean wall = p.getY() == FLOOR.getY() || p.getY() == FLOOR.getY() + HEIGHT || (p.getX() & 15) % 15 == 0 || (p.getZ() & 15) % 15 == 0;
                level.setBlock(p, (wall ? walls : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }

        private static int inside(final ServerLevel level) {
            int cells = 0;
            for (final BlockPos p : BlockPos.betweenClosed(FLOOR.offset(1, 1, 1), FLOOR.offset(14, HEIGHT - 1, 14))) {
                cells += level.getBlockState(p).isAir() ? 0 : 1;
            }
            return cells;
        }

        private static long under(final long[] nanos, final double share) {
            Arrays.sort(nanos);
            return nanos[(int) (share * (nanos.length - 1))];
        }

        /** A gas works only every few ticks, so the middle tick can be a quiet one: the mean holds all of its work. */
        private static double mean(final LongArrayList nanos) {
            return nanos.longStream().average().orElse(0) / 1e3;
        }
    }

    private static String times(final long[] nanos) {
        Arrays.sort(nanos);
        return String.format(Locale.ROOT, "%.1f us (%.1f to %.1f)", nanos[nanos.length / 2] / 1e3, nanos[0] / 1e3, nanos[nanos.length - 1] / 1e3);
    }
}
