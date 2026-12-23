package dev.acemagex.anneal.piece;

import dev.acemagex.anneal.station.AnnealBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** The smith's hammer: it never breaks the anvil it strikes, in creative neither. */
public final class HammerItem extends Item {

    public HammerItem(final Properties properties) {
        super(properties);
    }

    @Override
    public boolean canAttackBlock(final BlockState state, final Level level, final BlockPos pos, final Player player) {
        return !state.is(AnnealBlocks.SMITHS_ANVIL);
    }
}
