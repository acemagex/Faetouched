package dev.acemagex.helve.api;

import java.util.Objects;
import net.minecraft.world.item.ItemStack;

/**
 * What an arrow would send.
 *
 * @param from  the part the thing lies on, on the arrow's own surface: a click counts only while that part is as the player saw it
 * @param thing exactly what would leave, its count included
 */
public record Offer(String from, ItemStack thing) {

    public Offer {
        Objects.requireNonNull(from, "from");
        thing = Objects.requireNonNull(thing, "thing").copy();
        if (thing.isEmpty()) throw new IllegalArgumentException("nothing to offer: answer with an empty Optional");
    }
}
