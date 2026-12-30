package dev.acemagex.trellis.core.world;

import dev.acemagex.trellis.core.rules.Defs.Species;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Trellis's six tile blocks (the contract's "The tile blocks and their states"). Every one has {@code held}: true while a
 * stint holds it (no random ticks, no trampling, a player's break cancelled by {@link TrellisEvents}), false after, when
 * rocks and obstacles are decoration, grass breaks like vanilla grass, and plants are ordinary crops.
 */
public final class TileBlocks {

    private TileBlocks() {
    }

    public static final BooleanProperty HELD = BooleanProperty.create("held");
    public static final BooleanProperty TILLED = BooleanProperty.create("tilled");
    public static final BooleanProperty RING = BooleanProperty.create("ring");
    public static final BooleanProperty EDGE = BooleanProperty.create("edge");
    public static final IntegerProperty SIZE = IntegerProperty.create("size", 1, 3);
    public static final BooleanProperty TALL = BooleanProperty.create("tall");
    public static final IntegerProperty HEALTH = IntegerProperty.create("health", 1, 4);
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 3);
    public static final BooleanProperty DRY = BooleanProperty.create("dry");
    public static final BooleanProperty POLLINATING = BooleanProperty.create("pollinating");
    public static final BooleanProperty ENCHANTED = BooleanProperty.create("enchanted");
    public static final BooleanProperty DEFENDED = BooleanProperty.create("defended");
    /** The session's mark on a plant it bred: watering never speeds it (the author's F1). Kept after the stint, as it was. */
    public static final BooleanProperty MAGICAL = BooleanProperty.create("magical");
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 2);

    /** What every tile shares: held, no trampling, no random ticks while held. */
    public abstract static class TileBlock extends Block {

        TileBlock(final Properties p) {
            super(p);
        }

        @Override
        protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> b) {
            b.add(HELD);
        }

        @Override
        protected boolean isRandomlyTicking(final BlockState state) {
            return false;
        }

        /** Nothing a held tile is fallen on changes it (no trampling). */
        @Override
        public void fallOn(final Level level, final BlockState state, final BlockPos pos, final Entity entity, final float distance) {
            entity.causeFallDamage(distance, 1.0f, entity.damageSources().fall());
        }
    }

    /**
     * What grows on a tile. Afterwards it stands on its ground as vanilla's plants do, and goes with it; while a garden
     * holds it, only the garden says when it goes.
     */
    public abstract static class Growing extends TileBlock {

        Growing(final Properties p) {
            super(p);
        }

        @Override
        protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
            return state.getValue(HELD) || carries(level.getBlockState(pos.below()));
        }

        /** What it may stand on afterwards: Trellis's own soil, whatever a pack makes of the tag, and all else a plot may be staked on. */
        static boolean carries(final BlockState ground) {
            return ground.getBlock() instanceof Soil || ground.is(GardeningTool.PLOT_GROUND);
        }

        @Override
        protected BlockState updateShape(final BlockState state, final Direction from, final BlockState other, final LevelAccessor level, final BlockPos pos, final BlockPos otherPos) {
            return canSurvive(state, level, pos) ? state : Blocks.AIR.defaultBlockState();
        }
    }

    public static final class Soil extends TileBlock {
        public Soil(final Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(HELD, false).setValue(TILLED, false).setValue(RING, false).setValue(EDGE, false));
        }

        @Override
        protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(TILLED, RING, EDGE);
        }
    }

    public static final class Rock extends TileBlock {
        private static final VoxelShape SMALL = Block.box(2, 0, 2, 14, 6, 14);
        private static final VoxelShape MEDIUM = Block.box(1, 0, 1, 15, 11, 15);

        public Rock(final Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(HELD, false).setValue(SIZE, 1));
        }

        @Override
        protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(SIZE);
        }

        @Override
        protected VoxelShape getShape(final BlockState s, final BlockGetter g, final BlockPos p, final CollisionContext c) {
            return switch (s.getValue(SIZE)) {
                case 1 -> SMALL;
                case 2 -> MEDIUM;
                default -> Block.box(0, 0, 0, 16, 16, 16);
            };
        }

        @Override
        protected List<ItemStack> getDrops(final BlockState s, final LootParams.Builder b) {
            return s.getValue(HELD) ? List.of() : List.of(new ItemStack(TrellisRegistry.ROCK_ITEM.get()));
        }
    }

    public static final class Grass extends Growing {
        private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 12, 14);

        public Grass(final Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(HELD, false).setValue(TALL, false));
        }

        @Override
        protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(TALL);
        }

        @Override
        protected VoxelShape getShape(final BlockState s, final BlockGetter g, final BlockPos p, final CollisionContext c) {
            return SHAPE;
        }
    }

    public static final class Weed extends TileBlock implements EntityBlock {
        private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 12, 14);

        public Weed(final Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(HELD, false).setValue(HEALTH, 1));
        }

        @Override
        protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(HEALTH);
        }

        @Override
        protected VoxelShape getShape(final BlockState s, final BlockGetter g, final BlockPos p, final CollisionContext c) {
            return SHAPE;
        }

        @Override
        public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
            return new TileEntity(pos, state);
        }

        @Override
        protected List<ItemStack> getDrops(final BlockState s, final LootParams.Builder b) {
            return List.of();
        }
    }

    /** A plant: by stage, dry, pollinating, enchanted, defended; its species in its block entity. */
    public static final class Plant extends Growing implements EntityBlock {
        private static final VoxelShape[] SHAPES = { Block.box(0, 0, 0, 16, 4, 16), Block.box(0, 0, 0, 16, 8, 16),
                Block.box(0, 0, 0, 16, 12, 16), Block.box(0, 0, 0, 16, 16, 16) };

        public Plant(final Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(HELD, false).setValue(STAGE, 0).setValue(DRY, false)
                    .setValue(POLLINATING, false).setValue(ENCHANTED, false).setValue(DEFENDED, false).setValue(MAGICAL, false));
        }

        @Override
        protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(STAGE, DRY, POLLINATING, ENCHANTED, DEFENDED, MAGICAL);
        }

        @Override
        protected VoxelShape getShape(final BlockState s, final BlockGetter g, final BlockPos p, final CollisionContext c) {
            return SHAPES[s.getValue(STAGE)];
        }

        @Override
        public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
            return new TileEntity(pos, state);
        }

        /** After the stint, an ordinary crop: it grows by random ticks (C19). */
        @Override
        protected boolean isRandomlyTicking(final BlockState state) {
            return !state.getValue(HELD) && state.getValue(STAGE) < 3;
        }

        @Override
        protected void randomTick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
            if (random.nextInt(5) == 0) level.setBlock(pos, state.setValue(STAGE, state.getValue(STAGE) + 1).setValue(DRY, false), Block.UPDATE_CLIENTS);
        }

        /** Harvested by hand after the stint: one seed of its species; fully grown, two and what its species' data says it leaves. */
        @Override
        protected List<ItemStack> getDrops(final BlockState s, final LootParams.Builder b) {
            if (s.getValue(HELD)) return List.of();
            final BlockEntity be = b.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY);
            if (!(be instanceof TileEntity t) || t.id().isEmpty()) return List.of();
            if (s.getValue(STAGE) < 3) return List.of(SeedItem.of(t.id(), 1));
            final List<ItemStack> out = new ArrayList<>();
            out.add(SeedItem.of(t.id(), 2));
            TrellisData.get().species(t.id()).map(Species::produce).map(ResourceLocation::tryParse).flatMap(BuiltInRegistries.ITEM::getOptional)
                    .ifPresent(item -> out.add(new ItemStack(item)));
            return out;
        }
    }

    public static final class Obstacle extends TileBlock {
        public Obstacle(final Properties p) {
            super(p);
            registerDefaultState(stateDefinition.any().setValue(HELD, false).setValue(VARIANT, 0));
        }

        @Override
        protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(VARIANT);
        }

        @Override
        protected List<ItemStack> getDrops(final BlockState s, final LootParams.Builder b) {
            return s.getValue(HELD) ? List.of() : List.of(new ItemStack(TrellisRegistry.OBSTACLE_ITEM.get()));
        }
    }
}
