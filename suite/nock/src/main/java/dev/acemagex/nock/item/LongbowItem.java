package dev.acemagex.nock.item;

import dev.acemagex.nock.rules.Grade;
import dev.acemagex.nock.rules.Shot;
import dev.acemagex.nock.stick.NockSounds;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;

/**
 * A finished bow. In a player's hands it is the game's bow but for three things, which its {@code nock:shot} sets: how fast the arrow flies, how
 * long the draw takes and how far the arrow strays. One without a shot of its own (from a loot table, say) shoots as the game's.
 *
 * <p>Worn out it does not break: its string gives way ({@code nock:unstrung}), and with a new one it is the bow it was.
 */
public final class LongbowItem extends BowItem {

    public LongbowItem(final Properties properties) {
        super(properties);
    }

    public static boolean unstrung(final ItemStack stack) {
        return stack.has(NockItems.UNSTRUNG.get());
    }

    /** The same bow without its string. The wear was the string's, and goes with it. */
    public static ItemStack withoutString(final ItemStack bow) {
        final ItemStack out = bow.copy();
        loseString(out);
        return out;
    }

    /** The same bow with a new string on: its shot, its name and all else that was put on it stay. */
    public static ItemStack restrung(final ItemStack unstrung) {
        final ItemStack out = unstrung.copy();
        out.remove(NockItems.UNSTRUNG.get());
        return out;
    }

    private static void loseString(final ItemStack stack) {
        stack.set(NockItems.UNSTRUNG.get(), Unit.INSTANCE);
        stack.setDamageValue(0);
    }

    /**
     * What wears the bow out takes its string alone. The game would take the whole stack, so the last of the wear is dealt with here; and since the game asks
     * the enchantments (Unbreaking) only of what is handed on to it, they are asked here too.
     */
    @Override
    public <T extends LivingEntity> int damageItem(final ItemStack stack, final int amount, final T entity, final Consumer<Item> onBroken) {
        if (unstrung(stack)) return 0;
        if (entity != null && entity.hasInfiniteMaterials() || stack.getDamageValue() + amount < stack.getMaxDamage()) return amount;
        final int worn = stack.getDamageValue() + (entity != null && entity.level() instanceof ServerLevel level ? EnchantmentHelper.processDurabilityChange(level, stack, amount) : amount);
        if (worn < stack.getMaxDamage()) {
            stack.setDamageValue(worn);
            return 0;
        }
        loseString(stack);
        if (entity != null) entity.level().playSound(null, entity, NockSounds.STRING_GIVES.get(), entity.getSoundSource(), 1, 1);
        return 0;
    }

    /** Without its string it is not drawn, and says why. */
    @Override
    public InteractionResultHolder<ItemStack> use(final Level level, final Player player, final InteractionHand hand) {
        final ItemStack stack = player.getItemInHand(hand);
        if (!unstrung(stack)) return super.use(level, player, hand);
        if (level.isClientSide()) player.displayClientMessage(Component.translatable("nock.longbow.unstrung"), true);
        return InteractionResultHolder.fail(stack);
    }

    /** Below 0 nobody begins to use it, a skeleton or another mod's archer as little as a player. */
    @Override
    public int getUseDuration(final ItemStack stack, final LivingEntity archer) {
        return unstrung(stack) ? -1 : super.getUseDuration(stack, archer);
    }

    @Override
    public Component getName(final ItemStack stack) {
        return unstrung(stack) ? Component.translatable("item.nock.longbow.unstrung") : super.getName(stack);
    }

    /** How long it has been drawn, told in the game's own bow's ticks: so its power, and what other mods hear of the shot, are as for that bow. */
    @Override
    public void releaseUsing(final ItemStack stack, final Level level, final LivingEntity archer, final int left) {
        final Shot shot = stack.get(NockItems.SHOT.get());
        final int whole = getUseDuration(stack, archer);
        super.releaseUsing(stack, level, archer, shot == null ? left : whole - shot.asTheGamesOwn(whole - left));
    }

    @Override
    protected void shoot(final ServerLevel level, final LivingEntity archer, final InteractionHand hand, final ItemStack bow, final List<ItemStack> arrows, final float velocity,
            final float inaccuracy, final boolean crit, final LivingEntity target) {
        final Shot shot = bow.get(NockItems.SHOT.get());
        super.shoot(level, archer, hand, bow, arrows, shot == null ? velocity : (float) (velocity * shot.speed()), shot == null ? inaccuracy : (float) (inaccuracy * shot.spread()), crit, target);
    }

    @Override
    public void appendHoverText(final ItemStack stack, final TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        final Shot shot = stack.get(NockItems.SHOT.get());
        if (shot != null) {
            lines.add(Component.translatable("nock.longbow.weight", Grade.percent(shot.weight())).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("nock.longbow.trueness", Grade.percent(shot.trueness())).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable(Grade.of(shot.trueness()).key()).withStyle(ChatFormatting.GRAY));
        }
        if (unstrung(stack)) lines.add(Component.translatable("nock.longbow.unstrung").withStyle(ChatFormatting.RED));
    }
}
