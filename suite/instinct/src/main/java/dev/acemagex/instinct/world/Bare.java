package dev.acemagex.instinct.world;

import dev.acemagex.instinct.way.Judge;
import dev.acemagex.instinct.way.Surface;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** The land as it lies there now, without its trees and its water, frozen or not. What was built on it is land too. */
record Bare(Level level) implements Surface.Land, Judge.Grown {
    /** What stands on the land and is none. */
    private static final TagKey<Block> TREES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("instinct", "not_land"));

    @Override
    public boolean ready(final int cx, final int cz) {
        return Ground.ready(level, cx, cz);
    }

    @Override
    public int top(final int x, final int z) {
        final LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int y = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR, x & 15, z & 15);
        for (; y >= level.getMinBuildHeight(); y--) {
            final BlockState is = chunk.getBlockState(at.set(x, y, z));
            if (is.blocksMotion() && !is.is(TREES)) break;
        }
        return y + 1;
    }

    @Override
    public boolean at(final int x, final int y, final int z) {
        final BlockState is = level.getBlockState(new BlockPos(x, y, z));
        return is.is(TREES) && !is.is(BlockTags.ICE);
    }
}
