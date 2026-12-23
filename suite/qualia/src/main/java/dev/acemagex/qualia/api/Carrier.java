package dev.acemagex.qualia.api;

import java.util.Locale;
import java.util.Optional;

/** The kinds of thing a quale's value can sit on, as a quale file's {@code carriers} writes them. */
public enum Carrier {
    /** An item stack. */
    ITEM,
    /** A fluid stack. */
    FLUID,
    /** Gas in a cell of the world ({@link GasGrades}). In a tank it is a {@link #FLUID}: a quale that a tank keeps lists both. */
    GAS,
    /**
     * An entity: a mob, an animal, a player, any entity. Its values sit in Qualia's data attachment on the entity, saved
     * with it and sent to the clients that see it. Since 0.4.0.
     */
    ENTITY;

    /** The name data writes: {@code item}, {@code fluid}, {@code gas}. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The carrier data names, or empty. */
    public static Optional<Carrier> byId(final String id) {
        for (final Carrier c : values()) {
            if (c.id().equals(id)) return Optional.of(c);
        }
        return Optional.empty();
    }
}
