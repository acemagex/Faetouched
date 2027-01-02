package dev.acemagex.dwindle.cells;

import dev.acemagex.dwindle.Dwindle;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.sounds.SoundEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Clearable;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/** What stands in a block of tiny ones, and what lies in their chests. It never ticks: a change sends it anew. */
public final class TinyBlockEntity extends BlockEntity implements Clearable {

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Dwindle.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Dwindle.MOD_ID);
    public static final DeferredBlock<TinyBlock> BLOCK = BLOCKS.register("tiny_blocks", TinyBlock::new);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TinyBlockEntity>> TYPE = TYPES.register("tiny_blocks", () -> BlockEntityType.Builder.of(TinyBlockEntity::new, BLOCK.get()).build(null));

    static final String CELLS = "tiny";
    private static final String CHESTS = "chests";
    private static final String SPOT = "cell";
    private static final String OPEN = "open";
    /** In one chest. */
    private static final int PLACES = 27;
    /** As far as a hand reaches into a chest of the game's own. */
    private static final double NEAR = 8;

    private volatile TinyCells cells = TinyCells.NONE;
    /** Who is taking it away: which way they look, what they hold, and whether that is good enough for what is left of a real block. */
    private record Taker(Direction looks, ItemStack tool, boolean gets, @Nullable Player who) { }

    private Taker taker = new Taker(Direction.NORTH, ItemStack.EMPTY, true, null);
    /** The same in an item, but for the chests: of which cells, and seen from where. Whoever looks at the block may ask every tick. */
    @Nullable
    private Carried copied;
    @Nullable
    private TinyCells copiedOf;
    private Direction copiedFrom = Direction.NORTH;
    /** On the server, by their {@link Spot}. */
    private final Map<Integer, Chest> chests = new TreeMap<>();
    /** On a client: the chests whose lids are up, and when each lid moved last. */
    private final IntOpenHashSet up = new IntOpenHashSet();
    private final Int2LongOpenHashMap moved = new Int2LongOpenHashMap();

    TinyBlockEntity(final BlockPos pos, final BlockState state) {
        super(TYPE.get(), pos, state);
    }

    public static void register(final IEventBus modBus, final IEventBus game) {
        BLOCKS.register(modBus);
        TYPES.register(modBus);
        TinyItem.register(modBus, game);
        TinyFlame.register(modBus);
    }

    public TinyCells cells() {
        return cells;
    }

    /** Puts other tiny blocks in their place, for everybody. What lay in a chest that is gone falls out. */
    public void put(final TinyCells next) {
        final int left = cells.left();
        cells = next;
        setChanged();
        if (level == null || level.isClientSide) return;
        chests.values().removeIf(c -> {
            final boolean gone = !(next.state(c.spot).getBlock() instanceof ChestBlock);
            if (gone) Containers.dropContents(level, worldPosition, c);
            return gone;
        });
        tell();
        final BlockState now = TinyBlock.of(next);
        if (getBlockState() != now) {
            level.setBlock(worldPosition, now, Block.UPDATE_ALL);
        } else if (left != next.left()) {
            // what hangs on it looks whether its place is still there
            now.updateNeighbourShapes(level, worldPosition, Block.UPDATE_ALL);
            level.updateNeighborsAt(worldPosition, now.getBlock());
        }
    }

    /** Takes the place of a real block that has lost nothing yet. Nobody beside it is told: nothing happened. */
    public static TinyBlockEntity begins(final ServerLevel level, final BlockPos pos, final TinyCells uncut) {
        level.setBlock(pos, TinyBlock.of(uncut), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        final TinyBlockEntity here = (TinyBlockEntity) level.getBlockEntity(pos);
        here.cells = uncut;
        here.setChanged();
        return here;
    }

    /** With one kind alone in it, and no place left, it is that real block, and has what each of them carried. */
    public void heals() {
        final Piece all = level instanceof ServerLevel ? cells.all() : null;
        final ItemStack one = all == null ? ItemStack.EMPTY : all.kind().real(level.registryAccess()).orElse(ItemStack.EMPTY);
        if (one.isEmpty()) return;
        final TinyCells was = cells;
        final BlockState real = Block.updateFromNeighbourShapes(all.state(), level, worldPosition);
        clearContent();
        if (!level.setBlock(worldPosition, real.isAir() ? all.state() : real, Block.UPDATE_ALL)) {
            put(was);
            return;
        }
        Keeper.now().lays((ServerLevel) level, worldPosition, one);
    }

    /** Softer and higher than the large one's, from where it stands. */
    public void sounds(final int spot, final SoundEvent sound, final float pitch) {
        TinyWorks.sounds(this, spot, sound, pitch);
    }

    private void tell() {
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    // ---- chests -----------------------------------------------------------------------------------------------------

    /** What lies in one chest. */
    final class Chest extends SimpleContainer {
        private int spot;
        private int hands;

        Chest(final int spot) {
            super(PLACES);
            this.spot = spot;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            TinyBlockEntity.this.setChanged();
        }

        @Override
        public boolean stillValid(final Player player) {
            return !isRemoved() && chests.get(spot) == this && player.distanceToSqr(Vec3.atCenterOf(worldPosition)) < NEAR * NEAR;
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
            TinyWorks.sounds(TinyBlockEntity.this, spot, opens ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE, 1);
            tell();
        }
    }

    Chest chest(final int spot) {
        return chests.computeIfAbsent(spot, Chest::new);
    }

    /** Takes out all that lies in a chest. */
    public List<ItemStack> empties(final int spot) {
        final Chest c = chests.get(spot);
        return c == null ? List.of() : c.removeAllItems();
    }

    /** For the game's commands, which copy a block and then empty the old one: nothing may fall out of it as well. */
    @Override
    public void clearContent() {
        chests.values().forEach(SimpleContainer::clearContent);
        chests.clear();
        cells = TinyCells.NONE;
        setChanged();
    }

    // ---- carried ----------------------------------------------------------------------------------------------------

    void takes(final Player who, final boolean gets) {
        taker = new Taker(who.getDirection(), who.getMainHandItem().copy(), gets, who);
    }

    /** Turns all that stands in it about its middle, and the chests with what lies in them. */
    void turn(final Rotation by) {
        cells = cells.turned(by);
        final List<Chest> all = List.copyOf(chests.values());
        chests.clear();
        for (final Chest c : all) {
            c.spot = Spot.turned(c.spot, by);
            chests.put(c.spot, c);
        }
    }

    /** From one who looks this way to one who looks north. */
    private static Rotation back(final Direction from) {
        return House.turn(from.getAxis() == Direction.Axis.X ? from.getOpposite() : from);
    }

    /** Neither tiny blocks nor anything in a chest: what can't be read any more may still hold goods. Only the server knows of those. */
    public boolean nothing() {
        return cells.standing() == 0 && chests.values().stream().allMatch(SimpleContainer::isEmpty);
    }

    /** The real block is gone: what was in it lies there as one item, unless the game's rule says that blocks leave nothing. */
    void gone() {
        if (level == null || level.isClientSide) return;
        // of what is left of a real block one gets what the same tool gives of the whole one
        final Piece rest = cells.remains();
        if (rest != null) {
            final BlockState gives = taker.gets ? Yield.of((ServerLevel) level, worldPosition, rest.state(), taker.tool, taker.who) : null;
            cells = cells.became(gives == null ? null : Yield.of(rest, gives, level.registryAccess()));
        }
        final Piece all = cells.all();
        final ItemStack whole = all == null ? ItemStack.EMPTY : all.kind().real(level.registryAccess()).orElse(ItemStack.EMPTY);
        if (!whole.isEmpty()) {
            Block.popResource(level, worldPosition, whole);
        } else if (cells.standing() > 0 && level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)) {
            Block.popResource(level, worldPosition, takeUp(level.registryAccess()));
        }
        empty();
    }

    /** What lies in the chests falls out, and the tiny blocks are nowhere. */
    void empty() {
        if (level == null || level.isClientSide) return;
        chests.values().forEach(c -> Containers.dropContents(level, worldPosition, c));
        clearContent();
    }

    /** All of it as one item, as it was seen last. Each chest that goes along is empty from then on; those the item can't take stay full. */
    private ItemStack takeUp(final HolderLookup.Provider registries) {
        turn(back(taker.looks));
        final CompoundTag all = new CompoundTag();
        all.put(CELLS, cells.save());
        final ListTag list = new ListTag();
        all.put(CHESTS, list);
        Carried out = Carried.of(all, cells);
        for (final Chest c : chests.values()) {
            if (c.isEmpty()) continue;
            try {
                list.add(save(c, registries));
            } catch (final IllegalStateException e) {
                continue; // something the game can't write down, such as a stack too large: it falls as it is
            }
            final Carried more = Carried.of(all, cells);
            if (more.size() > Carried.MOST || all.sizeInBytes() > Carried.MOST_UNPACKED) {
                list.remove(list.size() - 1);
                continue;
            }
            out = more;
            c.clearContent();
        }
        return TinyItem.of(out, components());
    }

    /** Who copies it in creative with all its data gets what the item holds anyway, and not the rest a second time, unpacked and without a limit. */
    @Override
    public void removeComponentsFromTag(final CompoundTag tag) {
        tag.remove(CELLS);
        tag.remove(CHESTS);
    }

    /** From an item. Whoever set it down turns it afterwards. */
    @Override
    protected void applyImplicitComponents(final DataComponentInput from) {
        super.applyImplicitComponents(from);
        final Carried all = from.get(Carried.TYPE.get());
        if (all == null || level == null) return;
        cells = all.cells();
        if (!level.isClientSide) fill(all.tag(), level.registryAccess());
    }

    /** The same as an item, as one sees it who looks this way, but for what lies in the chests. */
    ItemStack copy(final Direction from) {
        final TinyCells now = cells;
        if (copied == null || copiedOf != now || copiedFrom != from) {
            final TinyCells turned = now.turned(back(from));
            final CompoundTag all = new CompoundTag();
            all.put(CELLS, turned.save());
            copied = Carried.of(all, turned);
            copiedOf = now;
            copiedFrom = from;
        }
        return TinyItem.of(copied, components());
    }

    /** On a client: how far a lid is up, 0 to 1. */
    public float lid(final int spot, final float partial) {
        final boolean open = up.contains(spot);
        if (level == null || !moved.containsKey(spot)) return open ? 1 : 0;
        final float way = Math.clamp((float) (level.getGameTime() - moved.get(spot) + (double) partial) / 10, 0, 1);
        return open ? way : 1 - way;
    }

    // ---- saved and sent ---------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(CELLS, cells.save());
        final ListTag list = new ListTag();
        for (final Chest c : chests.values()) if (!c.isEmpty()) list.add(save(c, registries));
        if (!list.isEmpty()) tag.put(CHESTS, list);
    }

    private static CompoundTag save(final Chest c, final HolderLookup.Provider registries) {
        final CompoundTag one = ContainerHelper.saveAllItems(new CompoundTag(), c.getItems(), registries);
        one.putInt(SPOT, c.spot);
        return one;
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        cells = TinyCells.load(tag.getCompound(CELLS), registries);
        fill(tag, registries);
    }

    /** Lays into the chests what was saved of them. */
    private void fill(final CompoundTag tag, final HolderLookup.Provider registries) {
        chests.clear();
        final ListTag list = tag.getList(CHESTS, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            final Chest c = new Chest(list.getCompound(i).getInt(SPOT));
            final NonNullList<ItemStack> items = read(list.getCompound(i), registries);
            for (int slot = 0; slot < items.size(); slot++) c.getItems().set(slot, items.get(slot));
            chests.put(c.spot, c);
        }
    }

    private static NonNullList<ItemStack> read(final CompoundTag chest, final HolderLookup.Provider registries) {
        final NonNullList<ItemStack> items = NonNullList.withSize(PLACES, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(chest, items, registries);
        return items;
    }

    /** What lies in the chests of one that was saved. */
    static List<ItemStack> lies(final CompoundTag tag, final HolderLookup.Provider registries) {
        return tag.getList(CHESTS, Tag.TAG_COMPOUND).stream().flatMap(c -> read((CompoundTag) c, registries).stream()).filter(s -> !s.isEmpty()).toList();
    }

    /** What lies in the chests is nobody's business until one is opened. */
    @Override
    public CompoundTag getUpdateTag(final HolderLookup.Provider registries) {
        final CompoundTag tag = new CompoundTag();
        tag.put(CELLS, cells.looks());
        final IntArrayList open = new IntArrayList();
        for (final Chest c : chests.values()) if (c.hands > 0) open.add(c.spot);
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
        final CompoundTag was = cells.looks();
        if (was.equals(tag.getCompound(CELLS))) return;
        cells = TinyCells.load(tag.getCompound(CELLS), registries);
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 0);
    }
}
