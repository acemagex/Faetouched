package dev.acemagex.stint.table;

import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.Direction;

/** The four quarter turns of a piece, as whoever stands before it sees them: its near side goes that way, or its top or foot comes to them. Pure. */
public enum Way {
    LEFT, RIGHT, UP, DOWN;

    public Lie turn(final Lie lie, final Direction toward) {
        return switch (this) {
            case LEFT -> lie.turned(Direction.UP, -1);
            case RIGHT -> lie.turned(Direction.UP, 1);
            case UP -> lie.turned(right(toward), 1);
            case DOWN -> lie.turned(right(toward), -1);
        };
    }

    /** To the right of whoever looks at the side that faces {@code toward}. */
    public static Direction right(final Direction toward) {
        return Lie.cross(Direction.UP, toward);
    }

    /** The name of its arrow among what can be picked. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    static Optional<Way> of(final String key) {
        for (final Way w : values()) if (w.key().equals(key)) return Optional.of(w);
        return Optional.empty();
    }
}
