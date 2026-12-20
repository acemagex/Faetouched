package dev.acemagex.heddle.claim;

import dev.acemagex.heddle.api.ClaimPlace;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The input claim's two messages to a client (api-sketch-0.11.md, section 2.2): {@code heddle:input_claims} (a
 * dimension's placed claims, the whole set or changes by id) and {@code heddle:input_kinds} (every owner's kind claim,
 * always whole). Internal.
 */
public final class ClaimPayloads {

    /** The most entries or owners one message reads (a guard against a malformed message; NeoForge splits big ones). */
    static final int MAX_LIST = 1 << 16;

    private ClaimPayloads() {
    }

    static final StreamCodec<ByteBuf, ClaimTable.Entry> ENTRY = StreamCodec.of((b, e) -> {
        b.writeLong(e.id());
        ResourceLocation.STREAM_CODEC.encode(b, e.owner());
        VarInt.write(b, e.band());
        VarInt.write(b, e.buttons());
        ClaimPlace.STREAM_CODEC.encode(b, e.place());
    }, b -> new ClaimTable.Entry(b.readLong(), ResourceLocation.STREAM_CODEC.decode(b), VarInt.read(b), VarInt.read(b), ClaimPlace.STREAM_CODEC.decode(b)));

    static <T> StreamCodec<ByteBuf, List<T>> list(final StreamCodec<ByteBuf, T> one) {
        return StreamCodec.of((b, l) -> {
            VarInt.write(b, l.size());
            for (final T t : l) one.encode(b, t);
        }, b -> {
            final int n = VarInt.read(b);
            if (n < 0 || n > MAX_LIST) throw new IllegalArgumentException("a claim message's list holds 0 to " + MAX_LIST + ", not " + n);
            final List<T> out = new ArrayList<>(n);
            for (int i = 0; i < n; i++) out.add(one.decode(b));
            return out;
        });
    }

    static final StreamCodec<ByteBuf, Long> LONG = StreamCodec.of((b, l) -> b.writeLong(l), ByteBuf::readLong);

    /** A dimension's placed claims: the whole set ({@code replace}) or the changes since the last message. */
    public record Changes(ResourceLocation dimension, boolean replace, List<ClaimTable.Entry> upserts, List<Long> removed) implements CustomPacketPayload {
        public static final Type<Changes> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("heddle", "input_claims"));
        public static final StreamCodec<ByteBuf, Changes> STREAM_CODEC = StreamCodec.of((b, c) -> {
            ResourceLocation.STREAM_CODEC.encode(b, c.dimension());
            b.writeBoolean(c.replace());
            list(ENTRY).encode(b, c.upserts());
            list(LONG).encode(b, c.removed());
        }, b -> new Changes(ResourceLocation.STREAM_CODEC.decode(b), b.readBoolean(), list(ENTRY).decode(b), list(LONG).decode(b)));

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** One owner's kind claim, by registry IDs, with the server's order number (so a tie goes the same way on both sides). */
    public record KindWire(long seq, ResourceLocation owner, int band, int buttons, List<ResourceLocation> blocks, List<ResourceLocation> entities) {
        static final StreamCodec<ByteBuf, KindWire> CODEC = StreamCodec.of((b, k) -> {
            b.writeLong(k.seq());
            ResourceLocation.STREAM_CODEC.encode(b, k.owner());
            VarInt.write(b, k.band());
            VarInt.write(b, k.buttons());
            list(ResourceLocation.STREAM_CODEC).encode(b, k.blocks());
            list(ResourceLocation.STREAM_CODEC).encode(b, k.entities());
        }, b -> new KindWire(b.readLong(), ResourceLocation.STREAM_CODEC.decode(b), VarInt.read(b), VarInt.read(b), list(ResourceLocation.STREAM_CODEC).decode(b),
                list(ResourceLocation.STREAM_CODEC).decode(b)));
    }

    /** Every owner's kind claim, whole. */
    public record Kinds(List<KindWire> owners) implements CustomPacketPayload {
        public static final Type<Kinds> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("heddle", "input_kinds"));
        public static final StreamCodec<ByteBuf, Kinds> STREAM_CODEC = list(KindWire.CODEC).map(Kinds::new, Kinds::owners);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
