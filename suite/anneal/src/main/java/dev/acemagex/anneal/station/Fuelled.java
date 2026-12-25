package dev.acemagex.anneal.station;

import dev.acemagex.anneal.station.BloomeryEntity.Laid;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A station whose fire burns fuel, one stack of it at a time: what a hand, a hopper and a machine do with that is alike at every one. */
interface Fuelled {

    /** The fuel that lies ready, or what the last one left behind. */
    ItemStack fuel();

    void setFuel(ItemStack stack);

    /** How long one of these burns here, in ticks; 0 for what does not burn. */
    int worth(ItemStack stack);

    /** Steps the fire up to now, so that what is laid in burns from now on. */
    void advance();

    /** Whether it goes in from the hand: a bow or a boat burns as well, and is not to be lost to a click that meant the bellows. */
    default boolean fuelByHand(final ItemStack stack) {
        return (stack.getMaxStackSize() > 1 || stack.hasCraftingRemainingItem()) && worth(stack) > 0;
    }

    /** Lays one of these in as fuel. What an older fuel left behind is handed out for it. */
    default Laid layFuel(final ItemStack stack, final Player player) {
        if (!fuel().isEmpty() && worth(fuel()) == 0) {
            if (!Hands.room(player)) return Laid.FUEL_FULL;
            final ItemStack left = fuel();
            setFuel(ItemStack.EMPTY);
            Hands.give(player, left);
        }
        final ItemStack has = fuel();
        if (!has.isEmpty() && !ItemStack.isSameItemSameComponents(has, stack)) return Laid.OTHER_FUEL;
        if (has.getCount() >= stack.getMaxStackSize()) return Laid.FUEL_FULL;
        setFuel(stack.copyWithCount(has.getCount() + 1));
        stack.shrink(1);
        return Laid.LAID;
    }

    /** What lies ready once this many of it have caught. What they leave behind stays in their place, or falls when more lies there. */
    static ItemStack caught(final Level level, final BlockPos pos, final ItemStack fuel, final int count) {
        ItemStack rest = fuel;
        for (int i = 0; i < count; i++) {
            final ItemStack left = rest.getCraftingRemainingItem();
            rest = rest.copyWithCount(rest.getCount() - 1);
            if (rest.isEmpty()) rest = left;
            else if (!left.isEmpty()) StationEntity.fall(level, pos.above(), left);
        }
        return rest;
    }
}
