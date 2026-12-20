package dev.acemagex.cantrip.api.item;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * A staff: a pack registers it under its own ID. What a staff is lies in its {@code cantrip:staff} component; what it does is
 * Cantrip's. It never stacks, whatever the properties say of it.
 *
 * <p>Its charges are written on it as they change, while it is held: so it says that such a change is no new item, and neither
 * the block being mined nor the hand starts over.
 */
public class StaffItem extends Item {

    public StaffItem(final Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(final Level level, final Player player, final InteractionHand hand) {
        return ItemHooks.get().use(level, player, hand);
    }

    @Override
    public boolean shouldCauseReequipAnimation(final ItemStack before, final ItemStack now, final boolean slotChanged) {
        return slotChanged || !ItemHooks.get().sameStaff(before, now);
    }

    @Override
    public boolean shouldCauseBlockBreakReset(final ItemStack before, final ItemStack now) {
        return !ItemHooks.get().sameStaff(before, now);
    }

    @Override
    public void appendHoverText(final ItemStack stack, final TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
        ItemHooks.get().staffLines(stack, context, lines, flag);
    }
}
