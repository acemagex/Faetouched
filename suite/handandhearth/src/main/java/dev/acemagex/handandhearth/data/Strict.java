package dev.acemagex.handandhearth.data;

import com.google.gson.JsonElement;
import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import dev.acemagex.handandhearth.rules.Amount;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/** The small codecs every one of the mod's files is read with: known keys only, numbers to the thousandth, and an error that says where it is. */
final class Strict {

    private static final Pattern NAME = Pattern.compile("[a-z0-9_]{1,32}");
    private static final Codec<List<Dynamic<?>>> PARTS = Codec.PASSTHROUGH.listOf();

    /** A name of a stage, a dose, a reading, a level or a pool. */
    static final Codec<String> NAMED = Codec.STRING.validate(s -> NAME.matcher(s).matches()
            ? DataResult.success(s) : DataResult.error(() -> "\"" + s + "\" is not a name (1 to 32 of a-z, 0-9 and _)"));

    /** A piece of the file left as it stands, for Heddle to read. */
    static final Codec<JsonElement> JSON = Codec.PASSTHROUGH.xmap(d -> d.convert(JsonOps.INSTANCE).getValue(), j -> new Dynamic<>(JsonOps.INSTANCE, j));

    /** A colour as {@code #rrggbb}. */
    static final Codec<Integer> COLOUR = Codec.STRING.comapFlatMap(s -> s.length() == 7 && s.charAt(0) == '#' && s.chars().skip(1).allMatch(c -> Character.digit(c, 16) >= 0 && c < 128)
            ? DataResult.success(Integer.parseInt(s.substring(1), 16)) : DataResult.error(() -> "\"" + s + "\" is no colour (#rrggbb)"), c -> String.format(java.util.Locale.ROOT, "#%06x", c));

    private Strict() {
    }

    /** A number, kept as a count of thousandths. */
    static Codec<Long> amount(final long min, final long max) {
        return Codec.DOUBLE.comapFlatMap(v -> {
            if (!(v >= Amount.number(min) && v <= Amount.number(max))) return DataResult.error(() -> plain(v) + " is not from " + plain(Amount.number(min)) + " to " + plain(Amount.number(max)));
            return Amount.fits(v) ? DataResult.success(Amount.of(v)) : DataResult.error(() -> plain(v) + " has more than three decimals");
        }, Amount::number);
    }

    /** A whole number: the game's own reader drops what is after the point without a word. */
    static Codec<Long> whole(final long min, final long max) {
        return Codec.DOUBLE.comapFlatMap(v -> !(v >= min && v <= max) ? DataResult.error(() -> plain(v) + " is not from " + min + " to " + max)
                : v == Math.rint(v) ? DataResult.success((long) (double) v) : DataResult.error(() -> plain(v) + " is not a whole number"), Long::doubleValue);
    }

    private static String plain(final double v) {
        return v == Math.rint(v) && Math.abs(v) < 1e15 ? Long.toString((long) v) : Double.toString(v);
    }

    /** One of a few words. */
    static <T> Codec<T> word(final Map<String, T> words) {
        return Codec.STRING.comapFlatMap(s -> words.containsKey(s) ? DataResult.success(words.get(s))
                : DataResult.error(() -> "\"" + s + "\" is not one of " + String.join(", ", words.keySet().stream().sorted().toList())), v -> words.entrySet().stream()
                .filter(e -> e.getValue().equals(v)).map(Map.Entry::getKey).findFirst().orElseThrow());
    }

    /** One of two ways to write it, told apart before either is read, so that an error is about the one that was meant. */
    static <A, B> Codec<Either<A, B>> either(final Predicate<Dynamic<?>> first, final Codec<A> a, final Codec<B> b) {
        return new Codec<>() {
            @Override
            public <O> DataResult<Pair<Either<A, B>, O>> decode(final DynamicOps<O> ops, final O input) {
                return first.test(new Dynamic<>(ops, input)) ? a.decode(ops, input).map(p -> p.mapFirst(Either::left)) : b.decode(ops, input).map(p -> p.mapFirst(Either::right));
            }

            @Override
            public <O> DataResult<O> encode(final Either<A, B> value, final DynamicOps<O> ops, final O prefix) {
                return value.map(v -> a.encode(v, ops, prefix), v -> b.encode(v, ops, prefix));
            }
        };
    }

    static boolean text(final Dynamic<?> d) {
        return d.asString().isSuccess();
    }

    static boolean number(final Dynamic<?> d) {
        return d.asNumber().isSuccess();
    }

    /** A key that must be there, named in what is wrong with its value. */
    static <T> MapCodec<T> field(final String key, final Codec<T> of) {
        return told(of, why -> key + ": " + why).fieldOf(key);
    }

    static <T> MapCodec<T> field(final String key, final Codec<T> of, final T otherwise) {
        return told(of, why -> key + ": " + why).optionalFieldOf(key, otherwise);
    }

    static <T> MapCodec<Optional<T>> optional(final String key, final Codec<T> of) {
        return told(of, why -> key + ": " + why).optionalFieldOf(key);
    }

    /** A key that is read and never written: what only the server runs is not sent. */
    static <T> MapCodec<Optional<T>> unsent(final String key, final Codec<T> of) {
        return optional(key, of).xmap(v -> v, v -> Optional.empty());
    }

    /** A list, from so many to so many long, with the place of what is wrong. */
    static <T> Codec<List<T>> list(final Codec<T> of, final int least, final int most) {
        return PARTS.flatXmap(all -> {
            if (all.size() < least || all.size() > most) return DataResult.error(() -> all.size() + " of them, not from " + least + " to " + most);
            final List<T> out = new ArrayList<>();
            for (int i = 0; i < all.size(); i++) {
                final String at = "[" + i + "] ";
                final DataResult<T> one = of.parse(all.get(i));
                if (one.isError()) return DataResult.error(() -> at + one.error().orElseThrow().message());
                out.add(one.getOrThrow());
            }
            return DataResult.success(out);
        }, all -> {
            final List<Dynamic<?>> out = new ArrayList<>();
            for (final T one : all) {
                final DataResult<JsonElement> written = of.encodeStart(JsonOps.INSTANCE, one);
                if (written.isError()) return DataResult.error(() -> written.error().orElseThrow().message());
                out.add(new Dynamic<>(JsonOps.INSTANCE, written.getOrThrow()));
            }
            return DataResult.success(out);
        });
    }

    /** Things by their names, no more than so many. */
    static <T> Codec<Map<String, T>> named(final Codec<T> of, final int most) {
        return Codec.<String, T>dispatchedMap(NAMED, name -> told(of, why -> name + ": " + why))
                .validate(m -> m.size() <= most ? DataResult.success(m) : DataResult.error(() -> m.size() + " of them, not up to " + most));
    }

    private static <T> Codec<T> told(final Codec<T> of, final UnaryOperator<String> how) {
        return new Codec<>() {
            @Override
            public <O> DataResult<Pair<T, O>> decode(final DynamicOps<O> ops, final O input) {
                return of.decode(ops, input).mapError(how);
            }

            @Override
            public <O> DataResult<O> encode(final T value, final DynamicOps<O> ops, final O prefix) {
                return of.encode(value, ops, prefix);
            }
        };
    }

    /** Reads an object with {@code inner}, refusing a key it does not know. */
    static <T> Codec<T> object(final Codec<T> inner, final String... keys) {
        final Set<String> known = Set.of(keys);
        return new Codec<>() {
            @Override
            public <O> DataResult<Pair<T, O>> decode(final DynamicOps<O> ops, final O input) {
                final DataResult<MapLike<O>> map = ops.getMap(input);
                if (map.isError()) return DataResult.error(() -> "an object was expected, not " + input);
                final List<String> wrong = map.getOrThrow().entries().map(e -> ops.getStringValue(e.getFirst()).result().orElse(String.valueOf(e.getFirst())))
                        .filter(key -> !known.contains(key)).toList();
                if (!wrong.isEmpty()) return DataResult.error(() -> "unknown key \"" + String.join("\", \"", wrong) + "\" (the keys are " + String.join(", ", known.stream().sorted().toList()) + ")");
                // the game's own readers take null for a key that is not there
                final List<String> none = map.getOrThrow().entries().filter(e -> e.getSecond() == null || ops.empty().equals(e.getSecond()))
                        .map(e -> ops.getStringValue(e.getFirst()).result().orElse(String.valueOf(e.getFirst()))).toList();
                if (!none.isEmpty()) return DataResult.error(() -> none.getFirst() + ": null is no value: leave the key out instead");
                return inner.decode(ops, input);
            }

            @Override
            public <O> DataResult<O> encode(final T value, final DynamicOps<O> ops, final O prefix) {
                return inner.encode(value, ops, prefix);
            }
        };
    }
}
