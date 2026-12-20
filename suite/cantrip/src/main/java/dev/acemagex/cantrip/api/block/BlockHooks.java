package dev.acemagex.cantrip.api.block;

import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What Cantrip's block classes hand their calls to, as {@code api.item.ItemHooks} is for its items. Filled once by Cantrip as it
 * loads. Not for other mods: it may change in any release.
 */
public interface BlockHooks {

    InteractionResult use(Level level, BlockPos pos, Player player);

    BlockEntity entity(BlockPos pos, BlockState state);

    /** The block is going: what lies in it falls out. */
    void removed(Level level, BlockPos pos);

    ModularUI screen(BlockUIMenuType.BlockUIHolder holder);

    boolean stillValid(BlockUIMenuType.BlockUIHolder holder);

    /** The installed hooks; Cantrip's own block classes ask for them only once the game runs. */
    static BlockHooks get() {
        return Objects.requireNonNull(Holder.hooks, "Cantrip is not loaded");
    }

    /** Cantrip's own: installs the hooks, once. */
    static void install(final BlockHooks hooks) {
        if (Holder.hooks != null) throw new IllegalStateException("Cantrip's block hooks are already installed");
        Holder.hooks = Objects.requireNonNull(hooks, "hooks");
    }

    final class Holder {
        private static volatile BlockHooks hooks;

        private Holder() {
        }
    }
}
