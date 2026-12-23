package dev.acemagex.effluvia.test;

import static dev.acemagex.effluvia.test.TestCommand.require;

import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.cloud.Wakes;
import dev.acemagex.effluvia.engine.CellAccess;
import dev.acemagex.effluvia.world.WorldCells;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;

/** The rows on a cloud block and on the cells read and written through it. */
final class CloudRows {

    /** The chunk the rows stand in, and a place in it with nothing round it. */
    static final int CHUNK = 300;
    static final BlockPos SPOT = new BlockPos(CHUNK * 16 + 7, 200, CHUNK * 16 + 7);

    private CloudRows() {
    }

    static void hold(final ServerLevel level) {
        level.setChunkForced(CHUNK, CHUNK, true);
    }

    static boolean ready(final ServerLevel level) {
        return level.isLoaded(SPOT) && level.shouldTickBlocksAt(SPOT) && level.isPositionEntityTicking(SPOT);
    }

    static WorldCells cellsOf(final ServerLevel level) {
        return new WorldCells(level, List.of(TestClouds.RISING.get(), TestClouds.SINKING.get()), s -> s.is(Blocks.OAK_LEAVES), gas -> Blocks.WATER.defaultBlockState());
    }

    private static void clear(final ServerLevel level) {
        for (final BlockPos p : BlockPos.betweenClosed(SPOT.offset(-4, -4, -4), SPOT.offset(4, 4, 4))) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 18);
        }
    }

    static String cloud(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        clear(level);
        final BlockState state = TestClouds.RISING.get().defaultBlockState().setValue(CloudBlock.LAYERS, 5);
        level.setBlock(SPOT, state, 3);
        final BlockState got = level.getBlockState(SPOT);
        require(got == state, "placed " + state + ", read " + got);
        require(got.canBeReplaced(), "a cloud cannot be replaced");
        require(got.getShape(level, SPOT).isEmpty() && got.getCollisionShape(level, SPOT).isEmpty(), "a cloud has a shape");
        require(!got.canOcclude() && !got.isSuffocating(level, SPOT) && !got.isRedstoneConductor(level, SPOT), "a cloud counts as solid");
        require(got.propagatesSkylightDown(level, SPOT) && got.getLightBlock(level, SPOT) == 0, "a cloud dims light");
        require(got.getLightEmission(level, SPOT) == 7, "light " + got.getLightEmission(level, SPOT) + ", not 7");
        require(got.getPistonPushReaction() == PushReaction.DESTROY, "a piston does not destroy a cloud");
        require(got.isRandomlyTicking(), "a cloud gets no random ticks");
        require(got.getSoundType(level, SPOT, null) != null, "no sound type");
        clear(level);
        return "replaceable, no shape, light 7, destroyed by pistons";
    }

    static String wakes(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        clear(level);
        final List<BlockPos> woken = new ArrayList<>();
        Wakes.sink((l, p) -> woken.add(p));
        final BlockState cloud = TestClouds.SINKING.get().defaultBlockState();
        level.setBlock(SPOT, cloud, 3);
        require(woken.contains(SPOT), "placing a cloud woke nothing");
        woken.clear();
        level.setBlock(SPOT.above(), Blocks.STONE.defaultBlockState(), 3);
        require(woken.contains(SPOT), "a block placed beside a cloud did not wake it");
        woken.clear();
        level.setBlock(SPOT.above(), Blocks.AIR.defaultBlockState(), 3);
        require(woken.contains(SPOT), "a block taken from beside a cloud did not wake it");
        woken.clear();
        final WorldCells cells = cellsOf(level);
        final int one = CellAccess.gas(1, 1);
        require(cells.write(SPOT.getX(), SPOT.getY() - 1, SPOT.getZ(), one, CellAccess.AIR), "the engine's write was refused");
        require(woken.isEmpty(), "the engine's own write woke " + woken);
        clear(level);
        return "woken by a placed cloud and by a neighbour placed or taken; not by the engine's own write";
    }

    static String blast(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        clear(level);
        level.setBlock(SPOT, TestClouds.RISING.get().defaultBlockState(), 3);
        level.explode(null, SPOT.getX() + 2.5, SPOT.getY() + 0.5, SPOT.getZ() + 0.5, 3.0F, Level.ExplosionInteraction.TNT);
        final BlockState left = level.getBlockState(SPOT);
        clear(level);
        require(left.isAir(), "an explosion left " + left);
        return "an explosion clears a cloud";
    }

    static String cells(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        clear(level);
        final WorldCells cells = cellsOf(level);
        final int x = SPOT.getX(), y = SPOT.getY(), z = SPOT.getZ();
        require(cells.read(x, y, z) == CellAccess.AIR, "air reads " + cells.read(x, y, z));
        int had = CellAccess.AIR;
        for (int gas = 0; gas < 2; gas++) {
            for (int layers = 1; layers <= 8; layers++) {
                final int cell = CellAccess.gas(gas, layers);
                require(cells.write(x, y, z, cell, had), "writing " + cell + " over " + had + " was refused");
                require(cells.read(x, y, z) == cell, "wrote " + cell + ", read " + cells.read(x, y, z));
                had = cell;
            }
        }
        require(cells.write(x, y, z, CellAccess.AIR, had) && cells.read(x, y, z) == CellAccess.AIR, "a cloud could not be taken away");
        level.setBlock(SPOT, Blocks.STONE.defaultBlockState(), 3);
        require(cells.read(x, y, z) == CellAccess.BLOCKED, "stone is not blocked");
        level.setBlock(SPOT, Blocks.OAK_LEAVES.defaultBlockState(), 3);
        require(cells.read(x, y, z) == CellAccess.PERMEABLE, "leaves are not permeable");
        require(cells.read(x, level.getMaxBuildHeight(), z) == CellAccess.BLOCKED, "above the world is not blocked");
        require(cells.read(x + 16 * 5000, y, z) == CellAccess.BLOCKED, "an unloaded chunk is not blocked");
        clear(level);
        for (final Direction d : Direction.values()) {
            require(cells.read(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ()) == CellAccess.AIR, "the scene was not cleared");
        }
        return "16 gas codes, air, blocked and permeable read as written";
    }
}
