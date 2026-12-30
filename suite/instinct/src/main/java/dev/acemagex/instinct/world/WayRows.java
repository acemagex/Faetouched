package dev.acemagex.instinct.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.tool.Bodies;
import dev.acemagex.instinct.way.Floors;
import dev.acemagex.instinct.way.Search;
import java.util.Arrays;
import java.util.List;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;

/**
 * The server row {@code /instinct test way-blocks} (test switch only): a passage between walls, with a band of one kind of block
 * across it after another. A humanoid finds a way over each that it could pass in the game, none over the others, and stands on
 * it at the height it has.
 */
final class WayRows {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int Y = 208;
    private static final int BAND = 7;
    private static final int NOT = Integer.MIN_VALUE;

    /** Where the block lies: in place of the floor, on it, two high on it, or both in place of the floor and on it. */
    private enum At { FLOOR, ON, HIGH, DEEP }

    /** @param top the height of what one stands on there, in sixteenths over the floor; NOT if nobody does */
    private record Band(BlockState what, At at, boolean passes, int top) {
    }

    private WayRows() {
    }

    private static List<Band> bands() {
        return List.of(
                new Band(Blocks.AIR.defaultBlockState(), At.ON, true, 0),
                new Band(Blocks.AIR.defaultBlockState(), At.FLOOR, true, -16),
                new Band(Blocks.STONE.defaultBlockState(), At.ON, true, 16),
                new Band(Blocks.STONE.defaultBlockState(), At.HIGH, false, 32),
                new Band(Blocks.OAK_LEAVES.defaultBlockState(), At.HIGH, false, 32),
                new Band(Blocks.STONE_SLAB.defaultBlockState(), At.ON, true, 8),
                new Band(Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), At.ON, true, 16),
                new Band(Blocks.OAK_STAIRS.defaultBlockState(), At.ON, true, 16),
                new Band(Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 5), At.ON, true, 8),
                new Band(Blocks.WHITE_CARPET.defaultBlockState(), At.ON, true, 1),
                new Band(Blocks.FARMLAND.defaultBlockState(), At.FLOOR, true, -1),
                new Band(Blocks.SHORT_GRASS.defaultBlockState(), At.ON, true, 0),
                new Band(Blocks.OAK_FENCE.defaultBlockState(), At.ON, false, 24),
                new Band(Blocks.COBBLESTONE_WALL.defaultBlockState(), At.ON, false, 24),
                new Band(Blocks.WATER.defaultBlockState(), At.DEEP, false, -16),
                new Band(Blocks.LAVA.defaultBlockState(), At.FLOOR, false, NOT),
                new Band(Blocks.MAGMA_BLOCK.defaultBlockState(), At.FLOOR, false, NOT),
                new Band(Blocks.POWDER_SNOW.defaultBlockState(), At.FLOOR, false, NOT),
                new Band(Blocks.FIRE.defaultBlockState(), At.ON, false, NOT),
                new Band(Blocks.SWEET_BERRY_BUSH.defaultBlockState(), At.ON, false, NOT));
    }

    static void register(final IEventBus game) {
        game.addListener(RegisterCommandsEvent.class, e -> e.getDispatcher().register(Commands.literal("instinct").requires(s -> s.hasPermission(2)).then(Commands.literal("test").then(Commands.literal("way-blocks").executes(c -> {
            String why;
            try {
                why = blocks(c.getSource().getServer().overworld());
            } catch (final RuntimeException ex) {
                LOG.error("Instinct: row way-blocks threw", ex);
                why = "threw " + ex;
            }
            LOG.info("[instinct-test] way-blocks {}", why == null ? "ok" : "FAIL " + why);
            return 1;
        })))));
    }

    /** All in one tick, so that nothing flows, burns or falls meanwhile. What is wrong, or null. */
    private static String blocks(final ServerLevel level) {
        final int cx = (level.getSharedSpawnPos().getX() >> 4) + 80;
        final int cz = (level.getSharedSpawnPos().getZ() >> 4) + 80;
        level.getChunk(cx, cz);
        final BlockPos o = new BlockPos(cx << 4, Y, cz << 4);
        fill(level, o.offset(1, -1, 5), o.offset(13, 3, 9), Blocks.STONE.defaultBlockState());
        for (final Band b : bands()) {
            fill(level, o.offset(2, 1, 6), o.offset(12, 3, 8), Blocks.AIR.defaultBlockState());
            fill(level, o.offset(2, 0, 6), o.offset(12, 0, 8), Blocks.STONE.defaultBlockState());
            fill(level, o.offset(BAND, b.at == At.FLOOR || b.at == At.DEEP ? 0 : 1, 6), o.offset(BAND, b.at == At.FLOOR ? 0 : b.at == At.HIGH ? 2 : 1, 8), b.what);
            final Cubes cubes = new Cubes(level);
            final Floors map = new Floors(cx, (Y >> 4) - 1, cz, 1, 3, 1);
            for (int y = 0; y < 3; y++) map.set(cx, map.y0 + y, cz, cubes.make(cx, map.y0 + y, cz));
            final int[][] floors = map.of(o.getX() + BAND, o.getZ() + 7);
            final int top = floors.length == 0 ? NOT : floors[floors.length - 1][0] - (Y + 1) * Floors.BLOCK;
            final String what = b.what + " " + b.at;
            if (b.top != NOT && top != b.top) return what + ": one stands at " + Arrays.deepToString(floors) + ", " + top + " sixteenths over the floor and not " + b.top;
            if (b.top == NOT && top >= -Floors.BLOCK) return what + ": one stands on it, " + top + " sixteenths over the floor";
            final Search s = new Search(map, Bodies.humanoid(), new Search.Ask(o.getX() + 3.5, Y + 1, o.getZ() + 7.5, o.getX() + 11.5, Y + 1, o.getZ() + 7.5));
            final Search.Now now = s.work(Integer.MAX_VALUE);
            if (now != Search.Now.DONE) return what + ": the search ended with " + now;
            if (s.route().found() != b.passes) return what + ": " + (b.passes ? "no way over it, " + s.route().why() : "a way over it, " + s.route().legs());
        }
        fill(level, o.offset(1, -1, 5), o.offset(13, 3, 9), Blocks.AIR.defaultBlockState());
        return null;
    }

    private static void fill(final ServerLevel level, final BlockPos from, final BlockPos to, final BlockState with) {
        for (final BlockPos p : BlockPos.betweenClosed(from, to)) level.setBlock(p, with, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }
}
