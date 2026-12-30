package dev.acemagex.rote.recording;

import dev.acemagex.rote.RoteThings;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Used by who wears a charm, it takes what the charm remembers: the charm forgets it, so a piece gives one recording. */
public final class BlankItem extends Item {

    public BlankItem(final Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(final Level level, final Player player, final InteractionHand hand) {
        final ItemStack blank = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.consume(blank);
        final ItemStack charm = CharmItem.of(player);
        final Craft craft = charm.get(RoteThings.CRAFT);
        if (craft == null) {
            player.displayClientMessage(Component.translatable(charm.isEmpty() ? "rote.blank.no_charm" : "rote.charm.empty"), true);
            return InteractionResultHolder.fail(blank);
        }
        final ItemStack kept = new ItemStack(RoteThings.RECORDING.get());
        kept.set(RoteThings.CRAFT, craft);
        charm.remove(RoteThings.CRAFT);
        blank.consume(1, player);
        if (blank.isEmpty()) return InteractionResultHolder.success(kept);
        if (!player.getInventory().add(kept)) player.drop(kept, false);
        return InteractionResultHolder.success(blank);
    }
}
