package dev.acemagex.cantrip.api.item;

import java.util.List;
import java.util.Objects;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * What Cantrip's item classes hand their calls to, so the classes a pack registers name nothing of Cantrip's inside. Filled
 * once by Cantrip as it loads. Not for other mods: it may change in any release.
 */
public interface ItemHooks {

    InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand);

    /** Whether two stacks hold the same staff, whatever its charges: what the hand's pull-up and the block being mined ask. */
    boolean sameStaff(ItemStack before, ItemStack now);

    void staffLines(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag);

    void gemLines(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag);

    /** A spellbook is opened, on its reader's client. */
    void read(Player player);

    /** The installed hooks; Cantrip's own item classes ask for them only once the game runs. */
    static ItemHooks get() {
        return Objects.requireNonNull(Holder.hooks, "Cantrip is not loaded");
    }

    /** Cantrip's own: installs the hooks, once. */
    static void install(final ItemHooks hooks) {
        if (Holder.hooks != null) throw new IllegalStateException("Cantrip's item hooks are already installed");
        Holder.hooks = Objects.requireNonNull(hooks, "hooks");
    }

    final class Holder {
        private static volatile ItemHooks hooks;

        private Holder() {
        }
    }
}
