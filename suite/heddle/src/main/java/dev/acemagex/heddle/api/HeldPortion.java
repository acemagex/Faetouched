package dev.acemagex.heddle.api;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.nbt.Tag;

/**
 * One holder's (or plain stack's) portion of a shared prototype for {@link Mergers#merge(net.minecraft.core.component.DataComponentMap, MergeContext, java.util.List)}:
 * its component patch, its amount, and the remainder tags its holder kept per component type. Every tag is copied on
 * the way in and on the way out, and the returned map is unmodifiable. Since 0.6.0.
 *
 * @param patch this portion's changes from the shared prototype
 * @param amount the amount this portion sits on (0 or more; items, millibuckets, a gas amount)
 * @param remainders the holder's remainder tags by component type (empty when none; no null keys or values)
 */
public record HeldPortion(DataComponentPatch patch, long amount, Map<DataComponentType<?>, Tag> remainders) {

    public HeldPortion {
        Objects.requireNonNull(patch, "patch");
        if (amount < 0) throw new IllegalArgumentException("amount below 0: " + amount);
        Objects.requireNonNull(remainders, "remainders");
        remainders = copyRemainders(remainders);
    }

    /** A portion with no remainders. */
    public HeldPortion(final DataComponentPatch patch, final long amount) {
        this(patch, amount, Map.of());
    }

    public Map<DataComponentType<?>, Tag> remainders() {
        return copyRemainders(remainders);
    }

    private static Map<DataComponentType<?>, Tag> copyRemainders(final Map<DataComponentType<?>, Tag> source) {
        if (source.isEmpty()) return Map.of();
        final Map<DataComponentType<?>, Tag> copy = new LinkedHashMap<>(source.size());
        for (final Map.Entry<DataComponentType<?>, Tag> e : source.entrySet()) {
            final DataComponentType<?> key = Objects.requireNonNull(e.getKey(), "remainder key");
            final Tag tag = Objects.requireNonNull(e.getValue(), "remainder tag");
            copy.put(key, tag.copy());
        }
        return Collections.unmodifiableMap(copy);
    }
}
