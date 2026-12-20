package dev.acemagex.cantrip.api.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A cut gem: a pack registers one for each gem type, named as the type's {@code cut}. The spell it was cut into is its
 *  {@code cantrip:cut_gem} component. */
public class CutGemItem extends Item {

    public CutGemItem(final Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(final ItemStack stack, final TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
        ItemHooks.get().gemLines(stack, context, lines, flag);
    }
}
