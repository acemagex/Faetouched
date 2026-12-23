package dev.acemagex.workshoptrial;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** One of the workshop's blocks. The parts worked by hand float above it: a crosshair must not meet the block first. */
public final class TrialBlock extends BaseEntityBlock {

    public enum Kind {
        STAND(4), CUTTER(12), STONE(14);

        final int height;

        Kind(final int height) {
            this.height = height;
        }

        /** The block's top, measured from the top of a whole block, where a scene's anchor sits. */
        public double top() {
            return height / 16.0 - 1;
        }
    }

    private final Kind kind;
    private final VoxelShape shape;

    public TrialBlock(final Properties properties, final Kind kind) {
        super(properties);
        this.kind = kind;
        this.shape = Block.box(0, 0, 0, 16, kind.height, 16);
    }

    public Kind kind() {
        return kind;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(p -> new TrialBlock(p, kind));
    }

    @Override
    protected RenderShape getRenderShape(final BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        return shape;
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return new TrialEntity(pos, state);
    }

    /** A click on the block itself, past every part. It is always used up, or a staff in hand would cast. */
    @Override
    protected ItemInteractionResult useItemOn(final ItemStack stack, final BlockState state, final Level level, final BlockPos pos, final Player player, final InteractionHand hand, final BlockHitResult hit) {
        if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer p && !p.isSpectator() && level.getBlockEntity(pos) instanceof TrialEntity be) {
            switch (kind) {
                case STAND -> {
                    if (be.stack().isEmpty()) WorkshopTrial.act(p, be, "shaft", false);
                }
                case CUTTER -> {
                    if (!stack.isEmpty()) WorkshopTrial.act(p, be, "raw", false);
                }
                case STONE -> WorkshopTrial.act(p, be, "stone", false);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onRemove(final BlockState state, final Level level, final BlockPos pos, final BlockState next, final boolean moved) {
        if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof TrialEntity be) {
            Block.popResource(level, pos, be.stack());
            Block.popResource(level, pos, be.tray());
        }
        super.onRemove(state, level, pos, next, moved);
    }
}
