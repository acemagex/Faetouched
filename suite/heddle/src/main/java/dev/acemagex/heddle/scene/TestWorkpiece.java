package dev.acemagex.heddle.scene;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;
import dev.acemagex.heddle.api.CellChanges;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellShapes;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/**
 * The walkable carved test block, {@code heddle:test_workpiece} (0.13.0, api-sketch-0.13.md, section 10.3; allowed by the
 * plan session as a test piece like {@code heddle:test_guard}): registered only when the test switch is on ({@code -Dheddle.test=true} or {@code /heddle test on}), on
 * both sides; nothing in the jar's normal path, the pack or any data file names it. A block entity holds a 16-a-block grid
 * of one block; its collision and outline shapes are the cells exactly ({@link CellShapes}, the author's answer 96), built
 * at each change into a volatile field (pathfinding and render regions read shapes off the server and client threads);
 * the block is made with {@code dynamicShape()}, so no state caches a shape at load, draws nothing itself
 * ({@code RenderShape.INVISIBLE}: the carve test draws it as a body) and sends its grid to clients in its update packet.
 * A world saved with the block loads without the switch with the block gone (testing.md says so). Internal.
 */
public final class TestWorkpiece {

    private static final Logger LOG = LogUtils.getLogger();
    public static final String NAME = "test_workpiece";

    private static DeferredHolder<Block, Block> block;
    private static DeferredHolder<BlockEntityType<?>, BlockEntityType<Entity>> entityType;

    private TestWorkpiece() {
    }

    /** Registers the block and its block entity type (called only under the test switch). */
    public static void register(final IEventBus modBus) {
        final DeferredRegister<Block> blocks = DeferredRegister.create(Registries.BLOCK, "heddle");
        final DeferredRegister<BlockEntityType<?>> types = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "heddle");
        block = blocks.register(NAME, () -> new WorkpieceBlock(BlockBehaviour.Properties.of().strength(0.5F).noOcclusion().dynamicShape()));
        entityType = types.register(NAME, () -> BlockEntityType.Builder.of(Entity::new, block.get()).build(null));
        blocks.register(modBus);
        types.register(modBus);
    }

    /** Whether the block is registered (the test switch is on). */
    public static boolean registered() {
        return block != null;
    }

    public static Block block() {
        return block.get();
    }

    /** The block. */
    static final class WorkpieceBlock extends BaseEntityBlock {
        static final MapCodec<WorkpieceBlock> CODEC = simpleCodec(WorkpieceBlock::new);

        WorkpieceBlock(final BlockBehaviour.Properties p) {
            super(p);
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
            return new Entity(pos, state);
        }

        @Override
        protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext ctx) {
            return level.getBlockEntity(pos) instanceof Entity e ? e.shape : Shapes.block();
        }

        @Override
        protected VoxelShape getCollisionShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext ctx) {
            return level.getBlockEntity(pos) instanceof Entity e ? e.shape : Shapes.block();
        }
    }

    /** The block entity: the grid, and its shape. */
    public static final class Entity extends BlockEntity {
        private CellGrid grid = CellGrid.full(16, 16, 16, 16);
        private volatile VoxelShape shape = Shapes.block();

        Entity(final BlockPos pos, final BlockState state) {
            super(entityType.get(), pos, state);
        }

        public CellGrid grid() {
            return grid;
        }

        public VoxelShape shape() {
            return shape;
        }

        /** A new grid (placing, resetting): its shape built, saved and sent. */
        public void setGrid(final CellGrid g) {
            grid = g;
            refresh();
        }

        /** Cells carved away: one change, the shape rebuilt, saved and sent. */
        public CellChanges carve(final IntList cells) {
            final CellChanges c = grid.remove(cells);
            if (!c.isEmpty()) refresh();
            return c;
        }

        /** The grid changed in place (the carve test's replay): the shape rebuilt, saved and sent. */
        public void refresh() {
            shape = CellShapes.blockShape(grid.mask(), 0, 0, 0);
            setChanged();
            if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }

        @Override
        protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            CellGrid.CODEC.encodeStart(NbtOps.INSTANCE, grid).ifSuccess(t -> tag.put("cells", t));
        }

        @Override
        protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            final Tag t = tag.get("cells");
            if (t == null) return;
            CellGrid.CODEC.parse(NbtOps.INSTANCE, t).resultOrPartial(e -> LOG.warn("Heddle: a test workpiece's cells did not read: {}", e)).ifPresent(g -> {
                grid = g;
                shape = CellShapes.blockShape(g.mask(), 0, 0, 0);
            });
        }

        @Override
        public CompoundTag getUpdateTag(final HolderLookup.Provider registries) {
            return saveWithoutMetadata(registries);
        }

        @Override
        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }
    }
}
