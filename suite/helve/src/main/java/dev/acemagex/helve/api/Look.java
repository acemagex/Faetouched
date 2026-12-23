package dev.acemagex.helve.api;

import java.util.List;
import java.util.Objects;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * What one player is shown while they look at a part.
 *
 * @param words at most {@value #MAX_WORDS} lines; Helve wraps a line that is too long for the screen
 * @param ghost drawn pale at the part, for a held thing that would fit; empty for none
 */
public record Look(List<Component> words, ItemStack ghost) {

    public static final int MAX_WORDS = 3;
    public static final Look NOTHING = new Look(List.of(), ItemStack.EMPTY);

    public Look {
        words = List.copyOf(words);
        if (words.size() > MAX_WORDS) throw new IllegalArgumentException("at most " + MAX_WORDS + " lines, not " + words.size());
        ghost = Objects.requireNonNull(ghost, "ghost").copy();   // it is sent later, when the hand may hold something else
    }

    public static Look words(final Component... lines) {
        return new Look(List.of(lines), ItemStack.EMPTY);
    }

    public Look withGhost(final ItemStack g) {
        return new Look(words, g);
    }
}
