package dev.acemagex.handandhearth.surface;

import dev.acemagex.handandhearth.data.Definitions.Kind;
import dev.acemagex.handandhearth.host.SlotsBlock;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A block with places on its top, one thing to each. A click on a place lays something down or lifts what lies there, and
 * nothing opens; the places are Helve's parts. A click anywhere else on the block fills a pool, if the thing in the hand does
 * (docs/surface.md). The station's file has the ID of the block.
 */
public class SurfaceBlock extends SlotsBlock {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    private final Spots spots;
    private final VoxelShape shape;

    /** @param tool what lifts a finished thing; null for an empty hand */
    public SurfaceBlock(final Properties properties, @Nullable final TagKey<Item> tool, final Grid grid) {
        this(grid.height() < 1 ? properties.noOcclusion() : properties, tool, grid, grid.height());
    }

    /** @param height how high the block is */
    protected SurfaceBlock(final Properties properties, @Nullable final TagKey<Item> tool, final Spots spots, final double height) {
        super(properties, tool);
        this.spots = spots;
        this.shape = box(0, 0, 0, 16, 16 * height, 16);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public final Spots spots() {
        return spots;
    }

    @Override
    public Kind kind() {
        return Kind.places(true, Set.of());
    }

    /** What lies there is lifted by its part, never by a click on the block. */
    @Override
    protected boolean holds(final BlockState state) {
        return false;
    }

    /** What fills a pool here is never placed against it, however full that is; with anything else the block is like any other. */
    @Override
    protected ItemInteractionResult useItemOn(final ItemStack stack, final BlockState state, final Level level, final BlockPos pos, final Player player,
            final InteractionHand hand, final BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || player.isSecondaryUseActive() || !fuel(level, state, stack)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof SurfaceEntity here && fill(server, here, stack, act -> pressed(server, act))
                ? ItemInteractionResult.SUCCESS : ItemInteractionResult.CONSUME;
    }

    @Override
    public BlockState getStateForPlacement(final BlockPlaceContext at) {
        return defaultBlockState().setValue(FACING, at.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(final BlockState state, final Rotation by) {
        return state.setValue(FACING, by.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(final BlockState state, final Mirror by) {
        return state.rotate(by.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        return shape;
    }

    /** How full it is, as the game has it for a chest. */
    @Override
    protected int getAnalogOutputSignal(final BlockState state, final Level level, final BlockPos pos) {
        return level.getBlockEntity(pos) instanceof final SurfaceEntity here && here.lying() > 0 ? 1 + 14 * here.lying() / here.count() : 0;
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return new SurfaceEntity(pos, state);
    }

    @Override
    protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }
}
