package dev.acemagex.stint.run;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiPredicate;
import java.util.function.UnaryOperator;

/**
 * What each player at work had in the hand of late (0.24.0). A client sends its chips up to a tenth of a second after they
 * were cut, and a new hotbar slot at its next tick, so chips cut before the tool was put away arrive after it. The player has
 * seen them cut: for a moment they still count. Server thread only.
 */
final class Hands<S> {

    /** For how many server ticks after it was last seen in the hand a stack still counts for a chip. */
    static final int LATE = 5;

    private static final class Held<S> {
        final S stack;
        int last;

        Held(final S stack, final int last) {
            this.stack = stack;
            this.last = last;
        }
    }

    private final Map<UUID, Deque<Held<S>>> hands = new HashMap<>();
    private final BiPredicate<S, S> same;
    private final UnaryOperator<S> copy;

    Hands(final BiPredicate<S, S> same, final UnaryOperator<S> copy) {
        this.same = same;
        this.copy = copy;
    }

    /** As a tick ends: what this player holds. */
    void see(final UUID player, final S stack, final int tick) {
        final Deque<Held<S>> h = hands.computeIfAbsent(player, k -> new ArrayDeque<>());
        if (!h.isEmpty() && same.test(h.getLast().stack, stack)) h.getLast().last = tick;
        else h.addLast(new Held<>(copy.apply(stack), tick));
    }

    /** What they held a moment ago, the latest first. */
    List<S> lately(final UUID player, final int tick) {
        final List<S> out = new ArrayList<>();
        final Deque<Held<S>> h = hands.get(player);
        if (h != null) h.descendingIterator().forEachRemaining(x -> {
            if (tick - x.last <= LATE) out.add(x.stack);
        });
        return out;
    }

    /** Drops all that is too old to count. */
    void forget(final int tick) {
        hands.values().forEach(h -> h.removeIf(x -> tick - x.last > LATE));
        hands.values().removeIf(Deque::isEmpty);
    }
}
