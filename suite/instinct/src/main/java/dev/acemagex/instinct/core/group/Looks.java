package dev.acemagex.instinct.core.group;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Which of many groups may look at the land in one tick: to look asks much of it, so however many hunt at once, only so many
 * look. Those in a hurry go first, then whoever has waited longest.
 */
public final class Looks {
    /** One group that would look now, and the tick it last did in. */
    public record Due<T>(T who, boolean hurried, int last) {
    }

    private Looks() {
    }

    public static <T> List<T> next(final List<Due<T>> due, final int most) {
        final List<Due<T>> order = new ArrayList<>(due);
        order.sort(Comparator.comparing((Due<T> d) -> !d.hurried()).thenComparingInt(Due::last));
        return order.stream().limit(most).map(Due::who).toList();
    }
}
