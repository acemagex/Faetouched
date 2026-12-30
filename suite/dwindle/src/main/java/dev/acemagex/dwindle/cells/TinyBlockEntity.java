package dev.acemagex.dwindle.cells;

import dev.acemagex.dwindle.Dwindle;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Clearable;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What stands in a block of tiny ones, and what lies in their chests. It never ticks: a change sends it anew. */
public final class TinyBlockEntity extends BlockEntity implements Clearable {

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Dwindle.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Dwindle.MOD_ID);
    public static final DeferredBlock<TinyBlock> BLOCK = BLOCKS.register("tiny_blocks", TinyBlock::new);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TinyBlockEntity>> TYPE = TYPES.register("tiny_blocks", () -> BlockEntityType.Builder.of(TinyBlockEntity::new, BLOCK.get()).build(null));

    private static final String CELLS = "tiny";
    private static final String CHESTS = "chests";
    private static final String CELL = "cell";
    private static final String OPEN = "open";
    /** As far as a hand reaches into a chest of the game's own. */
    private static final double NEAR = 8;

    private volatile TinyCells cells = TinyCells.NONE;
    /** On the server, by their cell. */
    private final Map<Integer, Chest> chests = new TreeMap<>();
    /** On a client: the chests whose lids are up, and when each lid moved last. */
    private final IntOpenHashSet up = new IntOpenHashSet();
    private final Int2LongOpenHashMap moved = new Int2LongOpenHashMap();

    TinyBlockEntity(final BlockPos pos, final BlockState state) {
        super(TYPE.get(), pos, state);
    }

    public static void register(final IEventBus modBus) {
        BLOCKS.register(modBus);
        TYPES.register(modBus);
    }

    public TinyCells cells() {
        return cells;
    }

    /** Puts other tiny blocks in their place, for everybody. What lay in a chest that is gone falls out. */
    public void put(final TinyCells next) {
        cells = next;
        setChanged();
        if (level == null || level.isClientSide) return;
        chests.values().removeIf(c -> {
            final boolean gone = c.cell < 0 || c.cell >= next.size() || !(next.state(c.cell).getBlock() instanceof ChestBlock);
            if (gone) Containers.dropContents(level, worldPosition, c);
            return gone;
        });
        tell();
        final int light = TinyBlock.gives(next);
        if (getBlockState().getValue(TinyBlock.LIGHT) != light) level.setBlock(worldPosition, getBlockState().setValue(TinyBlock.LIGHT, light), Block.UPDATE_ALL);
    }

    private void tell() {
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    // ---- chests -----------------------------------------------------------------------------------------------------

    /** What lies in one chest. */
    final class Chest extends SimpleContainer {
        final int cell;
        private int hands;

        Chest(final int cell) {
            super(27);
            this.cell = cell;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            TinyBlockEntity.this.setChanged();
        }

        @Override
        public boolean stillValid(final Player player) {
            return !isRemoved() && chests.get(cell) == this && player.distanceToSqr(Vec3.atCenterOf(worldPosition)) < NEAR * NEAR;
        }

        @Override
        public void startOpen(final Player player) {
            if (hands++ == 0) lid(true);
        }

        @Override
        public void stopOpen(final Player player) {
            if (--hands == 0) lid(false);
        }

        private void lid(final boolean opens) {
            TinyWorks.sounds(TinyBlockEntity.this, cells.place(cell), opens ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE, 1);
            tell();
        }
    }

    Chest chest(final int cell) {
        return chests.computeIfAbsent(cell, Chest::new);
    }

    /** Everything in the chests falls out. */
    void spill() {
        if (level == null || level.isClientSide) return;
        chests.values().forEach(c -> Containers.dropContents(level, worldPosition, c));
        chests.clear();
    }

    /** For the game's commands, which copy a block and then empty the old one: nothing may fall out of it as well. */
    @Override
    public void clearContent() {
        chests.values().forEach(SimpleContainer::clearContent);
        chests.clear();
        setChanged();
    }

    /** On a client: how far a lid is up, 0 to 1. */
    public float lid(final int cell, final float partial) {
        final boolean open = up.contains(cell);
        if (level == null || !moved.containsKey(cell)) return open ? 1 : 0;
        final float way = Math.clamp((float) (level.getGameTime() - moved.get(cell) + (double) partial) / 10, 0, 1);
        return open ? way : 1 - way;
    }

    // ---- saved and sent ---------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(CELLS, cells.save());
        final ListTag list = new ListTag();
        for (final Chest c : chests.values()) {
            if (c.isEmpty()) continue;
            final CompoundTag one = ContainerHelper.saveAllItems(new CompoundTag(), c.getItems(), registries);
            one.putInt(CELL, c.cell);
            list.add(one);
        }
        if (!list.isEmpty()) tag.put(CHESTS, list);
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        cells = TinyCells.load(tag.getCompound(CELLS), registries);
        chests.clear();
        final ListTag list = tag.getList(CHESTS, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            final Chest c = new Chest(list.getCompound(i).getInt(CELL));
            final NonNullList<ItemStack> items = NonNullList.withSize(c.getContainerSize(), ItemStack.EMPTY);
            ContainerHelper.loadAllItems(list.getCompound(i), items, registries);
            for (int slot = 0; slot < items.size(); slot++) c.getItems().set(slot, items.get(slot));
            chests.put(c.cell, c);
        }
    }

    /** What lies in the chests is nobody's business until one is opened. */
    @Override
    public CompoundTag getUpdateTag(final HolderLookup.Provider registries) {
        final CompoundTag tag = new CompoundTag();
        tag.put(CELLS, cells.save());
        final IntArrayList open = new IntArrayList();
        for (final Chest c : chests.values()) if (c.hands > 0) open.add(c.cell);
        tag.putIntArray(OPEN, open.toIntArray());
        return tag;
    }

    @Override
    public void handleUpdateTag(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        for (final int c : tag.getIntArray(OPEN)) up.add(c);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** The terrain is built again, but for a lid, which isn't part of it. */
    @Override
    public void onDataPacket(final Connection net, final ClientboundBlockEntityDataPacket packet, final HolderLookup.Provider registries) {
        final CompoundTag tag = packet.getTag();
        if (level == null || tag.isEmpty()) return;
        final IntOpenHashSet open = new IntOpenHashSet(tag.getIntArray(OPEN));
        for (final int c : cells.chests()) if (open.contains(c) != up.contains(c)) moved.put(c, level.getGameTime());
        up.clear();
        up.addAll(open);
        final CompoundTag was = cells.save();
        if (was.equals(tag.getCompound(CELLS))) return;
        cells = TinyCells.load(tag.getCompound(CELLS), registries);
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 0);
    }
}
