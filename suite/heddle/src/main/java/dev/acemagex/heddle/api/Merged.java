package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * What a {@link Merger} gives: a value, no value ("the result carries none"), or a refusal, which keeps the
 * portions apart. Since 0.6.0, both {@link Value} and {@link Absent} may also carry a remainder {@link Tag} for a
 * holder; every tag is copied on the way in and on the way out.
 *
 * <p>Since 0.6.0 {@link Absent} is no longer one shared instance: test with {@code instanceof Merged.Absent}, never
 * {@code == Merged.absent()}.
 *
 * @param <T> the component's value type
 */
public sealed interface Merged<T> {

    /** The merged value, with no remainder. */
    static <T> Merged<T> value(final T value) {
        return new Value<>(value, null);
    }

    /** The merged value with an optional remainder tag for the holder (copied). Since 0.6.0. */
    static <T> Merged<T> value(final T value, @Nullable final Tag remainder) {
        return new Value<>(value, remainder);
    }

    /** The result carries no value of this component and no remainder. */
    static <T> Merged<T> absent() {
        return new Absent<>(null);
    }

    /**
     * The result carries no value of this component, with an optional remainder tag for the holder (copied) — for
     * instance, every quale landed on its default while the running exact figure is not exact. Since 0.6.0.
     */
    static <T> Merged<T> absent(@Nullable final Tag remainder) {
        return new Absent<>(remainder);
    }

    /** The portions cannot be put together. */
    static <T> Merged<T> refused(final Component reason) {
        return new Refused<>(reason);
    }

    /**
     * The merged value and an optional remainder tag for the holder (copied in and out). Since 0.6.0: {@code remainder}
     * added; {@link #Value(Object)} stays for none.
     */
    record Value<T>(T value, @Nullable Tag remainder) implements Merged<T> {

        public Value {
            Objects.requireNonNull(value, "value");
            remainder = remainder == null ? null : remainder.copy();
        }

        public Value(final T value) {
            this(value, null);
        }

        @Nullable
        public Tag remainder() {
            return remainder == null ? null : remainder.copy();
        }
    }

    /**
     * The result carries no value of this component, optionally with a remainder tag for the holder (copied in and
     * out). No longer one shared instance since 0.6.0.
     */
    final class Absent<T> implements Merged<T> {
        @Nullable private final Tag remainder;

        private Absent(@Nullable final Tag remainder) {
            this.remainder = remainder == null ? null : remainder.copy();
        }

        /** The holder's remainder tag for this component (copied), or empty when none. Since 0.6.0. */
        public Optional<Tag> remainder() {
            return remainder == null ? Optional.empty() : Optional.of(remainder.copy());
        }

        @Override
        public boolean equals(final Object o) {
            return o instanceof Absent<?> other && Objects.equals(remainder, other.remainder);
        }

        @Override
        public int hashCode() {
            return Objects.hashCode(remainder);
        }

        @Override
        public String toString() {
            return remainder == null ? "Merged.Absent" : "Merged.Absent[remainder=" + remainder + "]";
        }
    }

    /** The portions cannot be put together. */
    record Refused<T>(Component reason) implements Merged<T> {
        public Refused {
            Objects.requireNonNull(reason, "reason");
        }
    }
}
