package dev.acemagex.stint.api.block;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What {@link LinkBoardBlock} hands its calls to, so the class a pack registers names nothing of Stint's inside. Filled once by
 * Stint as it loads. Not for other mods: it may change in any release.
 */
public interface LinkBoardHooks {

    BlockEntity entity(BlockPos pos, BlockState state);

    /** Used with this in the main hand (server): lays it down, or says why not. */
    void used(ItemStack held, Level level, BlockPos pos, Player player);

    /** The board is going (server): what lies on it falls. */
    void gone(Level level, BlockPos pos);

    static LinkBoardHooks get() {
        return Objects.requireNonNull(Holder.hooks, "Stint is not loaded");
    }

    /** Stint's own: installs the hooks, once. */
    static void install(final LinkBoardHooks hooks) {
        if (Holder.hooks != null) throw new IllegalStateException("Stint's board hooks are already installed");
        Holder.hooks = Objects.requireNonNull(hooks, "hooks");
    }

    final class Holder {
        private static volatile LinkBoardHooks hooks;

        private Holder() {
        }
    }
}
