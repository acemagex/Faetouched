package dev.acemagex.haftandhelm.mend;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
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
 * What a mending bench shows: a picture of the tool or the loose pieces that lie there, whose they are, and the strokes a mend has
 * had. The things themselves are in their owner's {@link LaidTools}, so nothing that happens to this block can lose one or make a
 * second.
 */
public final class MendingBenchEntity extends BlockEntity {

    private List<ItemStack> shown = List.of();
    private UUID owner = Util.NIL_UUID;
    private String ownerName = "";
    private Optional<Mending.Begun> begun = Optional.empty();

    public MendingBenchEntity(final BlockEntityType<?> type, final BlockPos pos, final BlockState state) {
        super(type, pos, state);
    }

    /** The picture, in the order they were laid: for eyes only. */
    public List<ItemStack> shown() {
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

    /** Shows this player's things as they are now, with no stroke done on them. */
    void show(final Player who, final List<ItemStack> all) {
        shown = all.stream().map(ItemStack::copy).toList();
        owner = who.getUUID();
        ownerName = who.getGameProfile().getName();
        begun(Optional.empty());
    }

    void clear() {
        shown = List.of();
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
        tag.put("tool", shown.getFirst().save(registries));
        if (shown.size() > 1) {
            final ListTag more = new ListTag();
            shown.stream().skip(1).forEach(s -> more.add(s.save(registries)));
            tag.put("more", more);
        }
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
        shown = Stream.concat(Stream.of(tag.getCompound("tool")), tag.getList("more", Tag.TAG_COMPOUND).stream().map(CompoundTag.class::cast))
                .map(t -> ItemStack.parseOptional(registries, t)).filter(s -> !s.isEmpty()).toList();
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
