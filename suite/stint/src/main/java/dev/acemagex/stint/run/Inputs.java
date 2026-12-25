package dev.acemagex.stint.run;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

/** Which of a player's stacks a step's inputs are drawn from (0.14.0). Plain numbers, so it is tested with no game. */
final class Inputs {

    /** Whether an input takes from a slot. */
    @FunctionalInterface
    interface Fits {
        boolean test(int input, int slot);
    }

    /**
     * What each input takes from each slot, or, when one falls short, which ({@code lacking}, else -1) and how many it found
     * ({@code have}).
     */
    record Allotted(int[][] taken, int lacking, int have) { }

    private Inputs() {
    }

    /**
     * A player's stacks in the order inputs are drawn from: the held one, the other slots, the off hand (0.21.0; before it
     * the slots alone set the order, so of two that fit the one held could be left). {@code selected} is the held one's slot.
     */
    static <T> List<T> heldFirst(final List<T> slots, final int selected, final List<T> offhand) {
        final List<T> out = new ArrayList<>(slots);
        if (selected > 0 && selected < out.size()) out.add(0, out.remove(selected));
        out.addAll(offhand);
        return out;
    }

    /**
     * Shares the slots out: each item is counted once, inputs that name an item choose before those that name a tag, and
     * otherwise the first in the file does. Two tags that overlap can so fall short where another order would do.
     */
    static Allotted allot(final int[] wants, final IntPredicate exact, final int[] held, final Fits fits) {
        final int[][] taken = new int[wants.length][held.length];
        final int[] left = held.clone();
        for (final boolean named : new boolean[] {true, false}) {
            for (int k = 0; k < wants.length; k++) {
                if (exact.test(k) != named) continue;
                int want = wants[k];
                for (int slot = 0; slot < left.length && want > 0; slot++) {
                    if (left[slot] <= 0 || !fits.test(k, slot)) continue;
                    final int n = Math.min(want, left[slot]);
                    taken[k][slot] = n;
                    left[slot] -= n;
                    want -= n;
                }
                if (want > 0) return new Allotted(taken, k, wants[k] - want);
            }
        }
        return new Allotted(taken, -1, 0);
    }
}
