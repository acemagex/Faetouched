package dev.acemagex.heddle.api;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

/** The result of merging carriers' data with {@link Mergers#merge}. */
public sealed interface MergeResult {

    /**
     * The portions join: {@code patch} is the joined data, against the same prototype the portions were given against,
     * and {@code remainders} holds each component type's remainder tag returned by its merger (empty when none; every
     * tag is copied on the way in and on the way out, and the returned map is unmodifiable).
     *
     * <p>Since 0.6.0: {@code remainders} added; {@link #Joined(DataComponentPatch)} stays for none (what the 0.5 forms
     * give).
     */
    record Joined(DataComponentPatch patch, Map<DataComponentType<?>, Tag> remainders) implements MergeResult {

        public Joined {
            Objects.requireNonNull(patch, "patch");
            Objects.requireNonNull(remainders, "remainders");
            remainders = copyRemainders(remainders);
        }

        /** Joined data with no remainders (what the 0.5 forms give). */
        public Joined(final DataComponentPatch patch) {
            this(patch, Map.of());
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

    /** The portions stay apart: {@code type} is the component that stopped the merge, {@code reason} why. */
    record Refused(DataComponentType<?> type, Component reason) implements MergeResult {
        public Refused {
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(reason, "reason");
        }
    }
}
