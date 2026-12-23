package dev.acemagex.trellis.core.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A weed's type or a plant's species, by its data ID: species and types are data, blocks are not (C17), so the ID lives
 * here and is sent to every watcher, whose game draws the block by it.
 */
public final class TileEntity extends BlockEntity {

    /** Never "id": the game writes the block entity's own type under that as it saves, over whatever stood there (0.1.0 did, and every saved plant forgot its species). */
    private static final String KEY = "kind";

    private String id = "";

    public TileEntity(final BlockPos pos, final BlockState state) {
        super(TrellisRegistry.TILE_ENTITY.get(), pos, state);
    }

    public String id() {
        return id;
    }

    public void id(final String next) {
        if (next.equals(id)) return;
        id = next;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString(KEY, id);
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        id = tag.getString(KEY);
    }

    @Override
    public CompoundTag getUpdateTag(final HolderLookup.Provider registries) {
        final CompoundTag tag = new CompoundTag();
        tag.putString(KEY, id);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** The ID can arrive after the block it is drawn with: the block is then drawn again. */
    @Override
    public void onDataPacket(final Connection net, final ClientboundBlockEntityDataPacket pkt, final HolderLookup.Provider registries) {
        final String was = id;
        super.onDataPacket(net, pkt, registries);
        if (level != null && !was.equals(id)) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 0);
    }
}
