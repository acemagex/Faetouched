package dev.acemagex.haftandhelm.mend;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a mending bench shows: a picture of the tool that lies there, whose it is, and the strokes it has had. The tool itself is
 * in its owner's {@link LaidTools}, so nothing that happens to this block can lose it or make a second one.
 */
public final class MendingBenchEntity extends BlockEntity {

    private ItemStack shown = ItemStack.EMPTY;
    private UUID owner = Util.NIL_UUID;
    private String ownerName = "";
    private Optional<Mending.Begun> begun = Optional.empty();

    public MendingBenchEntity(final BlockEntityType<?> type, final BlockPos pos, final BlockState state) {
        super(type, pos, state);
    }

    /** The picture: for eyes only. */
    public ItemStack shown() {
        return shown;
    }

    boolean bare() {
        return shown.isEmpty();
    }

    UUID owner() {
        return owner;
    }

    String ownerName() {
        return ownerName;
    }

    boolean isOf(final Player who) {
        return owner.equals(who.getUUID());
    }

    Optional<Mending.Begun> begun() {
        return begun;
    }

    /** Shows this player's tool as it is now, with no stroke done on it. */
    void show(final Player who, final ItemStack tool) {
        shown = tool.copy();
        owner = who.getUUID();
        ownerName = who.getGameProfile().getName();
        begun(Optional.empty());
    }

    void clear() {
        shown = ItemStack.EMPTY;
        owner = Util.NIL_UUID;
        ownerName = "";
        begun(Optional.empty());
    }

    void begun(final Optional<Mending.Begun> now) {
        begun = now;
        setChanged();
        if (level != null) level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (bare()) return;
        tag.put("tool", shown.save(registries));
        tag.putUUID("owner", owner);
        tag.putString("owner_name", ownerName);
        begun.ifPresent(b -> {
            final CompoundTag t = new CompoundTag();
            t.putString("mend", b.mend().toString());
            t.putString("place", b.place());
            t.putInt("strokes", b.strokes());
            tag.put("begun", t);
        });
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        shown = ItemStack.parseOptional(registries, tag.getCompound("tool"));
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : Util.NIL_UUID;
        ownerName = tag.getString("owner_name");
        begun = Optional.empty();
        if (tag.contains("begun", Tag.TAG_COMPOUND)) {
            final CompoundTag t = tag.getCompound("begun");
            final ResourceLocation mend = ResourceLocation.tryParse(t.getString("mend"));
            if (mend != null) begun = Optional.of(new Mending.Begun(mend, t.getString("place"), t.getInt("strokes")));
        }
    }

    /** Never empty: the game drops an empty one unread, and the tool would stay to be seen once it is taken. */
    @Override
    public CompoundTag getUpdateTag(final HolderLookup.Provider registries) {
        final CompoundTag tag = saveCustomOnly(registries);
        tag.putBoolean("bare", bare());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
