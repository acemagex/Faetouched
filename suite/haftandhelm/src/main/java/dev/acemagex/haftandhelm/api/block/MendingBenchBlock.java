package dev.acemagex.haftandhelm.api.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A mending bench: a pack registers it under its own ID, with its item, model and drops. It has no screen. A use with a tool
 * of parts lays it on the bench, where it is seen; each use with what a mend is done with is one stroke; a use with an empty
 * hand takes the tool back, for the player who laid it. The block only shows the tool: it is in that player's own save, and
 * comes back to them by itself when the bench is gone. So a subclass has no drop to care for but the bench's own.
 */
public class MendingBenchBlock extends Block implements EntityBlock {

    public MendingBenchBlock(final Properties properties) {
        super(properties);
    }

    @Override
    protected ItemInteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player,
            final InteractionHand hand, final BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || held.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return BenchHooks.get().useWith(held, level, pos, player);
    }

    @Override
    protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
        return BenchHooks.get().use(level, pos, player);
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return BenchHooks.get().entity(pos, state);
    }
}
