package dev.acemagex.cantrip.api.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A block of the staff workshop, worked by hand in the world: its parts stand above it and are clicked there, and no screen opens. A
 * pack registers each under its own ID, with its item, model and drops. What lies on one stays when nobody is near and falls when
 * it is broken; no hopper reaches it. Its {@code facing} is the side it was placed from.
 */
public abstract class WorkshopBlock extends HorizontalDirectionalBlock implements EntityBlock {

    private final VoxelShape shape;

    /** @param height how high the block itself is, in sixteenths: its parts stand above that */
    WorkshopBlock(final Properties properties, final int height) {
        super(properties);
        shape = Block.box(0, 0, 0, 16, height, 16);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return MapCodec.unit(this);
    }

    @Override
    protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(final BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        return shape;
    }

    /** The server swings the arm when something came of it: a client can't tell. */
    @Override
    protected ItemInteractionResult useItemOn(final ItemStack stack, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
        return hand == InteractionHand.MAIN_HAND && WorkshopHooks.get().click(level, pos, player) ? ItemInteractionResult.CONSUME : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    /** For what clicks a block without the game's own way of asking about the hand first. */
    @Override
    protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
        return WorkshopHooks.get().click(level, pos, player) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return WorkshopHooks.get().entity(this, pos, state);
    }

    @Override
    protected void onRemove(final BlockState state, final Level level, final BlockPos pos, final BlockState next, final boolean moved) {
        if (!state.is(next.getBlock())) WorkshopHooks.get().removed(level, pos);
        super.onRemove(state, level, pos, next, moved);
    }
}
