package dev.acemagex.handandhearth.api;

import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** What {@link Stacks} hands its calls to. Filled once by Hand and Hearth as it loads. Not for other mods: it may change in any release. */
public interface StackHooks {

    Block block(BlockBehaviour.Properties properties, @Nullable TagKey<Item> tool, boolean stays);

    ItemStack pile(ServerLevel level, BlockPos pos, Block stack, ItemStack things, boolean simulate);

    /** The installed hooks. */
    static StackHooks get() {
        return Objects.requireNonNull(Holder.hooks, "Hand and Hearth is not loaded");
    }

    /** Hand and Hearth's own: installs the hooks, once. */
    static void install(final StackHooks hooks) {
        if (Holder.hooks != null) throw new IllegalStateException("Hand and Hearth's hooks are already installed");
        Holder.hooks = Objects.requireNonNull(hooks, "hooks");
    }

    final class Holder {
        private static volatile StackHooks hooks;

        private Holder() {
        }
    }
}
