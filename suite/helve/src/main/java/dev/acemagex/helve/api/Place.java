package dev.acemagex.helve.api;

import java.util.Objects;
import net.minecraft.network.chat.Component;

/**
 * A part that would take a thing sent to it.
 *
 * @param part      the part's key
 * @param name      where it goes, as the player reads it: "The stand: north face"
 * @param note      what comes of it: that it fits well, or what it would replace
 * @param full      something lies there already and would be replaced. Such a place is never proposed; the player must step to it
 * @param preferred comes before other places, near or far: the player's own thing, say
 */
public record Place(String part, Component name, Component note, boolean full, boolean preferred) {

    public Place {
        Objects.requireNonNull(part, "part");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(note, "note");
    }

    public static Place empty(final String part, final Component name, final Component note) {
        return new Place(part, name, note, false, false);
    }

    public static Place full(final String part, final Component name, final Component replaces) {
        return new Place(part, name, replaces, true, false);
    }

    public Place first() {
        return new Place(part, name, note, full, true);
    }
}
