package dev.acemagex.haftandhelm.api.item;

import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

/**
 * What Haft and Helm's item classes hand their calls to, so the classes a pack registers name nothing of the mod's inside.
 * Filled once by the mod as it loads. Not for other mods: it may change in any release.
 */
public interface ItemHooks {

    void broke(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity who);

    void hit(ItemStack stack, LivingEntity target, LivingEntity who);

    InteractionResult useOn(UseOnContext context);

    /** Something took durability that is neither a block broken, a hit nor a use on a block. */
    void damaged(ItemStack stack, int amount, @Nullable LivingEntity who);

    boolean can(ItemStack stack, ItemAbility ability);

    List<Component> lines(ItemStack stack);

    boolean sameButForWear(ItemStack before, ItemStack now);

    /** The installed hooks; the item classes ask for them only once the game runs. */
    static ItemHooks get() {
        return Objects.requireNonNull(Holder.hooks, "Haft and Helm is not loaded");
    }

    /** The mod's own: installs the hooks, once. */
    static void install(final ItemHooks hooks) {
        if (Holder.hooks != null) throw new IllegalStateException("Haft and Helm's item hooks are already installed");
        Holder.hooks = Objects.requireNonNull(hooks, "hooks");
    }

    final class Holder {
        private static volatile ItemHooks hooks;

        private Holder() {
        }
    }
}
