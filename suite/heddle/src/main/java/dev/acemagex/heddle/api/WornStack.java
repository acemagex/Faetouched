package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.world.item.ItemStack;

/**
 * A stack worn in a slot ({@link Worn#of}). The stack is the entity's own: copy it before changing it.
 *
 * <p>Since 0.11.0 (api-sketch-0.11.md, section 5).
 */
public record WornStack(WornSlot slot, ItemStack stack) {
    public WornStack {
        Objects.requireNonNull(slot, "slot");
        Objects.requireNonNull(stack, "stack");
    }
}
