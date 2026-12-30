package dev.acemagex.heddle.timed;

import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The timed input's four payloads (suite/heddle/docs/timed-input.md). Internal. */
public final class TimedPayloads {

    private TimedPayloads() {
    }

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath("heddle", path);
    }

    /**
     * {@code heddle:timed_start}, server to client: a run begins (or resumes). The client starts its beat when it arrives,
     * numbering from {@code firstBeat}. {@code beatsLeft} is -1 for a run with no count.
     */
    public record Start(int wire, ResourceLocation kind, String ownerKey, long firstBeat, double period, double window, int beatsLeft, boolean suppress,
            CompoundTag data, boolean resumed) implements CustomPacketPayload {
        /** The longest owner key the payload carries. */
        public static final int MAX_KEY = 256;
        /** The most data, by CompoundTag.sizeInBytes, start() lets through: under the reader's quota of 64 KiB. */
        public static final int MAX_DATA_BYTES = 60_000;
        public static final Type<Start> TYPE = new Type<>(id("timed_start"));
        public static final StreamCodec<ByteBuf, Start> STREAM_CODEC = StreamCodec.of((b, p) -> {
            final FriendlyByteBuf buf = new FriendlyByteBuf(b);
            buf.writeVarInt(p.wire);
            buf.writeResourceLocation(p.kind);
            buf.writeUtf(p.ownerKey, MAX_KEY);
            buf.writeVarLong(p.firstBeat);
            buf.writeDouble(p.period);
            buf.writeDouble(p.window);
            buf.writeVarInt(p.beatsLeft + 1);
            buf.writeBoolean(p.suppress);
            buf.writeNbt(p.data);
            buf.writeBoolean(p.resumed);
        }, b -> {
            final FriendlyByteBuf buf = new FriendlyByteBuf(b);
            final int wire = buf.readVarInt();
            final ResourceLocation kind = buf.readResourceLocation();
            final String key = buf.readUtf(MAX_KEY);
            final long first = buf.readVarLong();
            final double period = buf.readDouble();
            final double window = buf.readDouble();
            final int left = buf.readVarInt() - 1;
            final boolean suppress = buf.readBoolean();
            final CompoundTag data = buf.readNbt(NbtAccounter.create(1 << 16)) instanceof CompoundTag c ? c : new CompoundTag();
            return new Start(wire, kind, key, first, period, window, left, suppress, data, buf.readBoolean());
        });

        public Start {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(ownerKey, "ownerKey");
            data = data.copy();
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** {@code heddle:timed_stop}, server to client: a run pauses ({@code paused}) or ends. */
    public record Stop(int wire, boolean paused) implements CustomPacketPayload {
        public static final Type<Stop> TYPE = new Type<>(id("timed_stop"));
        public static final StreamCodec<ByteBuf, Stop> STREAM_CODEC = StreamCodec.of((b, p) -> {
            final FriendlyByteBuf buf = new FriendlyByteBuf(b);
            buf.writeVarInt(p.wire);
            buf.writeBoolean(p.paused);
        }, b -> {
            final FriendlyByteBuf buf = new FriendlyByteBuf(b);
            return new Stop(buf.readVarInt(), buf.readBoolean());
        });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** {@code heddle:timed_hit}, client to server: a press inside a window, sent at once. */
    public record Hit(int wire, long beat, double offset, BlockPos pos, Direction face) implements CustomPacketPayload {
        public static final Type<Hit> TYPE = new Type<>(id("timed_hit"));
        public static final StreamCodec<ByteBuf, Hit> STREAM_CODEC = StreamCodec.of((b, p) -> {
            final FriendlyByteBuf buf = new FriendlyByteBuf(b);
            buf.writeVarInt(p.wire);
            buf.writeVarLong(p.beat);
            buf.writeDouble(p.offset);
            buf.writeBlockPos(p.pos);
            buf.writeEnum(p.face);
        }, b -> {
            final FriendlyByteBuf buf = new FriendlyByteBuf(b);
            return new Hit(buf.readVarInt(), buf.readVarLong(), buf.readDouble(), buf.readBlockPos(), buf.readEnum(Direction.class));
        });

        public Hit {
            pos = Objects.requireNonNull(pos, "pos").immutable();
            Objects.requireNonNull(face, "face");
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** {@code heddle:timed_mistimed}, client to server: presses outside a window, batched (at most 64). */
    public record Mistimed(int wire, long[] beats, double[] offsets) implements CustomPacketPayload {
        public static final int MAX = 64;
        public static final Type<Mistimed> TYPE = new Type<>(id("timed_mistimed"));
        public static final StreamCodec<ByteBuf, Mistimed> STREAM_CODEC = StreamCodec.of((b, p) -> {
            final FriendlyByteBuf buf = new FriendlyByteBuf(b);
            buf.writeVarInt(p.wire);
            buf.writeVarInt(p.beats.length);
            for (int i = 0; i < p.beats.length; i++) {
                buf.writeVarLong(p.beats[i]);
                buf.writeDouble(p.offsets[i]);
            }
        }, b -> {
            final FriendlyByteBuf buf = new FriendlyByteBuf(b);
            final int wire = buf.readVarInt();
            final int n = buf.readVarInt();
            if (n < 0 || n > MAX) throw new IllegalArgumentException("heddle:timed_mistimed carries " + n + " presses (at most " + MAX + ")");
            final long[] beats = new long[n];
            final double[] offsets = new double[n];
            for (int i = 0; i < n; i++) {
                beats[i] = buf.readVarLong();
                offsets[i] = buf.readDouble();
            }
            return new Mistimed(wire, beats, offsets);
        });

        public Mistimed {
            if (beats.length != offsets.length) throw new IllegalArgumentException("beats and offsets differ in length");
            beats = beats.clone();
            offsets = offsets.clone();
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
