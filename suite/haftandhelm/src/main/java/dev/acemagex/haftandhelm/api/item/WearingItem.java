package dev.acemagex.haftandhelm.api.item;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

/**
 * A tool or weapon made of parts that wear: a pack registers it under its own ID and says in a {@code haftandhelm:tool} file
 * which parts it has. How fast it mines and hits is the pack's too, from the game's own {@code minecraft:tool} and
 * {@code minecraft:attribute_modifiers} components.
 *
 * <p><b>It is never used up.</b> The game deletes a tool in {@code ItemStack.hurtAndBreak}, which first asks the item
 * ({@link #damageItem}) how much durability to take. This class records wear on the parts and answers 0. The game asks only a
 * stack that has durability, so the item carries {@link #HIDDEN_POINTS} of it, which nothing spends and no bar shows.
 *
 * <p>Whatever is done to the damage value, it reads 0: experience never mends it, two of them never combine into a new one,
 * and a machine that counts what is left never finds it spent. A mod that sets the damage itself, past
 * {@code hurtAndBreak}, wears the parts instead ({@link #setDamage}).
 */
public class WearingItem extends Item {

    /** The durability the item carries and never loses. Large, so a mod that refuses a nearly broken tool never refuses this. */
    public static final int HIDDEN_POINTS = 1000;

    /** How well an enchanting table takes to it, where a pack does not say: as iron tools do. */
    public static final int ENCHANTABILITY = 14;

    private final int enchantability;

    public WearingItem(final Properties properties) {
        this(properties, ENCHANTABILITY);
    }

    /** @param enchantability how good the enchantments a table offers are (wood 15, iron 14, diamond 10, gold 22); 0: it offers none */
    public WearingItem(final Properties properties, final int enchantability) {
        super(properties.durability(HIDDEN_POINTS));
        this.enchantability = enchantability;
    }

    @Override
    public int getEnchantmentValue(final ItemStack stack) {
        return enchantability;
    }

    // ---- what wears it ----

    @Override
    public boolean mineBlock(final ItemStack stack, final Level level, final BlockState state, final BlockPos pos, final LivingEntity who) {
        if (!level.isClientSide()) ItemHooks.get().broke(stack, level, state, pos, who);
        return stack.has(DataComponents.TOOL);
    }

    /** Yes: a hit counts as a use of the tool, and the game then calls {@link #postHurtEnemy}. */
    @Override
    public boolean hurtEnemy(final ItemStack stack, final LivingEntity target, final LivingEntity who) {
        return true;
    }

    @Override
    public void postHurtEnemy(final ItemStack stack, final LivingEntity target, final LivingEntity who) {
        if (!who.level().isClientSide()) ItemHooks.get().hit(stack, target, who);
    }

    @Override
    public InteractionResult useOn(final UseOnContext context) {
        return ItemHooks.get().useOn(context);
    }

    @Override
    public <T extends LivingEntity> int damageItem(final ItemStack stack, final int amount, @Nullable final T who, final Consumer<Item> onBroken) {
        ItemHooks.get().damaged(stack, amount, who);
        return 0;
    }

    // ---- what wear does to it ----

    @Override
    public float getDestroySpeed(final ItemStack stack, final BlockState state) {
        return ItemHooks.get().digSpeed(stack, super.getDestroySpeed(stack, state));
    }

    @Override
    public boolean isCorrectToolForDrops(final ItemStack stack, final BlockState state) {
        return super.isCorrectToolForDrops(stack, state) && ItemHooks.get().takes(stack, state);
    }

    // ---- what no wear does ----

    /** Always 0, whatever a stack's {@code minecraft:damage} component says. */
    @Override
    public int getDamage(final ItemStack stack) {
        return 0;
    }

    /** A mod that adds to the damage itself (0, as it reads, and its own amount) wears the parts by that amount. */
    @Override
    public void setDamage(final ItemStack stack, final int damage) {
        if (damage > 0) ItemHooks.get().damaged(stack, damage, null);
    }

    // ---- what it is not ----

    @Override
    public boolean isBarVisible(final ItemStack stack) {
        return false;
    }

    /** No: two worn tools in a grid or a grindstone would make one new tool, with neither's parts. */
    @Override
    public boolean isRepairable(final ItemStack stack) {
        return false;
    }

    @Override
    public boolean isValidRepairItem(final ItemStack stack, final ItemStack material) {
        return false;
    }

    // ---- how it is mended in the hand ----

    @Override
    public InteractionResultHolder<ItemStack> use(final Level level, final Player player, final InteractionHand hand) {
        return ItemHooks.get().use(level, player, hand);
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

    /** As an axe: a tool file that lists {@code axe_dig} makes it one. */
    @Override
    public boolean canDisableShield(final ItemStack stack, final ItemStack shield, final LivingEntity target, final LivingEntity who) {
        return canPerformAction(stack, ItemAbilities.AXE_DIG);
    }

    @Override
    public void appendHoverText(final ItemStack stack, final TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
        lines.addAll(ItemHooks.get().lines(stack));
    }

    /** Wear alone is no new item, so the hand does not dip at every block. */
    @Override
    public boolean shouldCauseReequipAnimation(final ItemStack before, final ItemStack now, final boolean slotChanged) {
        return slotChanged || !ItemHooks.get().sameButForWear(before, now);
    }

    /** Wear alone does not start the block being mined over. */
    @Override
    public boolean shouldCauseBlockBreakReset(final ItemStack before, final ItemStack now) {
        return !ItemHooks.get().sameButForWear(before, now);
    }
}
