package dev.acemagex.stint.api;

import java.util.List;
import net.minecraft.world.item.ItemStack;

/** What {@link StepContext#draw} took. */
public sealed interface DrawResult {

    /** Drawn and written into the record; copies of the stacks taken. */
    record Drawn(List<ItemStack> stacks) implements DrawResult {
        public Drawn {
            stacks = stacks.stream().map(ItemStack::copy).toList();
        }
    }

    /** Nothing drawn: the player holds fewer than asked (or there is no acting player, or the step has no input). */
    record Lacking(int have, int want) implements DrawResult { }
}
