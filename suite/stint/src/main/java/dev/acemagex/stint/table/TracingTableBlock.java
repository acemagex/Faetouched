package dev.acemagex.stint.table;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** {@code stint:tracing_table} (0.31.0, docs/tracing-table.md): lower than a workbench, so that whoever stands at it looks down onto what lies there. */
public final class TracingTableBlock extends BaseEntityBlock {

    private static final MapCodec<TracingTableBlock> CODEC = simpleCodec(TracingTableBlock::new);
    /** How high its top is, in blocks. */
    public static final double TOP = 0.625;
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 16 * TOP, 16);

    TracingTableBlock(final Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<TracingTableBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(final BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean isPathfindable(final BlockState state, final PathComputationType type) {
        return false;
    }

    /** Every use of the main hand is the table's, an empty one too. */
    @Override
    protected ItemInteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player,
                                              final InteractionHand hand, final BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide()) TracingTables.used(held, level, pos, player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onRemove(final BlockState state, final Level level, final BlockPos pos, final BlockState next, final boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide()) TracingTables.gone(level, pos);
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return new TracingTableEntity(pos, state);
    }
}
