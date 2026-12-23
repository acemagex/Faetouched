package dev.acemagex.workshoptrial;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.station.Cutting;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** What lies on a block of the trial, sent to every client near it. It is never saved: a block forgets it when its chunk unloads. */
public final class TrialEntity extends BlockEntity {

    /** Those a client has loaded, for its scenes. */
    static final Set<TrialEntity> ON_CLIENT = ConcurrentHashMap.newKeySet();
    private static final int MOST_CUTS = 14;

    private ItemStack stack = ItemStack.EMPTY;
    /** Every cut of the raw gem on a cutting block, known or not, by spell. */
    private List<ItemStack> cuts = List.of();
    private int revision;
    /** The cut gem lying finished on a cutting block. */
    private ItemStack tray = ItemStack.EMPTY;
    /** The last thing sent here: its part, the block it came from, and when. Each client draws it arriving. */
    private String flownTo = "";
    private BlockPos flownFrom = BlockPos.ZERO;
    private long flownAt;

    public TrialEntity(final BlockPos pos, final BlockState state) {
        super(WorkshopTrial.ENTITY.get(), pos, state);
    }

    public TrialBlock.Kind kind() {
        return ((TrialBlock) getBlockState().getBlock()).kind();
    }

    /** Not to be changed: hand a new one to {@link #set}. */
    public ItemStack stack() {
        return stack;
    }

    public List<ItemStack> cuts() {
        return cuts;
    }

    public int revision() {
        return revision;
    }

    public ItemStack tray() {
        return tray;
    }

    public String flownTo() {
        return flownTo;
    }

    public BlockPos flownFrom() {
        return flownFrom;
    }

    public long flownAt() {
        return flownAt;
    }

    void setTray(final ItemStack next) {
        tray = next;
        set(stack);
    }

    void receive(final ItemStack next, final String part, final BlockPos from) {
        set(next);
        flownTo = part;
        flownFrom = from.immutable();
        flownAt = level == null ? 0 : level.getGameTime();
    }

    void set(final ItemStack next) {
        stack = next;
        flownTo = "";
        revision++;
        final List<ItemStack> all = new ArrayList<>();
        if (kind() == TrialBlock.Kind.CUTTER && !next.isEmpty()) {
            for (final ResourceLocation spell : new TreeSet<>(Cantrip.definitions().spells().keySet())) {
                final ItemStack cut = Cutting.cut(Cantrip.definitions(), next, spell);
                if (!cut.isEmpty() && all.size() < MOST_CUTS) all.add(cut);
            }
        }
        cuts = List.copyOf(all);
        if (level != null) level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), 3);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide()) ON_CLIENT.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        ON_CLIENT.remove(this);
    }

    @Override
    public CompoundTag getUpdateTag(final HolderLookup.Provider registries) {
        final CompoundTag tag = new CompoundTag();
        tag.putInt("revision", revision);
        tag.put("stack", stack.saveOptional(registries));
        final ListTag list = new ListTag();
        cuts.forEach(c -> list.add(c.save(registries)));
        tag.put("cuts", list);
        tag.put("tray", tray.saveOptional(registries));
        tag.putString("flown_to", flownTo);
        tag.putLong("flown_from", flownFrom.asLong());
        tag.putLong("flown_at", flownAt);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (!tag.contains("revision")) return;
        revision = tag.getInt("revision");
        stack = ItemStack.parseOptional(registries, tag.getCompound("stack"));
        final List<ItemStack> all = new ArrayList<>();
        final ListTag list = tag.getList("cuts", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) all.add(ItemStack.parseOptional(registries, list.getCompound(i)));
        cuts = List.copyOf(all);
        tray = ItemStack.parseOptional(registries, tag.getCompound("tray"));
        flownTo = tag.getString("flown_to");
        flownFrom = BlockPos.of(tag.getLong("flown_from"));
        flownAt = tag.getLong("flown_at");
    }
}
