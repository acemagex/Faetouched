package dev.acemagex.qualia.recipe;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import java.util.Iterator;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * A map codec that refuses a key it does not know, as every Qualia file does. {@code type} is the dispatch key, which
 * the dispatching codec leaves in the map; {@code count} and {@code amount} are the sized forms' own keys (Multiblocked2's
 * flat sized ingredient, Create's flat sized fluid ingredient), which share the same object.
 */
final class StrictMap {

    private StrictMap() {
    }

    static <A> MapCodec<A> of(final MapCodec<A> inner, final Set<String> allowed, final String what) {
        return new MapCodec<>() {
            @Override
            public <T> Stream<T> keys(final DynamicOps<T> ops) {
                return inner.keys(ops);
            }

            @Override
            public <T> DataResult<A> decode(final DynamicOps<T> ops, final MapLike<T> input) {
                final Iterator<Pair<T, T>> it = input.entries().iterator();
                while (it.hasNext()) {
                    final Optional<String> key = ops.getStringValue(it.next().getFirst()).result();
                    if (key.isPresent() && !allowed.contains(key.get())) {
                        final String k = key.get();
                        return DataResult.error(() -> what + ": unknown key \"" + k + "\" (it has " + String.join(", ", allowed.stream().sorted().toList()) + ")");
                    }
                }
                return inner.decode(ops, input);
            }

            @Override
            public <T> RecordBuilder<T> encode(final A input, final DynamicOps<T> ops, final RecordBuilder<T> prefix) {
                return inner.encode(input, ops, prefix);
            }

            @Override
            public String toString() {
                return "StrictMap[" + inner + "]";
            }
        };
    }
}
