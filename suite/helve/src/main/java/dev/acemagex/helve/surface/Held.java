package dev.acemagex.helve.surface;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What was in one hand, as far as a hold goes by it.
 *
 * @param stack the live stack, not a copy: what happens to it there is no swap
 * @param item  its item then, since a stack that is used up says it is air
 */
record Held(ItemStack stack, Item item) {

    static Held of(final ItemStack now) {
        return new Held(now, now.getItem());
    }

    /** Whether the hand holds that thing still. Worn or charged meanwhile, it is the same; so is its exact like. Another of its kind is not. */
    boolean still(final ItemStack now) {
        return now.getItem() == item && (now == stack || ItemStack.isSameItemSameComponents(now, stack));
    }
}
