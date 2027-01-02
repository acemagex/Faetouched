package dev.acemagex.dwindle.cells;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The world as it was before one real block in it was carved: for asking what stands on that one whether it would stay (docs/tiny-carving.md).
 *
 * @param at  the carved block
 * @param was what it was
 */
record AsBefore(LevelReader now, BlockPos at, BlockState was) implements LevelReader {

    @Override
    public BlockState getBlockState(final BlockPos pos) {
        return pos.equals(at) ? was : now.getBlockState(pos);
    }

    @Override
    public FluidState getFluidState(final BlockPos pos) {
        return pos.equals(at) ? was.getFluidState() : now.getFluidState(pos);
    }

    @Nullable
    @Override
    public BlockEntity getBlockEntity(final BlockPos pos) {
        return pos.equals(at) ? null : now.getBlockEntity(pos);
    }

    // ---- the rest as it is ------------------------------------------------------------------------------------------

    @Nullable
    @Override
    public ChunkAccess getChunk(final int x, final int z, final ChunkStatus how, final boolean make) {
        return now.getChunk(x, z, how, make);
    }

    @Override
    @Deprecated
    public boolean hasChunk(final int x, final int z) {
        return now.hasChunk(x, z);
    }

    @Nullable
    @Override
    public BlockGetter getChunkForCollisions(final int x, final int z) {
        return now.getChunkForCollisions(x, z);
    }

    @Override
    public int getHeight(final Heightmap.Types kind, final int x, final int z) {
        return now.getHeight(kind, x, z);
    }

    @Override
    public int getSkyDarken() {
        return now.getSkyDarken();
    }

    @Override
    public BiomeManager getBiomeManager() {
        return now.getBiomeManager();
    }

    @Override
    public Holder<Biome> getUncachedNoiseBiome(final int x, final int y, final int z) {
        return now.getUncachedNoiseBiome(x, y, z);
    }

    @Override
    public boolean isClientSide() {
        return now.isClientSide();
    }

    @Override
    @Deprecated
    public int getSeaLevel() {
        return now.getSeaLevel();
    }

    @Override
    public DimensionType dimensionType() {
        return now.dimensionType();
    }

    @Override
    public RegistryAccess registryAccess() {
        return now.registryAccess();
    }

    @Override
    public FeatureFlagSet enabledFeatures() {
        return now.enabledFeatures();
    }

    @Override
    public WorldBorder getWorldBorder() {
        return now.getWorldBorder();
    }

    @Override
    public List<VoxelShape> getEntityCollisions(@Nullable final Entity but, final AABB in) {
        return now.getEntityCollisions(but, in);
    }

    @Override
    public float getShade(final Direction side, final boolean shaded) {
        return now.getShade(side, shaded);
    }

    @Override
    public LevelLightEngine getLightEngine() {
        return now.getLightEngine();
    }

    @Override
    public int getBlockTint(final BlockPos pos, final ColorResolver by) {
        return now.getBlockTint(pos, by);
    }
}
