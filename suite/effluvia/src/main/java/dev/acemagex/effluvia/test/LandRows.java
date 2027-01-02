package dev.acemagex.effluvia.test;

import static dev.acemagex.effluvia.test.LiveRows.AT;
import static dev.acemagex.effluvia.test.LiveRows.box;
import static dev.acemagex.effluvia.test.LiveRows.layers;
import static dev.acemagex.effluvia.test.TestCommand.require;

import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.land.SeepBlock;
import dev.acemagex.effluvia.test.LiveRows.Scene;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;

/** The rows on what Effluvia puts into the land: blocks that give off gas, and pockets under water. */
final class LandRows {

    /** The sea the pocket is put under: its floor's half width, the ground below and the water above the floor. */
    private static final int WIDE = 6;
    private static final int GROUND = 8;
    private static final int WATER = 3;
    private static final BlockPos SEA = AT.above(20);

    private LandRows() {
    }

    private static void tick(final ServerLevel level, final BlockPos pos) {
        level.getBlockState(pos).randomTick(level, pos, level.random);
    }

    static Scene giving() {
        return new Scene("giving", "a block gives gas to the cell over it and none behind a wall, and turns into the next")
                .then(1, level -> {
                    final Block cloud = TestClouds.RISING.get();
                    box(level, AT.above(2));
                    level.setBlock(AT, TestClouds.ROTTING.get().defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(AT.above(), Blocks.GLASS.defaultBlockState(), Block.UPDATE_ALL);
                    require(level.getBlockState(AT).isRandomlyTicking(), "the block gets no random ticks");
                    tick(level, AT);
                    require(layers(level, AT.above(2), cloud) == 0, "gas came out behind the glass over the block");
                    require(level.getBlockState(AT).is(TestClouds.GIVING), "the block did not turn: " + level.getBlockState(AT));
                    level.setBlock(AT.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    tick(level, AT);
                    tick(level, AT);
                    final int has = layers(level, AT.above(), cloud) + layers(level, AT.above(2), cloud);
                    require(has == 4, "two turns of 2 layers gave " + has);
                    require(level.getBlockState(AT).is(TestClouds.GIVING), "a block that turns into nothing turned into " + level.getBlockState(AT));
                });
    }

    /** A made sea over uneven ground: some of its floor lies one or two blocks lower. */
    private static void sea(final ServerLevel level) {
        for (final BlockPos p : BlockPos.betweenClosed(SEA.offset(-WIDE, -GROUND, -WIDE), SEA.offset(WIDE, WATER - 1, WIDE))) {
            final int x = p.getX() - SEA.getX();
            final int z = p.getZ() - SEA.getZ();
            final int low = x == 0 && z == 0 ? 0 : Math.floorMod(x * 5 + z * 3, 7) == 0 ? 2 : Math.floorMod(x + z * 2, 5) == 0 ? 1 : 0;
            final boolean rim = Math.abs(x) == WIDE || Math.abs(z) == WIDE;
            final Block block = p.getY() < SEA.getY() - low || rim ? Blocks.STONE : Blocks.WATER;
            level.setBlock(p, block.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static void gone(final ServerLevel level) {
        for (final BlockPos p : BlockPos.betweenClosed(SEA.offset(-WIDE, -GROUND, -WIDE), SEA.offset(WIDE, WATER - 1, WIDE))) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static boolean place(final ServerLevel level, final long seed) {
        final ConfiguredFeature<?, ?> pocket = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE)
                .getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, ResourceLocation.fromNamespaceAndPath("effluvia_test", "pocket")));
        return pocket.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), SEA);
    }

    private static List<BlockPos> all(final ServerLevel level, final Block block) {
        final List<BlockPos> out = new ArrayList<>();
        for (final BlockPos p : BlockPos.betweenClosed(SEA.offset(-WIDE, -GROUND, -WIDE), SEA.offset(WIDE, WATER - 1, WIDE))) {
            if (level.getBlockState(p).is(block)) {
                out.add(p.immutable());
            }
        }
        return out;
    }

    static Scene pocket() {
        return new Scene("pocket", "gas under the sea, shut in on every side, with things on its bottom and places over it that bubble, and none through bedrock")
                .then(1, level -> {
                    for (int seed = 0; seed < 8; seed++) {
                        sea(level);
                        require(place(level, seed), "no pocket for seed " + seed);
                        shut(level, seed);
                    }
                    sea(level);
                    level.setBlock(SEA.below(3), Blocks.BEDROCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                    require(!place(level, 0), "a pocket was put through bedrock");
                    require(all(level, Blocks.CLAY).isEmpty() && all(level, Blocks.MUD).isEmpty(), "a pocket that could not be left something behind");
                    require(!feature(level), "a pocket was put where there is no water");
                    gone(level);
                });
    }

    private static boolean feature(final ServerLevel level) {
        sea(level);
        level.setBlock(SEA, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        return place(level, 0);
    }

    private static void shut(final ServerLevel level, final int seed) {
        final String where = "seed " + seed + ": ";
        final List<BlockPos> gas = all(level, TestClouds.RISING.get());
        final List<BlockPos> hollow = all(level, Blocks.AIR);
        require(gas.size() >= 15 && Math.abs(gas.size() - hollow.size()) <= 1, where + gas.size() + " cells of gas and " + hollow.size() + " of air, not half and half");
        require(gas.stream().mapToInt(BlockPos::getY).min().orElseThrow() >= hollow.stream().mapToInt(BlockPos::getY).max().orElseThrow(), where + "air lies over the gas");
        hollow.addAll(gas);
        for (final BlockPos cell : hollow) {
            for (final Direction side : Direction.values()) {
                final BlockPos next = cell.relative(side);
                final BlockState beside = level.getBlockState(next);
                require(hollow.contains(next) || beside.is(Blocks.CLAY) || beside.is(Blocks.MUD) || beside.is(TestClouds.ROTTING) || beside.is(TestClouds.SEEP),
                        where + "the cell " + cell + " touches " + beside);
            }
        }
        final List<BlockPos> rot = all(level, TestClouds.ROTTING.get());
        require(rot.size() == 3 && hollow.containsAll(rot.stream().map(BlockPos::above).toList()), where + "what lies on the bottom: " + rot);
        final List<BlockPos> seeps = all(level, TestClouds.SEEP.get());
        require(seeps.size() == 2 && seeps.stream().allMatch(p -> SeepBlock.bubbles(level, p)), where + "the places that bubble: " + seeps);
        final BlockState first = level.getBlockState(seeps.getFirst().below());
        level.setBlock(seeps.getFirst().below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        require(first.getBlock() instanceof CloudBlock && !SeepBlock.bubbles(level, seeps.getFirst()), where + "it bubbles with no gas under it");
        require(level.getBlockState(SEA).is(Blocks.SEA_LANTERN) && level.getBlockState(SEA.below()).is(Blocks.MUD), where + "what stands over the middle");
        require(level.getBlockState(SEA.below(2)).is(TestClouds.RISING), where + "the roof over the middle is thicker than one block");
    }
}
