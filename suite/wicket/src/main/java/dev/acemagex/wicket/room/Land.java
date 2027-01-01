package dev.acemagex.wicket.room;

import com.mojang.serialization.Codec;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;
import net.minecraft.world.level.material.FluidState;

/** The blocks of a castle out of its files, without a world that is open. {@code world} is the folder they were laid out in. */
final class Land implements BlockGetter {

    private static final Codec<PalettedContainer<BlockState>> BLOCKS = PalettedContainer.codecRW(Block.BLOCK_STATE_REGISTRY, BlockState.CODEC, PalettedContainer.Strategy.SECTION_STATES, Blocks.AIR.defaultBlockState());
    private static final RegionStorageInfo INFO = new RegionStorageInfo("castle", Level.OVERWORLD, "region");

    private final Path region;
    /** By chunk, and in it by the height of the section. */
    private final Map<Long, Map<Integer, PalettedContainer<BlockState>>> chunks = new HashMap<>();

    Land(final Path world) {
        region = world.resolve("region");
    }

    @Override
    public BlockState getBlockState(final BlockPos p) {
        final var blocks = chunks.computeIfAbsent(ChunkPos.asLong(p), this::read).get(SectionPos.blockToSectionCoord(p.getY()));
        return blocks == null ? Blocks.AIR.defaultBlockState() : blocks.get(p.getX() & 15, p.getY() & 15, p.getZ() & 15);
    }

    private Map<Integer, PalettedContainer<BlockState>> read(final long at) {
        final ChunkPos p = new ChunkPos(at);
        final Path file = region.resolve("r." + p.getRegionX() + "." + p.getRegionZ() + ".mca");
        final Map<Integer, PalettedContainer<BlockState>> out = new HashMap<>();
        if (!Files.isRegularFile(file)) return out;
        try (RegionFile f = new RegionFile(INFO, file, region, false); DataInputStream in = f.getChunkDataInputStream(p)) {
            if (in == null) return out;
            final ListTag sections = NbtIo.read(in).getList("sections", Tag.TAG_COMPOUND);
            for (int i = 0; i < sections.size(); i++) {
                final CompoundTag s = sections.getCompound(i);
                if (s.contains("block_states", Tag.TAG_COMPOUND)) out.put((int) s.getByte("Y"), BLOCKS.parse(NbtOps.INSTANCE, s.getCompound("block_states")).getPartialOrThrow(IllegalStateException::new));
            }
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
        return out;
    }

    @Override
    public FluidState getFluidState(final BlockPos p) {
        return getBlockState(p).getFluidState();
    }

    @Override
    public BlockEntity getBlockEntity(final BlockPos p) {
        return null;
    }

    @Override
    public int getHeight() {
        return 384;
    }

    @Override
    public int getMinBuildHeight() {
        return -64;
    }
}
