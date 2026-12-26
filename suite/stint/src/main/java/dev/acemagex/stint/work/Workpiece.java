package dev.acemagex.stint.work;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;
import dev.acemagex.heddle.api.CellChanges;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellShapes;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.data.HandRule;
import dev.acemagex.stint.run.Engine;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/**
 * The workpiece block, {@code stint:workpiece} (0.7.0, docs/api-sketch-0.7.md, section 2): a block whose block entity
 * holds a grid of cells, 16 a block, carved only by the server ({@code stint:carve}). Its collision and outline shapes
 * are the cells exactly (Heddle's {@link CellShapes}, the author's answer 96 A), built at each change into a volatile
 * field (shapes are read off the server thread: pathfinding, the client's render regions); made with
 * {@code dynamicShape()} so no state caches a shape at load; drawn by the carve step's client half as a Heddle body
 * ({@code RenderShape.INVISIBLE}). Clients get the grid whole with the chunk, and with each change in the block entity's
 * update packet together with the last changes, so a client holding the grid applies them (keeping its predictions) and
 * any other takes the grid whole. No block item: a workpiece is placed by code, from an item or from none. One placed from an
 * item (0.14.0) keeps it and gives it back, with the work done on it ({@link HalfWorked}), until it is used ({@link Entity#use});
 * any other gives nothing.
 * Internal: other mods reach it through {@code StintApi.workpieces()}.
 */
public final class Workpiece {

    private static final Logger LOG = LogUtils.getLogger();
    public static final String NAME = "workpiece";
    /** Cells a block side; the only resolution of a workpiece in 0.7.0 (section 2.6). */
    public static final int RESOLUTION = 16;
    /** Changes kept for the next update packet at most (more between two broadcasts: the client takes the grid whole). */
    public static final int RING = 64;

    /**
     * Set by Stint's client half: told of each change a client applied, with the block's position, so a shown body keeps
     * this client's predictions ({@code BodyHandle.apply}); and with {@code null} changes when the grid was taken whole.
     * Common code holds only the function, never a client class (rule 4).
     */
    public static volatile BiConsumer<BlockPos, CellChanges> clientChanges;

    /**
     * Set by Stint's client half: told when a workpiece's block entity is loaded on this client (true) or goes (false),
     * so every loaded workpiece is drawn, with a stint or without (the analyst's check, finding 4).
     */
    public static volatile BiConsumer<BlockPos, Boolean> clientLife;

    /** Which part of a workpiece a block is: one by itself, or the two of a tall one (a log two blocks high, B-197). */
    public enum Part implements net.minecraft.util.StringRepresentable {
        SINGLE, LOWER, UPPER;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final net.minecraft.world.level.block.state.properties.EnumProperty<Part> PART =
            net.minecraft.world.level.block.state.properties.EnumProperty.create("part", Part.class);

    private static DeferredHolder<Block, Block> block;
    private static DeferredHolder<BlockEntityType<?>, BlockEntityType<Entity>> entityType;

    private Workpiece() {
    }

    /** Registers the block and its block entity type, always (not a test piece). */
    public static void register(final IEventBus modBus) {
        final DeferredRegister<Block> blocks = DeferredRegister.create(Registries.BLOCK, "stint");
        final DeferredRegister<BlockEntityType<?>> types = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "stint");
        // forceSolidOn: with a dynamic shape nothing is cached, so the game would read it as not solid (fluids would wash it
        // away, it would leave the motion heightmap); pushReaction BLOCK: a piston never moves the grid (analyst's check, 6)
        block = blocks.register(NAME, () -> new WorkpieceBlock(BlockBehaviour.Properties.of().strength(2.0F).sound(SoundType.WOOD)
                .noOcclusion().dynamicShape().forceSolidOn().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                .isViewBlocking((s, l, p) -> false).isSuffocating((s, l, p) -> false)));
        entityType = types.register(NAME, () -> BlockEntityType.Builder.of(Entity::new, block.get()).build(null));
        blocks.register(modBus);
        types.register(modBus);
    }

    public static Block block() {
        return block.get();
    }

    public static boolean is(final BlockState state) {
        return block != null && block.isBound() && state.is(block.get());
    }

    /** The part a state is; empty for another block's. */
    public static Optional<Part> part(final BlockState state) {
        return is(state) ? Optional.of(state.getValue(PART)) : Optional.empty();
    }

    /** The block entity a place's workpiece keeps its cells in: its own, or for a tall one's upper block the one below. */
    public static Optional<Entity> at(final BlockGetter level, final BlockPos pos) {
        final BlockPos p = part(level.getBlockState(pos)).orElse(null) == Part.UPPER ? pos.below() : pos;
        return level.getBlockEntity(p) instanceof Entity e ? Optional.of(e) : Optional.empty();
    }

    /**
     * The one workpiece a target's members are: a single one, or the lower and upper block of one tall piece. Empty for
     * anything else: a blob's members are found by their block, so two single workpieces beside each other are one blob.
     */
    public static Optional<Entity> whole(final BlockGetter level, final java.util.List<BlockPos> members) {
        if (members.isEmpty()) return Optional.empty();
        final BlockPos low = members.get(0);
        final Optional<Part> part = part(level.getBlockState(low));
        final boolean one = members.size() == 1 && part.equals(Optional.of(Part.SINGLE));
        final boolean tall = members.size() == 2 && part.equals(Optional.of(Part.LOWER)) && members.get(1).equals(low.above())
                && part(level.getBlockState(low.above())).equals(Optional.of(Part.UPPER));
        return one || tall ? at(level, low) : Optional.empty();
    }

    /** Whether a grid is one a workpiece can have: one block, or two high. */
    static boolean fits(final CellGrid g) {
        return g.resolution() == RESOLUTION && g.nx() == RESOLUTION && g.nz() == RESOLUTION && (g.ny() == RESOLUTION || g.ny() == 2 * RESOLUTION);
    }

    /** Server: the workpieces among a target's members are used up: what they were placed from is spent (0.14.0). */
    public static void use(final BlockGetter level, final java.util.List<BlockPos> members) {
        for (final BlockPos m : members) at(level, m).ifPresent(Entity::use);
    }

    /** The block. */
    static final class WorkpieceBlock extends BaseEntityBlock {
        static final MapCodec<WorkpieceBlock> CODEC = simpleCodec(WorkpieceBlock::new);

        WorkpieceBlock(final BlockBehaviour.Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(PART, Part.SINGLE));
        }

        @Override
        protected void createBlockStateDefinition(final net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> b) {
            b.add(PART);
        }

        /** A tall piece is two blocks or none: when one goes, so does the other. */
        @Override
        protected BlockState updateShape(final BlockState state, final net.minecraft.core.Direction toward, final BlockState neighbour,
                                         final net.minecraft.world.level.LevelAccessor level, final BlockPos pos, final BlockPos at) {
            final boolean gone = switch (state.getValue(PART)) {
                case LOWER -> toward == net.minecraft.core.Direction.UP && part(neighbour).orElse(null) != Part.UPPER;
                case UPPER -> toward == net.minecraft.core.Direction.DOWN && part(neighbour).orElse(null) != Part.LOWER;
                case SINGLE -> false;
            };
            return gone ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : super.updateShape(state, toward, neighbour, level, pos, at);
        }

        /**
         * What a piece gives back ({@link Entity#returns}), whatever breaks it. Only the block that holds the grid has it, so a tall
         * piece pays once: its other block goes with it, or takes it along ({@link #updateShape}).
         */
        @Override
        protected List<ItemStack> getDrops(final BlockState state, final LootParams.Builder params) {
            final List<ItemStack> drops = super.getDrops(state, params);
            if (!(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof Entity e) ) return drops;
            final ItemStack back = e.returns(params.getLevel());
            if (back.isEmpty()) return drops;
            final List<ItemStack> with = new ArrayList<>(drops);
            with.add(back);
            return with;
        }

        /** A creative break drops nothing: the lower block goes first, silently, when the upper one is broken. */
        @Override
        public BlockState playerWillDestroy(final Level level, final BlockPos pos, final BlockState state, final Player player) {
            if (!level.isClientSide() && player.isCreative() && state.getValue(PART) == Part.UPPER) at(level, pos).ifPresent(Entity::use);
            return super.playerWillDestroy(level, pos, state, player);
        }

        @Override
        protected MapCodec<? extends BaseEntityBlock> codec() {
            return CODEC;
        }

        @Override
        protected RenderShape getRenderShape(final BlockState state) {
            return RenderShape.INVISIBLE;
        }

        @Override
        public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
            return state.getValue(PART) == Part.UPPER ? null : new Entity(pos, state);
        }

        /**
         * The outline: on a client, the cells less this client's predicted chips, so aiming into a chip just taken finds the
         * body. To a player about to lift the piece it is the full block: sneaking lowers the eye, and a thin piece would slip
         * out of the crosshair.
         */
        @Override
        protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext ctx) {
            if (ctx instanceof EntityCollisionContext e && e.getEntity() instanceof Player p && HalfWorked.lifting(p)
                    && at(level, pos).filter(Entity::liftable).isPresent()) return Shapes.block();
            return ofCells(state, level, pos, true);
        }

        /** Mobs plan their paths through the live shape (the default asks a getter with no block entity: a whole block). */
        @Override
        protected boolean isPathfindable(final BlockState state, final net.minecraft.world.level.pathfinder.PathComputationType type) {
            return false;
        }

        /** Constant, so render threads never read the block entity for ambient occlusion. */
        @Override
        protected float getShadeBrightness(final BlockState state, final BlockGetter level, final BlockPos pos) {
            return 1.0F;
        }

        @Override
        protected VoxelShape getCollisionShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext ctx) {
            return ofCells(state, level, pos, false);
        }

        /** This block's part of the cells; a tall piece's upper block reads them from the block entity below it. */
        private static VoxelShape ofCells(final BlockState state, final BlockGetter level, final BlockPos pos, final boolean outline) {
            final boolean upper = state.getValue(PART) == Part.UPPER;
            if (!(level.getBlockEntity(upper ? pos.below() : pos) instanceof Entity e)) return Shapes.block();
            final Shaped s = outline ? e.outline : e.shape;
            return upper ? s.upper() : s.lower();
        }

        @Override
        protected boolean propagatesSkylightDown(final BlockState state, final BlockGetter level, final BlockPos pos) {
            return true;
        }

        @Override
        protected int getLightBlock(final BlockState state, final BlockGetter level, final BlockPos pos) {
            return 0;
        }
    }

    /** What a right-click would do on a piece that no stint is on (0.22.0). */
    public enum Next {
        NOTHING, START, GO_ON;

        private static final Next[] ALL = values();

        /**
         * Nothing is said of a piece that is used up, most often ruined or done. One placed by code keeps no word of that, so of
         * those only a whole one is spoken of.
         *
         * @param placed whether it was placed from an item
         * @param fresh whether it is whole, and keeps no stint it was lifted off with
         * @param taken whether some target file would take it, asked last
         */
        static Next of(final boolean placed, final boolean used, final boolean fresh, final java.util.function.BooleanSupplier taken) {
            if (used || !placed && !fresh || !taken.getAsBoolean()) return NOTHING;
            return fresh ? START : GO_ON;
        }

        static Next read(final int sent) {
            return sent >= 0 && sent < ALL.length ? ALL[sent] : NOTHING;
        }
    }

    /** The cells' shape in each block of a piece ({@code upper}: empty for a single one). */
    record Shaped(VoxelShape lower, VoxelShape upper) {
        static Shaped of(final CellGrid g) {
            final dev.acemagex.heddle.api.CellMask m = g.mask();
            return new Shaped(CellShapes.blockShape(m, 0, 0, 0), g.ny() > RESOLUTION ? CellShapes.blockShape(m, 0, 1, 0) : Shapes.empty());
        }
    }

    /** The block entity: the grid, its shape, and the last changes for the update packet. */
    public static final class Entity extends BlockEntity {
        private static final String FROM = "from";
        private static final String USED = "used";
        private static final String WORK = "work";
        /** Sent to clients in place of the three above: whether the piece can be lifted off. */
        private static final String LIFTABLE = "liftable";
        private CellGrid grid;
        private volatile Shaped shape;
        /** The outline shape: the cells, less this client's predicted chips (on a server, always the cells). */
        private volatile Shaped outline;
        /** The pattern this piece is to be carved into, for a carve step whose guide is the workpiece's own (B-197). */
        private Optional<net.minecraft.resources.ResourceLocation> pattern = Optional.empty();
        /** The one item it was placed from (0.14.0); empty when placed by code. The server's: never sent. */
        private ItemStack from = ItemStack.EMPTY;
        /** Whether it is used up, so that the item is not given back. */
        private boolean used;
        /** The stint it was lifted off with, until the next touch takes it up; null for none. */
        private CompoundTag work;
        /** Client only: what the server last said of {@link #liftable}. */
        private boolean told;
        /** Sent to clients beside it (0.22.0): what a right-click would do here, as {@link Next}'s number. */
        private static final String NEXT = "next";
        /** Client only: what the server last said of {@link #next}. */
        private Next toldNext = Next.NOTHING;
        /** Client only: what the server last said of {@link #tool}. */
        private List<String> toldTool = List.of();
        /** Client only: cells this client has chipped and the server has not yet confirmed, with when. Client thread. */
        private final java.util.Map<Integer, Long> predicted = new java.util.HashMap<>();
        /** The changes since the last update packet was built (the server's half): sent beside the whole grid. */
        private final Deque<CellChanges> recent = new ArrayDeque<>();

        Entity(final BlockPos pos, final BlockState state) {
            super(entityType.get(), pos, state);
            grid = fresh();
            shape = Shaped.of(grid);
            outline = shape;
        }

        /** A whole grid of this piece's height, known from its block state before any data has come. */
        private CellGrid fresh() {
            return CellGrid.full(RESOLUTION, RESOLUTION, height(), RESOLUTION);
        }

        private int height() {
            return getBlockState().getValue(PART) == Part.LOWER ? 2 * RESOLUTION : RESOLUTION;
        }

        public Optional<net.minecraft.resources.ResourceLocation> pattern() {
            return pattern;
        }

        /** Server: names the pattern it is to be carved into. */
        public void pattern(final Optional<net.minecraft.resources.ResourceLocation> id) {
            pattern = id;
            setChanged();
        }

        /** Server: the one item it was placed from. */
        void from(final ItemStack one) {
            from = one;
            used = false;
            work = null;
            setChanged();
        }

        /** Server: a copy of the item it was placed from, used or not; empty when it was placed by code. */
        ItemStack from() {
            return from.copy();
        }

        boolean used() {
            return used;
        }

        /**
         * Server: what breaking it or taking it back gives, until it is used: the item it was placed from while it is as it
         * was placed, else that item half worked, with its cells and its stint. Asked as it goes: the stint's inputs go with it.
         */
        ItemStack returns(final ServerLevel level) {
            if (!liftable()) return ItemStack.EMPTY;
            final Engine engine = Stint.engine();
            // a stint nobody has taken up again is the piece's own, whatever record was left at its place
            final Optional<CompoundTag> with = work().or(() -> engine == null ? Optional.empty() : engine.carry(level, this));
            if (with.isEmpty() && grid.solidCount() == grid.size()) return from.copy();
            return HalfWorked.of(new HalfWorked.Kept(from, grid, pattern, with), level.registryAccess());
        }

        /** Whether it has anything to give back: placed from an item, not used, and some of it left. */
        public boolean liftable() {
            if (level != null && level.isClientSide()) return told;
            return !used && !from.isEmpty() && grid.solidCount() > 0;
        }

        /** What a right-click would do while no stint is on it (0.22.0), for the words beside it. On a client, as last told. */
        public Next next() {
            if (level != null && level.isClientSide()) return toldNext;
            final Engine engine = Stint.engine();
            return engine == null ? Next.NOTHING : Next.of(!from.isEmpty(), used, work == null && grid.solidCount() == grid.size(), () -> engine.takes(this));
        }

        /**
         * What that right-click asks of the hand (0.24.0), for the words beside it: rules as text ({@link HandRule}),
         * none when any stack will do. On a client, as last told.
         */
        public List<String> tool() {
            if (level != null && level.isClientSide()) return toldTool;
            final Engine engine = Stint.engine();
            return engine == null || next() == Next.NOTHING ? List.of() : engine.tool(this);
        }

        /** Server: what clients are told of it beside its cells. */
        private void tell(final CompoundTag tag) {
            tag.putBoolean(LIFTABLE, liftable());
            tag.putByte(NEXT, (byte) next().ordinal());
            HandRule.put(tag, tool());
        }

        /** Client: what {@link #tell} wrote. */
        private void hear(final CompoundTag tag) {
            told = tag.getBoolean(LIFTABLE);
            toldNext = Next.read(tag.getByte(NEXT));
            toldTool = HandRule.get(tag);
        }

        /** Server: it did not go after all. */
        void unuse() {
            used = false;
            setChanged();
        }

        /** Server: the stint it was lifted off with, while nobody has taken it up again. */
        public Optional<CompoundTag> work() {
            return Optional.ofNullable(work).map(CompoundTag::copy);
        }

        /** Server: its stint is a record again. */
        public void takenUp() {
            work = null;
            setChanged();
        }

        /** Server: put down again as it was lifted off: the same cells, under the same identity its carve step knows. */
        void putDown(final HalfWorked.Kept kept) {
            from(kept.from());
            work = kept.work().map(CompoundTag::copy).orElse(null);
            pattern = kept.pattern();
            grid = kept.cells();
            recent.clear();
            changed();
        }

        /** Server: it is used up: its item is spent. */
        void use() {
            if (used || from.isEmpty()) return;
            used = true;
            setChanged();
            if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        /** The grid itself: the server's truth, or a client's copy. Change it only through {@link #carve} and {@link #reset}. */
        public CellGrid grid() {
            return grid;
        }

        /** The cells' shape in this piece's only or lower block. */
        public VoxelShape shape() {
            return shape.lower();
        }

        /** Server: cells carved away, one change; the shape rebuilt, the change saved and sent. */
        public CellChanges carve(final IntList cells) {
            final CellChanges c = grid.remove(cells);
            changed(c);
            return c;
        }

        /**
         * Server: a change already made to {@link #grid()} in place (Heddle's {@code CellReplay} removes the cells it
         * keeps as it goes): kept for the update packet, the shape rebuilt, saved and sent.
         */
        public void changed(final CellChanges c) {
            if (c.isEmpty()) return;
            recent.addLast(c);
            while (recent.size() > RING) recent.removeFirst();
            changed();
        }

        /** Server: a whole grid again (a new identity), placed from no item, sent whole. */
        public void reset() {
            from(ItemStack.EMPTY);
            grid = fresh();
            recent.clear();
            changed();
        }

        private void changed() {
            shape = Shaped.of(grid);
            outline = shape;
            setChanged();
            if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        @Override
        protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            pattern.ifPresent(p -> tag.putString("pattern", p.toString()));
            CellGrid.CODEC.encodeStart(NbtOps.INSTANCE, grid).ifSuccess(t -> tag.put("cells", t));
            if (from.isEmpty()) return;
            tag.put(FROM, from.save(registries));
            if (used) tag.putBoolean(USED, true);
            if (work != null) tag.put(WORK, work.copy());
        }

        @Override
        protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            pattern = tag.contains("pattern") ? Optional.ofNullable(net.minecraft.resources.ResourceLocation.tryParse(tag.getString("pattern"))) : Optional.empty();
            from = tag.contains(FROM) ? ItemStack.parseOptional(registries, tag.getCompound(FROM)) : ItemStack.EMPTY;
            used = tag.getBoolean(USED);
            work = tag.contains(WORK, Tag.TAG_COMPOUND) ? tag.getCompound(WORK).copy() : null;
            hear(tag);
            final Tag t = tag.get("cells");
            if (t == null) return;
            CellGrid.CODEC.parse(NbtOps.INSTANCE, t).resultOrPartial(e -> LOG.warn("Stint: a workpiece's cells at {} did not read ({}); it reads as whole", worldPosition, e))
                    .ifPresent(this::take);
        }

        private void take(final CellGrid g) {
            if (!fits(g) || g.ny() != height()) {
                LOG.warn("Stint: a workpiece's cells at {} are {}, not {} high at {}: it reads as whole", worldPosition, g, height(), RESOLUTION);
                return;
            }
            grid = g;
            recent.clear();
            predicted.clear();
            shape = Shaped.of(g);
            outline = shape;
        }

        @Override
        public CompoundTag getUpdateTag(final HolderLookup.Provider registries) {
            final CompoundTag tag = saveWithoutMetadata(registries);
            tag.remove(FROM);
            tag.remove(USED);
            tag.remove(WORK);
            tell(tag);
            return tag;
        }

        /** Each change: the whole grid and the changes since the last packet, built once per broadcast for every tracking player. */
        @Override
        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this, (be, registries) -> ((Entity) be).packetTag());
        }

        /** The update packet's tag: the whole grid and the changes since the last one (drained: the next carries only newer ones). */
        public CompoundTag packetTag() {
            final CompoundTag tag = new CompoundTag();
            CellGrid.CODEC.encodeStart(NbtOps.INSTANCE, grid).ifSuccess(t -> tag.put("cells", t));
            final ListTag list = new ListTag();
            for (final CellChanges c : recent) CellChanges.CODEC.encodeStart(NbtOps.INSTANCE, c).ifSuccess(list::add);
            recent.clear();
            tag.put("changes", list);
            tell(tag);
            return tag;
        }

        /**
         * Client: a change packet. When this client already stands at the grid's newest version, nothing; when the
         * changes follow on from its version, they are applied in order (a shown body keeps this client's predictions);
         * otherwise the grid is taken whole.
         */
        @Override
        public void onDataPacket(final Connection net, final ClientboundBlockEntityDataPacket pkt, final HolderLookup.Provider registries) {
            final CompoundTag tag = pkt.getTag();
            hear(tag);
            final List<CellChanges> changes = new ArrayList<>();
            for (final Tag t : tag.getList("changes", Tag.TAG_COMPOUND)) CellChanges.CODEC.parse(NbtOps.INSTANCE, t).result().ifPresent(changes::add);
            final Tag whole = tag.get("cells");
            final CellGrid incoming = whole == null ? null : CellGrid.CODEC.parse(NbtOps.INSTANCE, whole).result().orElse(null);
            if (incoming == null) return;
            final List<CellChanges> applied = Sync.apply(grid, changes, incoming.id(), incoming.version());
            final BiConsumer<BlockPos, CellChanges> tell = clientChanges;
            if (applied != null) {
                if (applied.isEmpty()) return;
                shape = Shaped.of(grid);
                prune(0);
                if (tell != null) for (final CellChanges c : applied) tell.accept(worldPosition, c);
            } else {
                take(incoming);
                if (tell != null) tell.accept(worldPosition, null);
            }
        }

        /** Client: the chunk's data (a player starting to watch it): the grid whole. */
        @Override
        public void handleUpdateTag(final CompoundTag tag, final HolderLookup.Provider registries) {
            super.handleUpdateTag(tag, registries);
            final BiConsumer<BlockPos, CellChanges> tell = clientChanges;
            if (tell != null) tell.accept(worldPosition, null);
        }

        @Override
        public void onLoad() {
            super.onLoad();
            final BiConsumer<BlockPos, Boolean> life = clientLife;
            if (level != null && level.isClientSide() && life != null) life.accept(worldPosition, true);
        }

        @Override
        public void setRemoved() {
            super.setRemoved();
            final BiConsumer<BlockPos, Boolean> life = clientLife;
            if (level != null && level.isClientSide() && life != null) life.accept(worldPosition, false);
        }

        @Override
        public void onChunkUnloaded() {
            super.onChunkUnloaded();
            final BiConsumer<BlockPos, Boolean> life = clientLife;
            if (level != null && level.isClientSide() && life != null) life.accept(worldPosition, false);
        }

        /** Client: this client's own chips, out of the outline shape at once (collision keeps the server's cells). */
        public void predict(final IntList cells) {
            final long now = System.currentTimeMillis();
            for (int i = 0; i < cells.size(); i++) predicted.put(cells.getInt(i), now);
            prune(0);
        }

        /** Client: whether any prediction is still waiting for the server. */
        public boolean predicting() {
            return !predicted.isEmpty();
        }

        /**
         * Client: drops predictions the server confirmed (the cell gone) or older than {@code millis} (0: never by age, only
         * confirmations), and rebuilds the outline shape.
         */
        public void prune(final long millis) {
            final long now = System.currentTimeMillis();
            predicted.entrySet().removeIf(e -> !grid.solid(e.getKey()) || (millis > 0 && now - e.getValue() > millis));
            if (predicted.isEmpty()) {
                outline = shape;
                return;
            }
            final CellGrid less = grid.copy();
            final IntArrayList gone = new IntArrayList();
            for (final int c : predicted.keySet()) gone.add(c);
            less.remove(gone);
            outline = Shaped.of(less);
        }
    }
}
