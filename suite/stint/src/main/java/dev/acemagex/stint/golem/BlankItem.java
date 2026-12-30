package dev.acemagex.stint.golem;

import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Used beside a recording in the other hand it becomes a copy of that; else a recording of the piece that the charm shows. */
public final class BlankItem extends Item {

    public BlankItem(final Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(final Level level, final Player player, final InteractionHand hand) {
        final ItemStack blank = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || !Switch.on(level)) return InteractionResultHolder.pass(blank);
        if (level.isClientSide) return InteractionResultHolder.consume(blank);
        final ItemStack charm = CharmItem.of(player);
        final Optional<Craft> copied = Optional.ofNullable(player.getOffhandItem().get(GolemThings.CRAFT));
        final Optional<Craft> craft = copied.or(() -> CharmItem.in(charm).choice());
        if (craft.isEmpty()) {
            player.displayClientMessage(Component.translatable(charm.isEmpty() ? "stint.golem.blank.no_charm" : "stint.golem.charm.empty"), true);
            return InteractionResultHolder.fail(blank);
        }
        if (copied.isEmpty()) charm.set(GolemThings.REMEMBERED, CharmItem.in(charm).keeping());
        final ItemStack kept = new ItemStack(GolemThings.RECORDING.get());
        kept.set(GolemThings.CRAFT, craft.get());
        blank.consume(1, player);
        if (blank.isEmpty()) return InteractionResultHolder.success(kept);
        if (!player.getInventory().add(kept)) player.drop(kept, false);
        return InteractionResultHolder.success(blank);
    }
}
