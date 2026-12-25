package dev.acemagex.anneal.data;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapLike;
import dev.acemagex.heddle.api.Spelling;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** The small codecs every one of Anneal's files is read with: known keys only, either spelling, colours and names as text. */
public final class Strict {

    private static final Pattern NAME = Pattern.compile("[a-z0-9_]{1,32}");
    private static final Pattern HEX = Pattern.compile("#[0-9A-Fa-f]{6}");

    /** A name of a band: the end of a translation key. */
    static final Codec<String> WORD = Codec.STRING.validate(s -> NAME.matcher(s).matches()
            ? DataResult.success(s) : DataResult.error(() -> "\"" + s + "\" is not a name (1 to 32 of a-z, 0-9 and _)"));

    /** A colour written {@code "#RRGGBB"}. */
    static final Codec<Integer> COLOUR = Codec.STRING.comapFlatMap(s -> HEX.matcher(s).matches()
            ? DataResult.success(Integer.parseInt(s.substring(1), 16))
            : DataResult.error(() -> "\"" + s + "\" is not a colour (write \"#RRGGBB\")"), c -> String.format("#%06X", c));

    private Strict() {
    }

    public static Codec<Double> number(final double min, final double max) {
        return Codec.DOUBLE.validate(v -> v >= min && v <= max
                ? DataResult.success(v) : DataResult.error(() -> v + " is not from " + plain(min) + " to " + plain(max)));
    }

    /** A whole number: the game's own reader drops what is after the point without a word. */
    public static Codec<Integer> whole(final int min, final int max) {
        return number(min, max).comapFlatMap(v -> v == Math.rint(v) ? DataResult.success((int) (double) v) : DataResult.error(() -> v + " is not a whole number"), Integer::doubleValue);
    }

    private static String plain(final double v) {
        return v == Math.rint(v) ? Long.toString((long) v) : Double.toString(v);
    }

    /** Reads an object with {@code inner}, refusing a key it does not know; either spelling of a known key is taken, never both. */
    public static <T> Codec<T> object(final Codec<T> inner, final String... keys) {
        final Set<String> known = Set.of(keys);
        return new Codec<>() {
            @Override
            public <O> DataResult<Pair<T, O>> decode(final DynamicOps<O> ops, final O input) {
                final DataResult<MapLike<O>> map = ops.getMap(input);
                if (map.result().isEmpty()) return DataResult.error(() -> "an object was expected, not " + input);
                final Map<O, O> settled = new LinkedHashMap<>();
                final Set<String> seen = new java.util.HashSet<>();
                final List<String> wrong = new ArrayList<>();
                map.result().get().entries().forEach(e -> {
                    final String key = ops.getStringValue(e.getFirst()).result().orElse(String.valueOf(e.getFirst()));
                    final String own = known.contains(key) ? key : Spelling.other(key).filter(known::contains).orElse(null);
                    if (own == null) wrong.add("unknown key \"" + key + "\" (the keys are " + String.join(", ", known.stream().sorted().toList()) + ")");
                    else if (!seen.add(own)) wrong.add("\"" + own + "\" is given in both spellings: give one of them");
                    else settled.put(ops.createString(own), e.getSecond());
                });
                if (!wrong.isEmpty()) return DataResult.error(() -> String.join("; ", wrong));
                return inner.decode(ops, ops.createMap(settled)).map(p -> Pair.of(p.getFirst(), input));
            }

            @Override
            public <O> DataResult<O> encode(final T value, final DynamicOps<O> ops, final O prefix) {
                return inner.encode(value, ops, prefix);
            }
        };
    }
}
