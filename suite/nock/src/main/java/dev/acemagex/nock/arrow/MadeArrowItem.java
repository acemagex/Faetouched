package dev.acemagex.nock.arrow;

import dev.acemagex.nock.rules.Effect;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** An arrow made at the fletching table. Arrows of the same parts, made as well, stack. */
public final class MadeArrowItem extends ArrowItem {

    MadeArrowItem(final Properties properties) {
        super(properties);
    }

    @Override
    public AbstractArrow createArrow(final Level level, final ItemStack arrow, final LivingEntity archer, final ItemStack weapon) {
        return new FlyingArrow(level, archer, arrow.copyWithCount(1), weapon);
    }

    @Override
    public Projectile asProjectile(final Level level, final Position from, final ItemStack arrow, final Direction way) {
        final FlyingArrow out = new FlyingArrow(level, from.x(), from.y(), from.z(), arrow.copyWithCount(1));
        out.pickup = AbstractArrow.Pickup.ALLOWED;
        return out;
    }

    @Override
    public void appendHoverText(final ItemStack stack, final TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        final Made made = stack.get(Arrows.MADE.get());
        if (made == null) return;
        lines.add(does(Component.translatable("nock.arrow.head", name(made.head())), Fittings.head(made.head()).does()).withStyle(ChatFormatting.GRAY));
        lines.add(does(Component.translatable("nock.arrow.wood", name(made.wood())), Fittings.wood(made.wood()).does()).withStyle(ChatFormatting.GRAY));
        lines.add(does(Component.translatable("nock.arrow.feathers", name(made.feathers())), Fittings.feathers(made.feathers()).does()).withStyle(ChatFormatting.GRAY));
        lines.add(made(made.crooked()).copy().withStyle(ChatFormatting.GRAY));
    }

    /** A part's line with what it does behind it, where that is not what the game's own arrow does. */
    private static MutableComponent does(final MutableComponent line, final List<Effect> effects) {
        for (final Effect e : effects) if (!e.plain()) line.append(", ").append(Component.translatable(e.key(), e.percent() + "%"));
        return line;
    }

    /** How true it was made, in words. */
    static Component made(final int crooked) {
        return Component.translatable(switch (crooked) {
            case 0 -> "nock.arrow.made_true";
            case 1 -> "nock.arrow.made_nearly";
            default -> "nock.arrow.made_crooked";
        });
    }

    /** The item's own name, or its ID once it is gone from the game. */
    private static Component name(final ResourceLocation item) {
        return BuiltInRegistries.ITEM.getOptional(item).map(i -> i.getDescription().copy()).orElseGet(() -> Component.literal(item.toString()));
    }
}
