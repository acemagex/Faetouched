package dev.acemagex.cantrip.api.block;

import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The staff workstation: a pack registers it under its own ID, with its item, model and drops. There a player makes a staff
 * theirs, cuts raw gems into the spells they know, and sets gems on a staff and takes them off; nowhere else. What lies in it
 * stays when its screen is closed, and falls out when it is broken. Using it with one's own staff in hand fills the staff.
 */
public class WorkstationBlock extends Block implements EntityBlock, BlockUIMenuType.BlockUI {

    public WorkstationBlock(final Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
        return BlockHooks.get().use(level, pos, player);
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return BlockHooks.get().entity(pos, state);
    }

    @Override
    protected void onRemove(final BlockState state, final Level level, final BlockPos pos, final BlockState next, final boolean moved) {
        if (!state.is(next.getBlock())) BlockHooks.get().removed(level, pos);
        super.onRemove(state, level, pos, next, moved);
    }

    @Override
    public ModularUI createUI(final BlockUIMenuType.BlockUIHolder holder) {
        return BlockHooks.get().screen(holder);
    }

    @Override
    public boolean stillValid(final BlockUIMenuType.BlockUIHolder holder) {
        return BlockHooks.get().stillValid(holder);
    }
}
