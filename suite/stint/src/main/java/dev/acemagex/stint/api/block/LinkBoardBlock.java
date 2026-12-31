package dev.acemagex.stint.api.block;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A board a sheet is linked on ({@code stint:link}; since 0.29.0, docs/linking.md): a pack registers it under its own ID, with its item, model and drop,
 * and names the target file whose sequence says what is linked here. It is two pixels thick, and is put down flat, or upright
 * against the side of a block. Loose rings are laid on it by a use, and what lies there is lifted off, as far linked as it is, by
 * sneaking with an empty hand; it falls when the board goes. So a subclass has no drop to care for but the board's own.
 */
public class LinkBoardBlock extends Block implements EntityBlock {

    /** Lying, the side its first row is farthest from: where the player stood who put it down. Upright, its front. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty UPRIGHT = BooleanProperty.create("upright");

    private static final VoxelShape FLAT = Block.box(0, 0, 0, 16, 2, 16);
    private static final VoxelShape SOUTH = Block.box(0, 0, 0, 16, 16, 2);
    private static final VoxelShape NORTH = Block.box(0, 0, 14, 16, 16, 16);
    private static final VoxelShape EAST = Block.box(0, 0, 0, 2, 16, 16);
    private static final VoxelShape WEST = Block.box(14, 0, 0, 16, 16, 16);

    private final ResourceLocation target;

    /** @param target the target file (of {@code data/<namespace>/stint/target/}) whose sequence has the {@code stint:link} step */
    public LinkBoardBlock(final Properties properties, final ResourceLocation target) {
        super(properties);
        this.target = Objects.requireNonNull(target, "target");
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(UPRIGHT, false));
    }

    public final ResourceLocation target() {
        return target;
    }

    @Override
    protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, UPRIGHT);
    }

    @Override
    public BlockState getStateForPlacement(final BlockPlaceContext at) {
        final Direction side = at.getClickedFace();
        final boolean upright = side.getAxis().isHorizontal();
        return defaultBlockState().setValue(UPRIGHT, upright).setValue(FACING, upright ? side : at.getHorizontalDirection().getOpposite());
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
        if (!state.getValue(UPRIGHT)) return FLAT;
        return switch (state.getValue(FACING)) {
            case SOUTH -> SOUTH;
            case EAST -> EAST;
            case WEST -> WEST;
            default -> NORTH;
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player,
            final InteractionHand hand, final BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide()) LinkBoardHooks.get().used(held, level, pos, player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onRemove(final BlockState state, final Level level, final BlockPos pos, final BlockState next, final boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide()) LinkBoardHooks.get().gone(level, pos);
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return LinkBoardHooks.get().entity(pos, state);
    }
}
