package dev.acemagex.heddle.api;

import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;

/**
 * One portion handed to a {@link Merger}: a component value ({@code null} when this portion carries none), the amount
 * it sits on, and the remainder its holder kept from its last merge ({@code null} when none). The remainder tag is
 * copied on the way in and on the way out so later edits to a caller's tag never change this portion. Since 0.6.0.
 *
 * @param <T> the component's value type
 * @param value the portion's component value, or null
 * @param amount the amount this portion sits on (0 or more; items, millibuckets, a gas amount)
 * @param remainder the holder's remainder tag for this component, or null
 */
public record MergePortion<T>(@Nullable T value, long amount, @Nullable Tag remainder) {

    public MergePortion {
        if (amount < 0) throw new IllegalArgumentException("amount below 0: " + amount);
        remainder = remainder == null ? null : remainder.copy();
    }

    /** A portion with no remainder. */
    public MergePortion(@Nullable final T value, final long amount) {
        this(value, amount, null);
    }

    @Nullable
    public Tag remainder() {
        return remainder == null ? null : remainder.copy();
    }
}
