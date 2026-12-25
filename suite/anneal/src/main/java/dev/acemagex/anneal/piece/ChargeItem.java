package dev.acemagex.anneal.piece;

import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.rules.Charge;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** A charge lifted out of a bloomery before it was done. It goes on in any other from where it stood. */
public final class ChargeItem extends Item {

    public ChargeItem(final Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(final ItemStack stack, final TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
        final Level level = context.level();
        final ChargeState state = stack.get(AnnealItems.CHARGE_STATE.get());
        if (level == null || state == null) return;
        if (!AnnealData.of(level).charges().containsKey(state.file())) {
            lines.add(Component.translatable("anneal.charge.unknown", state.file().toString()).withStyle(ChatFormatting.RED));
            return;
        }
        final Charge c = state.charge();
        lines.add(Component.translatable("anneal.charge.layers", c.made(), c.layers()).withStyle(ChatFormatting.GRAY));
        if (c.right() > 0) lines.add(Component.translatable("anneal.charge.purity", c.purity()).withStyle(ChatFormatting.GRAY));
    }
}
