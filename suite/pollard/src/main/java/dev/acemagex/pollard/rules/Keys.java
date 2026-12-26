package dev.acemagex.pollard.rules;

import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/** How each of Pollard's settings in a data file is read: a key nobody reads is a slip, and refused. */
public final class Keys {

    private Keys() {
    }

    public static <T> DataResult<T> read(final JsonObject json, final Set<String> keys, final Codec<T> codec) {
        for (final String key : json.keySet()) {
            if (!keys.contains(key)) return DataResult.error(() -> unknown(key, keys));
        }
        return codec.parse(JsonOps.INSTANCE, json);
    }

    /** The same for a file the game itself reads: this codec, but one that refuses every other key. */
    static <T> Codec<T> strict(final Set<String> keys, final Codec<T> codec) {
        return Codec.of(codec, new Decoder<>() {
            @Override
            public <O> DataResult<Pair<T, O>> decode(final DynamicOps<O> ops, final O in) {
                final Optional<String> slip = ops.getMapValues(in).result().flatMap(all -> all.flatMap(e -> ops.getStringValue(e.getFirst()).result().stream()).filter(key -> !keys.contains(key)).findFirst());
                return slip.isPresent() ? DataResult.error(() -> unknown(slip.get(), keys)) : codec.decode(ops, in);
            }
        });
    }

    private static String unknown(final String key, final Set<String> keys) {
        return "unknown key \"" + key + "\" (this kind reads " + new TreeSet<>(keys) + ")";
    }

    /** A whole number in these bounds. The game's own codec cuts a fraction off without a word. */
    static Codec<Integer> whole(final int least, final int most) {
        return Codec.DOUBLE.comapFlatMap(n -> n == Math.rint(n) && n >= least && n <= most ? DataResult.success(n.intValue())
                : DataResult.error(() -> n + " is not a whole number from " + least + " to " + most), Integer::doubleValue);
    }
}
