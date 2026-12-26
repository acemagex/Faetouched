package dev.acemagex.haftandhelm.api.item;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

/**
 * A garment made of parts that wear: a pack registers it under its own ID and says in a {@code haftandhelm:tool} file which parts
 * it has. How it looks on a body and how well a table enchants it come from its armour material, and so does how much it
 * protects, unless its properties carry {@code minecraft:attribute_modifiers} of their own.
 *
 * <p>As with {@link WearingItem}, nothing uses it up and its damage always reads 0. What the game would take from it for a blow
 * is not counted at all: the mod itself sees each blow, and how hard it was.
 */
public class WearingArmor extends ArmorItem implements PartedItem {

    public WearingArmor(final Holder<ArmorMaterial> material, final Type type, final Properties properties) {
        super(material, type, properties.durability(HIDDEN_POINTS));
    }

    @Override
    public <T extends LivingEntity> int damageItem(final ItemStack stack, final int amount, @Nullable final T who, final Consumer<net.minecraft.world.item.Item> onBroken) {
        ItemHooks.get().damaged(stack, amount, who);
        return 0;
    }

    // ---- what no wear does ----

    /** Always 0, whatever a stack's {@code minecraft:damage} component says. */
    @Override
    public int getDamage(final ItemStack stack) {
        return 0;
    }

    @Override
    public void setDamage(final ItemStack stack, final int damage) {
        if (damage > 0) ItemHooks.get().damaged(stack, damage, null);
    }

    @Override
    public boolean isBarVisible(final ItemStack stack) {
        return false;
    }

    /** No: two worn garments in a grid or a grindstone would make one new one, with neither's parts. */
    @Override
    public boolean isRepairable(final ItemStack stack) {
        return false;
    }

    /** No, not even with what its material is mended with: an anvil would mend no part of it. */
    @Override
    public boolean isValidRepairItem(final ItemStack stack, final ItemStack material) {
        return false;
    }

    // ---- how it is put on, or mended in the hand ----

    /** Mends it where the other hand holds what does; puts it on where nothing is to be mended. A machine puts nothing on. */
    @Override
    public InteractionResultHolder<ItemStack> use(final Level level, final Player player, final InteractionHand hand) {
        final InteractionResultHolder<ItemStack> mending = ItemHooks.get().use(level, player, hand);
        return mending.getResult() != InteractionResult.PASS || player.isFakePlayer() ? mending : super.use(level, player, hand);
    }

    @Override
    public int getUseDuration(final ItemStack stack, final LivingEntity who) {
        return ItemHooks.get().mendTicks(stack, who);
    }

    @Override
    public UseAnim getUseAnimation(final ItemStack stack) {
        return UseAnim.BRUSH;
    }

    @Override
    public void onUseTick(final Level level, final LivingEntity who, final ItemStack stack, final int left) {
        ItemHooks.get().mendTick(stack, who, left);
    }

    @Override
    public ItemStack finishUsingItem(final ItemStack stack, final Level level, final LivingEntity who) {
        ItemHooks.get().mended(stack, who);
        return stack;
    }

    // ---- what it can do, and how it reads ----

    @Override
    public boolean canPerformAction(final ItemStack stack, final ItemAbility ability) {
        return ItemHooks.get().can(stack, ability);
    }

    @Override
    public void appendHoverText(final ItemStack stack, final TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
        lines.addAll(ItemHooks.get().lines(stack));
    }

    /** Wear alone is no new item, so the hand does not dip. */
    @Override
    public boolean shouldCauseReequipAnimation(final ItemStack before, final ItemStack now, final boolean slotChanged) {
        return slotChanged || !ItemHooks.get().sameButForWear(before, now);
    }
}
