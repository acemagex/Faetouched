package dev.acemagex.haftandhelm.api.block;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What {@link MendingBenchBlock} hands its calls to, so the class a pack registers names nothing of the mod's inside. Filled
 * once by the mod as it loads. Not for other mods: it may change in any release.
 */
public interface BenchHooks {

    BlockEntity entity(BlockPos pos, BlockState state);

    /** Used with something in the main hand: lays a tool down, works the one that lies there, or says why not. */
    ItemInteractionResult useWith(ItemStack held, Level level, BlockPos pos, Player player);

    /** Used with an empty main hand: gives the tool back to whoever laid it. */
    InteractionResult use(Level level, BlockPos pos, Player player);

    static BenchHooks get() {
        return Objects.requireNonNull(Holder.hooks, "Haft and Helm is not loaded");
    }

    /** The mod's own: installs the hooks, once. */
    static void install(final BenchHooks hooks) {
        if (Holder.hooks != null) throw new IllegalStateException("Haft and Helm's bench hooks are already installed");
        Holder.hooks = Objects.requireNonNull(hooks, "hooks");
    }

    final class Holder {
        private static volatile BenchHooks hooks;

        private Holder() {
        }
    }
}
