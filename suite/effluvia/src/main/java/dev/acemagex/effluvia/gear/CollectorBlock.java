package dev.acemagex.effluvia.gear;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.Containers;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

/** A block that draws gas from the clouds against it into its tank. */
public final class CollectorBlock extends Block implements EntityBlock {

    public CollectorBlock(final BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return new CollectorEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(final Level level, final BlockState state, final BlockEntityType<T> type) {
        return !(level instanceof ServerLevel) || type != GearTypes.COLLECTOR.get() ? null
                : (in, pos, at, collector) -> ((CollectorEntity) collector).tick((ServerLevel) in);
    }

    /** A filter goes in, and the one that was there comes out. A blank one is imprinted if a gas is in sight. */
    @Override
    protected ItemInteractionResult useItemOn(final ItemStack held, final BlockState state, final Level level, final BlockPos pos, final Player player,
                                              final InteractionHand hand, final BlockHitResult hit) {
        final boolean blank = held.getItem() instanceof BlankFilterItem;
        if (hand != InteractionHand.MAIN_HAND || !blank && !held.has(GearTypes.FILTERS)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (player instanceof final ServerPlayer p && level.getBlockEntity(pos) instanceof final CollectorEntity collector) {
            if (!blank) {
                final ItemStack was = collector.swapFilter(held.split(1));
                if (held.isEmpty()) {
                    p.setItemInHand(hand, was);
                } else {
                    give(p, was);
                }
            } else if (!BlankFilterItem.imprint(p, held)) {
                open(p, collector);
            }
        }
        // The client cannot know which it was, and says no more than that the click is used up.
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
        if (player instanceof final ServerPlayer p && level.getBlockEntity(pos) instanceof final CollectorEntity collector) {
            if (p.isSecondaryUseActive()) {
                give(p, collector.swapFilter(ItemStack.EMPTY));
            } else {
                open(p, collector);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    /** A machine's stand-in for a player has no screen. */
    private static void open(final ServerPlayer player, final CollectorEntity collector) {
        if (!(player instanceof FakePlayer)) {
            player.openMenu(collector);
        }
    }

    static void give(final Player player, final ItemStack stack) {
        if (!stack.isEmpty() && !player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    @Override
    protected void onRemove(final BlockState state, final Level level, final BlockPos pos, final BlockState now, final boolean moved) {
        if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof final CollectorEntity collector) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), collector.swapFilter(ItemStack.EMPTY));
        }
        super.onRemove(state, level, pos, now, moved);
    }
}
