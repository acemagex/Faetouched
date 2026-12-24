package dev.acemagex.heddle.client;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** The order in which what was written is drawn (0.25.0). Plain, tested without a game. */
final class DrawOrder {

    private DrawOrder() {
    }

    /** The things used, each in its turn, but those of {@code last} after all others. */
    static <T> List<T> last(final Collection<T> used, final Collection<T> last) {
        final List<T> out = new ArrayList<>(used.size());
        for (final T t : used) if (!last.contains(t)) out.add(t);
        for (final T t : used) if (last.contains(t)) out.add(t);
        return out;
    }
}
