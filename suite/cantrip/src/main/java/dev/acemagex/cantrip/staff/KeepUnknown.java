package dev.acemagex.cantrip.staff;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

/**
 * A record's codec that loses nothing: a field it does not know (a later version's) is read into a plain tag beside the known
 * ones and written back as it was [contract 3.1].
 */
final class KeepUnknown<T> extends MapCodec<T> {

    private final MapCodec<T> known;
    private final Function<T, CompoundTag> rest;
    private final BiFunction<T, CompoundTag, T> withRest;

    /**
     * @param rest     the unknown fields a value carries
     * @param withRest a value as read by {@code known}, given its unknown fields
     */
    KeepUnknown(final MapCodec<T> known, final Function<T, CompoundTag> rest, final BiFunction<T, CompoundTag, T> withRest) {
        this.known = known;
        this.rest = rest;
        this.withRest = withRest;
    }

    @Override
    public <U> Stream<U> keys(final DynamicOps<U> ops) {
        return known.keys(ops);
    }

    @Override
    public <U> DataResult<T> decode(final DynamicOps<U> ops, final MapLike<U> input) {
        return known.decode(ops, input).map(value -> {
            final Set<String> names = known.keys(ops).map(k -> ops.getStringValue(k).result().orElse("")).collect(Collectors.toSet());
            final CompoundTag other = new CompoundTag();
            input.entries().forEach(e -> ops.getStringValue(e.getFirst()).result().filter(k -> !names.contains(k))
                    .ifPresent(k -> other.put(k, ops.convertTo(NbtOps.INSTANCE, e.getSecond()))));
            return other.isEmpty() ? value : withRest.apply(value, other);
        });
    }

    @Override
    public <U> RecordBuilder<U> encode(final T value, final DynamicOps<U> ops, final RecordBuilder<U> prefix) {
        RecordBuilder<U> out = known.encode(value, ops, prefix);
        final CompoundTag other = rest.apply(value);
        for (final String key : other.getAllKeys()) {
            final Tag tag = other.get(key);
            out = out.add(key, NbtOps.INSTANCE.convertTo(ops, tag));
        }
        return out;
    }
}
