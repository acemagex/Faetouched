package dev.acemagex.haftandhelm.api.item;

import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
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

    /** How fast it digs what the item itself digs at that speed: as its pieces have it, and as an empty hand without its head. */
    float digSpeed(ItemStack stack, float own);

    /** Whether it gets that block's drops, where the item itself would: not without its head, nor from what is too hard for it. */
    boolean takes(ItemStack stack, BlockState state);

    boolean can(ItemStack stack, ItemAbility ability);

    /** A use in the air: begins to mend it, where the other hand holds what does. */
    InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand);

    /** How many ticks the mend that fits now takes; 0 when none does. */
    int mendTicks(ItemStack stack, LivingEntity who);

    void mendTick(ItemStack stack, LivingEntity who, int left);

    void mended(ItemStack stack, LivingEntity who);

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
