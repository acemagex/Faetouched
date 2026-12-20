package dev.acemagex.heddle.api;

import java.util.List;
import java.util.Objects;
import org.jetbrains.annotations.Nullable;

/**
 * Merges values of one data component type, registered for that type in {@link RegisterHeddleEvent}. One merger per
 * component type. A merge carries no random source.
 *
 * <p>Since 0.6.0 Heddle calls {@link #merge(MergeContext, List)} for every merge, passing all portions at once with
 * each portion's remainder tag and the {@link MergeContext}; a merger that implements only the 0.5 two-portion method
 * keeps working through its default pairwise fold.
 *
 * <p><b>A holder's duties.</b> Whatever holds a blend (a vessel, a tank, a gas cell) keeps the exact running figure
 * as remainder tags beside its contents; Heddle neither reads nor saves a remainder, and only carries copies between
 * a holder and a merger. A holder must:
 * <ul>
 * <li>keep the remainder tags a merge returns beside its contents, and save them with its own data;</li>
 * <li>drop them when it empties, and whenever anything but a merge sets its contents (a rule, a command, a script);</li>
 * <li>when it divides its contents between two holders, give each a copy of the remainder (a remainder is valid for any
 * part of the contents: taking some out does not change the mean of what is left);</li>
 * <li>when it takes in more of what it already holds, call the merger even when the incoming value equals its own: a
 * "same contents, so just grow the amount" shortcut keeps a remainder that is no longer true.</li>
 * </ul>
 * A stack taken out of a holder carries the patch (the rounded figure, which is what is shown) and no remainder.
 *
 * <p>Implemented by mods: it may only gain {@code default} methods.
 *
 * @param <T> the component's value type
 */
@FunctionalInterface
public interface Merger<T> {

    /**
     * The 0.5 call, unchanged: gives the value two amounts carry once put together, with no context and no remainder.
     * The default {@link #merge(MergeContext, List)} calls this only for pairs whose values differ.
     *
     * @param a the first side's value, or null when that side carries none
     * @param amountA the amount the first value sits on (items, millibuckets, a gas amount)
     * @param b the second side's value, or null
     * @param amountB the amount the second value sits on
     */
    Merged<T> merge(@Nullable T a, long amountA, @Nullable T b, long amountB);

    /**
     * Merges every portion at once, with where the merge runs. Heddle calls this method.
     *
     * <p>The default folds the portions pairwise in order through {@link #merge(Object, long, Object, long)}, ignores
     * {@code ctx} and every portion's remainder, and returns no remainder — matching 0.5's answer so a 0.5 merger keeps
     * working. A pair whose values are equal skips the two-portion call; an absent result mid-fold carries on as a
     * {@code null} value; amounts add with {@link Math#addExact(long, long)}; a refusal stops the fold at once. A
     * merger that can do better (round once over all portions, keep a remainder, read {@code ctx.side()} or
     * {@code ctx.kind()}) overrides this method. Since 0.6.0.
     *
     * @param ctx where the merge runs (side, optional registries, kind)
     * @param portions the portions to put together, in order (at least two, no null element)
     * @return the merged value (or absent / refused), optionally with a remainder tag for a holder
     * @throws IllegalArgumentException when {@code portions} is null, has fewer than two elements, or holds a null element
     * @throws ArithmeticException when adding portion amounts overflows {@code long}
     */
    default Merged<T> merge(final MergeContext ctx, final List<MergePortion<T>> portions) {
        Objects.requireNonNull(ctx, "ctx");
        if (portions == null || portions.size() < 2) {
            throw new IllegalArgumentException("merge requires at least two portions, not " + (portions == null ? "null" : portions.size()));
        }
        for (int i = 0; i < portions.size(); i++) {
            if (portions.get(i) == null) {
                throw new IllegalArgumentException("portion at index " + i + " is null");
            }
        }
        T acc = portions.get(0).value();
        long amount = portions.get(0).amount();
        for (int i = 1; i < portions.size(); i++) {
            final MergePortion<T> next = portions.get(i);
            final T nextValue = next.value();
            final long nextAmount = next.amount();
            final long combinedAmount = Math.addExact(amount, nextAmount);
            if (!Objects.equals(acc, nextValue)) {
                final Merged<T> step = merge(acc, amount, nextValue, nextAmount);
                if (step instanceof Merged.Refused<T>) return step;
                if (step instanceof Merged.Value<T> v) {
                    acc = v.value();
                } else if (step instanceof Merged.Absent<T>) {
                    acc = null;
                } else {
                    return null;
                }
            }
            amount = combinedAmount;
        }
        return acc == null ? Merged.absent() : Merged.value(acc);
    }
}
