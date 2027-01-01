package dev.acemagex.cantrip.api.block;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the workshop's block classes hand their calls to, as {@code api.item.ItemHooks} is for its items. Filled once by Cantrip as it
 * loads. Not for other mods: it may change in any release.
 */
public interface WorkshopHooks {

    BlockEntity entity(WorkshopBlock block, BlockPos pos, BlockState state);

    /**
     * A click with the main hand on the block itself, beside every part; asked on both sides.
     *
     * @return whether the block keeps the click, though it may do nothing with it: a staff in the hand would cast otherwise
     */
    boolean click(Level level, BlockPos pos, Player player);

    /** The block is going: what lies on it falls. */
    void removed(Level level, BlockPos pos);

    /** The installed hooks; Cantrip's own block classes ask for them only once the game runs. */
    static WorkshopHooks get() {
        return Objects.requireNonNull(Holder.hooks, "Cantrip is not loaded");
    }

    /** Cantrip's own: installs the hooks, once. */
    static void install(final WorkshopHooks hooks) {
        if (Holder.hooks != null) throw new IllegalStateException("Cantrip's workshop hooks are already installed");
        Holder.hooks = Objects.requireNonNull(hooks, "hooks");
    }

    final class Holder {
        private static volatile WorkshopHooks hooks;

        private Holder() {
        }
    }
}
