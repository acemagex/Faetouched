package dev.acemagex.effluvia.test;

import static dev.acemagex.effluvia.test.TestCommand.require;

import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.cloud.WakeSink;
import dev.acemagex.effluvia.cloud.Wakes;
import dev.acemagex.effluvia.engine.CellAccess;
import dev.acemagex.effluvia.world.GasService;
import dev.acemagex.effluvia.world.WorldCells;
import dev.acemagex.effluvia.world.WorldSurroundings;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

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
        return new WorldCells(level, List.of(TestClouds.RISING.get(), TestClouds.SINKING.get()), s -> s.is(GasService.PERMEABLE), gas -> Blocks.WATER.defaultBlockState());
    }

    static void clear(final ServerLevel level) {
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
        final WakeSink engine = Wakes.sink((l, p) -> woken.add(p));
        try {
            return wakes(level, woken);
        } finally {
            Wakes.sink(engine);
        }
    }

    private static String wakes(final ServerLevel level, final List<BlockPos> woken) {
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
        cloud.randomTick(level, SPOT, level.random);
        require(woken.contains(SPOT), "a random tick did not wake a cloud");
        clear(level);
        return "woken by a placed cloud, by a neighbour placed or taken and by a random tick; not by the engine's own write";
    }

    /** A water source on a stone floor, walled in but for a cloud and air on two sides: one tick of it must fill the air and leave the cloud. */
    static String liquid(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        clear(level);
        for (int dx = -1; dx <= 1; dx++) {
            level.setBlock(SPOT.offset(dx, -1, 0), Blocks.STONE.defaultBlockState(), 3);
        }
        level.setBlock(SPOT.north(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(SPOT.south(), Blocks.STONE.defaultBlockState(), 3);
        final BlockState cloud = TestClouds.SINKING.get().defaultBlockState();
        level.setBlock(SPOT.west(), cloud, 3);
        level.setBlock(SPOT, Blocks.WATER.defaultBlockState(), 3);
        level.getFluidState(SPOT).tick(level, SPOT);
        final BlockState west = level.getBlockState(SPOT.west());
        final BlockState east = level.getBlockState(SPOT.east());
        clear(level);
        require(east.is(Blocks.WATER), "the water did not flow at all: " + east);
        require(west == cloud, "the water left " + west + " where the cloud was");
        return "water flows past a cloud, not into it";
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

    static String throwing(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        clear(level);
        level.setBlock(SPOT.east(), TestClouds.THROWING.get().defaultBlockState(), 2);
        final boolean took;
        final boolean tookLess;
        final BlockState there;
        final Consumer<BlockEvent.NeighborNotifyEvent> taker = e -> {
            if (e.getPos().equals(SPOT)) {
                level.setBlock(SPOT, TestClouds.SINKING.get().defaultBlockState().setValue(CloudBlock.LAYERS, 1), 2);
            }
        };
        final Consumer<VanillaGameEvent> ear = e -> {
            throw new IllegalStateException("thrown on purpose at a vibration");
        };
        NeoForge.EVENT_BUS.addListener(VanillaGameEvent.class, ear);
        try {
            new WorldSurroundings(level, List.of(), s -> false).vibrate(SPOT.getX(), SPOT.getY(), SPOT.getZ(), "minecraft:block_change");
            took = cellsOf(level).write(SPOT.getX(), SPOT.getY(), SPOT.getZ(), CellAccess.gas(1, 3), CellAccess.AIR);
            there = level.getBlockState(SPOT);
            level.setBlock(SPOT, Blocks.AIR.defaultBlockState(), 2);
            NeoForge.EVENT_BUS.addListener(BlockEvent.NeighborNotifyEvent.class, taker);
            tookLess = cellsOf(level).write(SPOT.getX(), SPOT.getY(), SPOT.getZ(), CellAccess.gas(1, 3), CellAccess.AIR);
        } finally {
            NeoForge.EVENT_BUS.unregister(taker);
            NeoForge.EVENT_BUS.unregister(ear);
            level.setBlock(SPOT.east(), Blocks.AIR.defaultBlockState(), 2);
            clear(level);
        }
        require(there.is(TestClouds.SINKING.get()), "the cloud is not there: " + there);
        require(took, "the write says it failed, and the cloud is there");
        require(tookLess, "the write says it failed, since some of its gas was taken before a block threw");
        return "gas is written beside a block that throws, and a listener that throws at a vibration stops nothing";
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
