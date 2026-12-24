package dev.acemagex.nock.item;

import dev.acemagex.nock.rules.Grade;
import dev.acemagex.nock.rules.Shot;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * A finished bow. It is the game's bow in every way but three, which its {@code nock:shot} sets: how fast the arrow flies, how
 * long the draw takes and how far the arrow strays. One without a shot of its own (from a loot table, say) shoots as the game's.
 */
public final class LongbowItem extends BowItem {

    public LongbowItem(final Properties properties) {
        super(properties);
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
        if (shot == null) return;
        lines.add(Component.translatable("nock.longbow.weight", percent(shot.weight())).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("nock.longbow.trueness", percent(shot.trueness())).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(Grade.of(shot.trueness()).key()).withStyle(ChatFormatting.GRAY));
    }

    private static String percent(final double share) {
        return String.format(Locale.ROOT, "%.0f%%", share * 100);
    }
}
