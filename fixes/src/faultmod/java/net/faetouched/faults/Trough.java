package net.faetouched.faults;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The server row of {@code neoforge_edge_reactions} (tools/fixes-server.js): a trough of lava with water beside it,
 * across four chunks of a flat world, written straight into the chunks' sections as world generation writes, so
 * nothing has reacted yet. {@code trough row} prints what each block of it is now, and {@code trough await} holds a
 * commands list until the chunks are as it asks.
 */
final class Trough {

    private static final Logger LOG = LoggerFactory.getLogger("faetouched_faults");

    /** Chunks 100 to 103 along x, far from spawn; y and z inside the flat world's dirt, clear of any z border. */
    private static final int FROM = 1600;
    private static final int LENGTH = 64;
    private static final int Y = -62;
    private static final int LAVA_Z = 8;
    private static final int WATER_Z = 9;
    private static final int LIMIT = 1200; // ticks

    private static final List<Await> AWAITS = new ArrayList<>();

    private static final class Await {
        private final String what;
        private final BooleanSupplier done;
        private int ticks;

        private Await(String what, BooleanSupplier done) {
            this.what = what;
            this.done = done;
        }
    }

    private Trough() {
    }

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("trough")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("build").executes(c -> build(c.getSource())))
                .then(Commands.literal("row").executes(c -> row(c.getSource())))
                .then(Commands.literal("await")
                        .then(Commands.literal("made").then(Commands.argument("chunk", IntegerArgumentType.integer())
                                .executes(c -> awaitChunk(c.getSource(), IntegerArgumentType.getInteger(c, "chunk"), true))))
                        .then(Commands.literal("unmade").then(Commands.argument("chunk", IntegerArgumentType.integer())
                                .executes(c -> awaitChunk(c.getSource(), IntegerArgumentType.getInteger(c, "chunk"), false))))
                        .then(Commands.literal("reacted").executes(c -> awaitReacted(c.getSource())))));
    }

    static void tick(ServerTickEvent.Post event) {
        for (int i = AWAITS.size() - 1; i >= 0; i--) {
            final Await await = AWAITS.get(i);
            if (await.done.getAsBoolean()) {
                LOG.info("[trough] await ok: {}", await.what);
                AWAITS.remove(i);
            } else if (++await.ticks > LIMIT) {
                LOG.error("[trough] FAIL still waiting after {} ticks: {}", LIMIT, await.what);
                AWAITS.remove(i);
            }
        }
    }

    private static boolean made(ServerLevel level, int chunkX) {
        return level.getChunkSource().getChunkNow(chunkX, 0) != null;
    }

    private static int awaitChunk(CommandSourceStack source, int chunkX, boolean wanted) {
        final ServerLevel level = source.getServer().overworld();
        AWAITS.add(new Await("chunk " + chunkX + (wanted ? " made" : " unmade"), () -> made(level, chunkX) == wanted));
        return 1;
    }

    /** Until the whole trough is made and no lava is left in it. */
    private static int awaitReacted(CommandSourceStack source) {
        final ServerLevel level = source.getServer().overworld();
        AWAITS.add(new Await("no lava left", () -> {
            final String lava = line(level, LAVA_Z);
            return lava.indexOf('u') < 0 && lava.indexOf('L') < 0;
        }));
        return 1;
    }

    private static int build(CommandSourceStack source) {
        final ServerLevel level = source.getServer().overworld();
        for (int x = FROM; x < FROM + LENGTH; x++) {
            final LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, 0);
            if (chunk == null) {
                LOG.error("[trough] FAIL chunk {} is not made", x >> 4);
                return 0;
            }
            // into the section itself: the level's own setBlock would run onPlace, and the lava would react at once
            chunk.getSection(chunk.getSectionIndex(Y)).setBlockState(x & 15, Y & 15, LAVA_Z, Blocks.LAVA.defaultBlockState());
            chunk.getSection(chunk.getSectionIndex(Y)).setBlockState(x & 15, Y & 15, WATER_Z, Blocks.WATER.defaultBlockState());
            chunk.setUnsaved(true);
        }
        LOG.info("[trough] built");
        return 1;
    }

    private static int row(CommandSourceStack source) {
        final ServerLevel level = source.getServer().overworld();
        final BlockPos edge = new BlockPos(FROM + 47, Y, LAVA_Z);
        final boolean pending = made(level, edge.getX() >> 4) && level.getBlockTicks().hasScheduledTick(edge, Blocks.LAVA);
        LOG.info("[trough] row lava={} water={} pending={}", line(level, LAVA_Z), line(level, WATER_Z), pending);
        return 1;
    }

    /** One letter for each block of a row: what it is now, or u where its chunk isn't made. It never waits. */
    private static String line(ServerLevel level, int z) {
        final StringBuilder out = new StringBuilder(LENGTH);
        for (int x = FROM; x < FROM + LENGTH; x++) {
            final LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
            out.append(chunk == null ? 'u' : letter(chunk.getBlockState(new BlockPos(x, Y, z))));
        }
        return out.toString();
    }

    private static char letter(BlockState state) {
        if (state.is(Blocks.LAVA)) {
            return 'L';
        }
        if (state.is(Blocks.WATER)) {
            return 'W';
        }
        if (state.is(Blocks.OBSIDIAN)) {
            return 'O';
        }
        if (state.is(Blocks.COBBLESTONE)) {
            return 'C';
        }
        return state.is(Blocks.STONE) ? 'S' : 'x';
    }
}
