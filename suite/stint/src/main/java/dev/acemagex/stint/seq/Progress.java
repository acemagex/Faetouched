package dev.acemagex.stint.seq;

import dev.acemagex.stint.api.StepState;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

/**
 * Which steps of a sequence are open, given each step's mark (required or optional) and state: pure logic, no game.
 *
 * <p>The contract's rules ("A sequence"): a sequence is ordered and ends on a required step; the current step is the
 * first required step still pending; an optional step is open from when the required step before it resolves (or from
 * the start) until the next required step resolves, and then, if unplayed, it is skipped for good; optional steps
 * between two required ones are open together, in any order; the sequence completes when its last required step
 * resolves. A step that has left pending never returns to it.
 */
public final class Progress {

    private Progress() {
    }

    /** The index of the first required step still pending; empty when every required step has resolved. */
    public static OptionalInt current(final List<Boolean> optional, final List<StepState> states) {
        check(optional, states);
        for (int i = 0; i < states.size(); i++) {
            if (!optional.get(i) && states.get(i) == StepState.PENDING) return OptionalInt.of(i);
        }
        return OptionalInt.empty();
    }

    /** Every step open now: the current required step and the pending optional steps before it and after the last
     *  resolved required step. Empty when the sequence is complete. */
    public static List<Integer> open(final List<Boolean> optional, final List<StepState> states) {
        final OptionalInt cur = current(optional, states);
        final List<Integer> out = new ArrayList<>();
        if (cur.isEmpty()) return out;
        int from = 0;
        for (int i = cur.getAsInt() - 1; i >= 0; i--) {
            if (!optional.get(i)) {
                from = i + 1;
                break;
            }
        }
        for (int i = from; i < cur.getAsInt(); i++) {
            if (states.get(i) == StepState.PENDING) out.add(i);
        }
        out.add(cur.getAsInt());
        return out;
    }

    /** True when every required step has resolved (the last step is required, so this is the end of the sequence). */
    public static boolean complete(final List<Boolean> optional, final List<StepState> states) {
        return current(optional, states).isEmpty();
    }

    /**
     * The states after step {@code index} resolves to {@code to}: refused unless it is open and {@code to} is not
     * pending (no return to pending); when it was the current required step, the optional steps still pending before
     * it are skipped. Returns a new list; the given one is never changed.
     */
    public static List<StepState> resolve(final List<Boolean> optional, final List<StepState> states, final int index, final StepState to) {
        if (to == StepState.PENDING) throw new IllegalArgumentException("a step never returns to pending");
        if (!open(optional, states).contains(index)) throw new IllegalArgumentException("step " + index + " is not open");
        if (to == StepState.SKIPPED && !optional.get(index)) throw new IllegalArgumentException("only an optional step is skipped");
        final List<StepState> next = new ArrayList<>(states);
        next.set(index, to);
        if (!optional.get(index)) {
            for (int i = 0; i < index; i++) {
                if (next.get(i) == StepState.PENDING) next.set(i, StepState.SKIPPED);
            }
        }
        return next;
    }

    /** The steps that became open with this change (in {@code after} and not in {@code before}): those to begin. */
    public static List<Integer> opened(final List<Boolean> optional, final List<StepState> before, final List<StepState> after) {
        final List<Integer> was = open(optional, before);
        final List<Integer> out = new ArrayList<>();
        for (final int i : open(optional, after)) {
            if (!was.contains(i)) out.add(i);
        }
        return out;
    }

    private static void check(final List<Boolean> optional, final List<StepState> states) {
        if (optional.size() != states.size()) throw new IllegalArgumentException(optional.size() + " marks for " + states.size() + " states");
        if (optional.isEmpty()) throw new IllegalArgumentException("a sequence has at least one step");
        if (optional.get(optional.size() - 1)) throw new IllegalArgumentException("a sequence ends on a required step");
    }
}
