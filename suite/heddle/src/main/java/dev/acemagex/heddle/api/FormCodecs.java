package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Pattern;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Codecs the 0.10.0 forms share (suite/heddle/docs/scenes-props-and-drawings.md): keys, capped lists, and points and boxes sent as floats.
 * Package-private: part of the api package so the forms can name it, never part of the public surface.
 */
final class FormCodecs {

    private FormCodecs() {
    }

    /** A key: 1 to 32 characters of {@code [a-z0-9_./-]}. */
    static final Pattern KEY = Pattern.compile("[a-z0-9_./-]{1,32}");

    static String checkKey(final String what, final String key) {
        if (key == null || !KEY.matcher(key).matches()) throw new IllegalArgumentException(what + " key must be 1 to 32 characters of a-z 0-9 _ . / -, not " + key);
        return key;
    }

    static final Codec<String> KEY_CODEC = Codec.STRING.validate(k -> KEY.matcher(k).matches()
            ? DataResult.success(k) : DataResult.error(() -> "a key is 1 to 32 characters of a-z 0-9 _ . / -, not " + k));

    /** A short word (a prop's state): 0 to 32 characters. */
    static final Codec<String> WORD_CODEC = Codec.string(0, 32);

    /** Small numbers, each a byte, stored as a list of them. */
    static Codec<byte[]> bytes(final int max, final String what) {
        return capped(Codec.BYTE, max, what).xmap(l -> {
            final byte[] out = new byte[l.size()];
            for (int i = 0; i < out.length; i++) out[i] = l.get(i);
            return out;
        }, b -> {
            final List<Byte> out = new ArrayList<>(b.length);
            for (final byte x : b) out.add(x);
            return out;
        });
    }

    /** An AABB stored as six numbers: min x, y, z, then max x, y, z. */
    static final Codec<AABB> AABB_CODEC = Codec.DOUBLE.listOf().comapFlatMap(l -> l.size() == 6
            ? DataResult.success(new AABB(l.get(0), l.get(1), l.get(2), l.get(3), l.get(4), l.get(5)))
            : DataResult.error(() -> "a box is six numbers [minX, minY, minZ, maxX, maxY, maxZ], not " + l.size()),
            b -> List.of(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ));

    static final Codec<Vector3f> VECTOR3F_CODEC = Codec.FLOAT.listOf().comapFlatMap(l -> l.size() == 3
            ? DataResult.success(new Vector3f(l.get(0), l.get(1), l.get(2)))
            : DataResult.error(() -> "expected three numbers, not " + l.size()), v -> List.of(v.x, v.y, v.z));

    static final StreamCodec<ByteBuf, Vec3> VEC3_FLOATS = StreamCodec.of((b, v) -> {
        b.writeFloat((float) v.x);
        b.writeFloat((float) v.y);
        b.writeFloat((float) v.z);
    }, b -> new Vec3(b.readFloat(), b.readFloat(), b.readFloat()));

    static final StreamCodec<ByteBuf, Vector3f> VECTOR3F_STREAM = StreamCodec.of((b, v) -> {
        b.writeFloat(v.x);
        b.writeFloat(v.y);
        b.writeFloat(v.z);
    }, b -> new Vector3f(b.readFloat(), b.readFloat(), b.readFloat()));

    static final StreamCodec<ByteBuf, AABB> AABB_FLOATS = StreamCodec.of((b, a) -> {
        b.writeFloat((float) a.minX);
        b.writeFloat((float) a.minY);
        b.writeFloat((float) a.minZ);
        b.writeFloat((float) a.maxX);
        b.writeFloat((float) a.maxY);
        b.writeFloat((float) a.maxZ);
    }, b -> new AABB(b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat()));

    static final StreamCodec<ByteBuf, String> KEY_STREAM = StreamCodec.of((b, k) -> new FriendlyByteBuf(b).writeUtf(k, 32),
            b -> checkKey("a sent", new FriendlyByteBuf(b).readUtf(32)));

    static final StreamCodec<ByteBuf, String> WORD_STREAM = StreamCodec.of((b, k) -> new FriendlyByteBuf(b).writeUtf(k, 32),
            b -> new FriendlyByteBuf(b).readUtf(32));

    /** A list of at most {@code max} entries, refused past it when read or written. */
    static <T> Codec<List<T>> capped(final Codec<T> codec, final int max, final String what) {
        return codec.listOf().validate(l -> l.size() <= max ? DataResult.success(l) : DataResult.error(() -> "at most " + max + " " + what + ", not " + l.size()));
    }

    /** The sent list: a count, then each; a count past {@code max} fails, so a bad message ends as a malformed payload does. */
    static <B extends ByteBuf, T> StreamCodec<B, List<T>> cappedList(final StreamCodec<? super B, T> codec, final int max, final String what) {
        return StreamCodec.of((b, l) -> {
            if (l.size() > max) throw new IllegalArgumentException("at most " + max + " " + what + ", not " + l.size());
            net.minecraft.network.VarInt.write(b, l.size());
            for (final T t : l) codec.encode(b, t);
        }, b -> {
            final int n = net.minecraft.network.VarInt.read(b);
            if (n < 0 || n > max) throw new IllegalArgumentException("at most " + max + " " + what + ", not " + n);
            final List<T> out = new ArrayList<>(n);
            for (int i = 0; i < n; i++) out.add(codec.decode(b));
            return List.copyOf(out);
        });
    }

    /** Keys unique within a list. */
    static <T> List<T> uniqueKeys(final String what, final List<T> list, final Function<T, String> key, final int max) {
        final List<T> copy = List.copyOf(list);
        if (copy.size() > max) throw new IllegalArgumentException("at most " + max + " " + what + ", not " + copy.size());
        final java.util.Set<String> seen = new java.util.HashSet<>();
        for (final T t : copy) if (!seen.add(key.apply(t))) throw new IllegalArgumentException("two " + what + " share the key " + key.apply(t));
        return copy;
    }

    /**
     * A codec whose reading refuses, as a {@code DataResult} error, what a form's constructor refuses with an
     * {@code IllegalArgumentException} (a cap, a duplicate key, a box too far out), so a mod reading a saved record with
     * {@code resultOrPartial} never meets an exception (0.9.0's forms refuse the same way).
     */
    static <T> Codec<T> refusing(final Codec<T> codec) {
        return new Codec<>() {
            @Override
            public <O> DataResult<com.mojang.datafixers.util.Pair<T, O>> decode(final com.mojang.serialization.DynamicOps<O> ops, final O input) {
                try {
                    return codec.decode(ops, input);
                } catch (final IllegalArgumentException e) {
                    return DataResult.error(e::getMessage);
                }
            }

            @Override
            public <O> DataResult<O> encode(final T input, final com.mojang.serialization.DynamicOps<O> ops, final O prefix) {
                try {
                    return codec.encode(input, ops, prefix);
                } catch (final IllegalArgumentException e) {
                    return DataResult.error(e::getMessage);
                }
            }

            @Override
            public String toString() {
                return "refusing " + codec;
            }
        };
    }

    private static final StreamCodec<ByteBuf, Component> BARE_WORDS = ByteBufCodecs.fromCodec(ComponentSerialization.CODEC);

    /**
     * Styled words (0.25.0). A style may show an item to whoever points at the words, and an item's enchantments need the
     * registries: a scene's buffer has them. In a buffer without, such words are refused.
     */
    static final StreamCodec<ByteBuf, Component> WORDS = new StreamCodec<>() {
        @Override
        public Component decode(final ByteBuf b) {
            return b instanceof RegistryFriendlyByteBuf r ? ComponentSerialization.STREAM_CODEC.decode(r) : BARE_WORDS.decode(b);
        }

        @Override
        public void encode(final ByteBuf b, final Component words) {
            if (b instanceof RegistryFriendlyByteBuf r) ComponentSerialization.STREAM_CODEC.encode(r, words);
            else BARE_WORDS.encode(b, words);
        }
    };

    /** ARGB as a stored number (any int) and sent as four bytes. */
    static final StreamCodec<ByteBuf, Integer> ARGB = StreamCodec.of((b, c) -> b.writeInt(c), ByteBuf::readInt);
}
