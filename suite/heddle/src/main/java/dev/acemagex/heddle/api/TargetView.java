package dev.acemagex.heddle.api;

import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.Set;

/**
 * A target as a rule sees it ({@link RuleContext#target()}): its identity and its named numbers, read by the quantity
 * {@code heddle:target_number}. Implemented by mods (Stint, over its record: the kind's live numbers and the numbers it
 * drew) and by Heddle ({@link #of}). May only gain default methods. {@link #number(String)} takes a name, not a record:
 * a lookup, not a callback that may grow.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 3).
 */
public interface TargetView {
    TargetIdentity identity();

    /** The number by this name, or empty when the target has none. */
    OptionalDouble number(String name);

    /** The names {@link #number} answers, when known. Default: none listed. */
    default Set<String> numberNames() {
        return Set.of();
    }

    /** A fixed view: this identity and these numbers (copied). */
    static TargetView of(final TargetIdentity identity, final Map<String, Double> numbers) {
        Objects.requireNonNull(identity, "identity");
        final Map<String, Double> copy = Map.copyOf(numbers);
        return new TargetView() {
            @Override
            public TargetIdentity identity() {
                return identity;
            }

            @Override
            public OptionalDouble number(final String name) {
                final Double v = copy.get(name);
                return v == null ? OptionalDouble.empty() : OptionalDouble.of(v);
            }

            @Override
            public Set<String> numberNames() {
                return copy.keySet();
            }

            @Override
            public String toString() {
                return "TargetView[" + identity.asKey() + ", " + copy + "]";
            }
        };
    }
}
