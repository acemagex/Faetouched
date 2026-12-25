package dev.acemagex.handandhearth.site;

import dev.acemagex.handandhearth.data.Definitions.Kind;
import dev.acemagex.handandhearth.surface.SurfaceBlock;
import java.util.EnumMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * A surface of any shape, with handles that a hand works, and as much at home in water: a wheel, a trough, a circle on the
 * ground, a clam (docs/site.md). The world may set one as well as a player. The station's file has the ID of the block.
 */
public final class SiteBlock extends SurfaceBlock implements SimpleWaterloggedBlock {

    /** Whether the pool of any of its handles holds something, so that it turns, or glows. */
    public static final BooleanProperty WORKING = BooleanProperty.create("working");
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    private final Layout layout;
    private final Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);

    /** @param tool what lifts a finished thing; null for an empty hand */
    public SiteBlock(final Properties properties, @Nullable final TagKey<Item> tool, final Layout layout) {
        // light gets into it: its readings are taken at the site itself
        super(properties.noOcclusion(), tool, layout, 1);
        this.layout = layout;
        for (final Direction front : Direction.Plane.HORIZONTAL) shapes.put(front, Shapes.create(layout.body().box(front).move(0.5, 0, 0.5)));
        registerDefaultState(defaultBlockState().setValue(WORKING, false).setValue(WATERLOGGED, false));
    }

    public Layout layout() {
        return layout;
    }

    @Override
    public Kind kind() {
        return Kind.places(true, layout.handles().keySet());
    }

    /** A machine that clicks as a player does cannot hold a key down: each of its clicks is a turn of a handle. */
    @Override
    protected ItemInteractionResult useItemOn(final ItemStack stack, final BlockState state, final Level level, final BlockPos pos, final Player player,
            final InteractionHand hand, final BlockHitResult hit) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof final FakePlayer machine && !fuel(level, state, stack)
                && level.getBlockEntity(pos) instanceof final SiteEntity here && here.clicked(machine)) return ItemInteractionResult.SUCCESS;
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        return shapes.get(state.getValue(FACING));
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return new SiteEntity(pos, state);
    }

    // ---- water ---------------------------------------------------------------------------------------------------------

    @Override
    public BlockState getStateForPlacement(final BlockPlaceContext at) {
        return super.getStateForPlacement(at).setValue(WATERLOGGED, at.getLevel().getFluidState(at.getClickedPos()).getType() == Fluids.WATER);
    }

    @Override
    protected FluidState getFluidState(final BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState updateShape(final BlockState state, final Direction side, final BlockState neighbour, final LevelAccessor level, final BlockPos pos, final BlockPos from) {
        if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return super.updateShape(state, side, neighbour, level, pos, from);
    }

    @Override
    protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(WORKING, WATERLOGGED);
    }
}
