package dev.acemagex.anneal.station;

import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.piece.AnnealItems;
import java.util.Optional;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** How a player carries a piece: in either hand, so a hammer can stay in the other. */
final class Hands {

    private Hands() {
    }

    /** The hand holding something a station takes, the main hand first. */
    static Optional<InteractionHand> carrying(final Definitions<Item> defs, final Player player) {
        for (final InteractionHand hand : InteractionHand.values()) {
            if (AnnealItems.workable(defs, player.getItemInHand(hand))) return Optional.of(hand);
        }
        return Optional.empty();
    }

    /** Whether there is room for a stack: an empty hand, or an empty place in the pack. */
    static boolean room(final Player player) {
        return player.getMainHandItem().isEmpty() || player.getOffhandItem().isEmpty() || player.getInventory().getFreeSlot() >= 0;
    }

    /** How many stacks there is room for: the empty hands and the empty places in the pack. */
    static int places(final Player player) {
        final Inventory pack = player.getInventory();
        int places = player.getOffhandItem().isEmpty() ? 1 : 0;
        // the main hand is one of these
        for (final ItemStack stack : pack.items) if (stack.isEmpty()) places++;
        return places;
    }

    /** Puts a stack in the first empty hand, else the first empty place in the pack; call only when there is {@link #room}. */
    static void give(final Player player, final ItemStack stack) {
        if (player.getMainHandItem().isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        else if (player.getOffhandItem().isEmpty()) player.setItemInHand(InteractionHand.OFF_HAND, stack);
        else player.getInventory().setItem(player.getInventory().getFreeSlot(), stack);
    }
}
