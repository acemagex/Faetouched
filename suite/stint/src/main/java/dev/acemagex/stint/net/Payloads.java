package dev.acemagex.stint.net;

import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.api.Acts;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Stint's payloads (docs/architecture.md), network version {@link #VERSION}: a change to any of them moves
 * it, and NeoForge then refuses a client of another version at login, as {@code stint:format} exists to make sure.
 */
public final class Payloads {

    public static final String VERSION = "8";
    /** A live view's bytes at most (0.9.0). */
    public static final int MAX_VIEW = 4096;
    /** At most this many summaries in one {@code stint:summary}. */
    public static final int MAX_BATCH = 64;

    private Payloads() {
    }

    private static ResourceLocation rl(final String path) {
        return ResourceLocation.fromNamespaceAndPath("stint", path);
    }

    /** {@code stint:summary}: summaries, each under its own cap. */
    public record SummaryBatch(List<Summary> summaries) implements CustomPacketPayload {
        public static final Type<SummaryBatch> TYPE = new Type<>(rl("summary"));
        public static final StreamCodec<ByteBuf, SummaryBatch> CODEC = StreamCodec.of((b, p) -> {
            new FriendlyByteBuf(b).writeVarInt(p.summaries.size());
            for (final Summary s : p.summaries) Summary.STREAM_CODEC.encode(b, s);
        }, b -> {
            final int n = new FriendlyByteBuf(b).readVarInt();
            if (n < 0 || n > MAX_BATCH) throw new IllegalArgumentException("a batch of " + n + " summaries");
            final List<Summary> out = new ArrayList<>(n);
            for (int i = 0; i < n; i++) out.add(Summary.STREAM_CODEC.decode(b));
            return new SummaryBatch(out);
        });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** {@code stint:linked} (0.29.0): how many links the sheet on a board has now, to everybody who has its chunk. */
    public record Linked(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension, net.minecraft.core.BlockPos pos, int done) implements CustomPacketPayload {
        public static final Type<Linked> TYPE = new Type<>(rl("linked"));
        public static final StreamCodec<ByteBuf, Linked> CODEC = StreamCodec.composite(net.minecraft.resources.ResourceKey.streamCodec(net.minecraft.core.registries.Registries.DIMENSION), Linked::dimension,
                net.minecraft.core.BlockPos.STREAM_CODEC, Linked::pos,
                net.minecraft.network.codec.ByteBufCodecs.VAR_INT, Linked::done, Linked::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** {@code stint:table_turn} (0.31.0): a key pressed to turn the piece on a tracing table. */
    public record TableTurn(net.minecraft.core.BlockPos pos, dev.acemagex.stint.table.Way way) implements CustomPacketPayload {
        public static final Type<TableTurn> TYPE = new Type<>(rl("table_turn"));
        public static final StreamCodec<ByteBuf, TableTurn> CODEC = StreamCodec.composite(net.minecraft.core.BlockPos.STREAM_CODEC, TableTurn::pos,
                net.minecraft.network.codec.ByteBufCodecs.idMapper(i -> dev.acemagex.stint.table.Way.values()[i], dev.acemagex.stint.table.Way::ordinal), TableTurn::way, TableTurn::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** {@code stint:forget}: identities the client drops. */
    public record Forget(List<TargetIdentity> identities) implements CustomPacketPayload {
        public static final Type<Forget> TYPE = new Type<>(rl("forget"));
        public static final StreamCodec<ByteBuf, Forget> CODEC = StreamCodec.of((b, p) -> {
            new FriendlyByteBuf(b).writeVarInt(p.identities.size());
            for (final TargetIdentity t : p.identities) TargetIdentity.STREAM_CODEC.encode(b, t);
        }, b -> {
            final int n = new FriendlyByteBuf(b).readVarInt();
            if (n < 0 || n > 4096) throw new IllegalArgumentException("a forget of " + n);
            final List<TargetIdentity> out = new ArrayList<>(n);
            for (int i = 0; i < n; i++) out.add(TargetIdentity.STREAM_CODEC.decode(b));
            return new Forget(out);
        });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** {@code stint:holders}: a target's holders. */
    public record Holders(TargetIdentity identity, List<UUID> holders) implements CustomPacketPayload {
        public static final Type<Holders> TYPE = new Type<>(rl("holders"));
        public static final StreamCodec<ByteBuf, Holders> CODEC = StreamCodec.of((b, p) -> {
            TargetIdentity.STREAM_CODEC.encode(b, p.identity);
            new FriendlyByteBuf(b).writeVarInt(p.holders.size());
            for (final UUID u : p.holders) UUIDUtil.STREAM_CODEC.encode(b, u);
        }, b -> {
            final TargetIdentity id = TargetIdentity.STREAM_CODEC.decode(b);
            final int n = new FriendlyByteBuf(b).readVarInt();
            if (n < 0 || n > 64) throw new IllegalArgumentException("holders: " + n);
            final List<UUID> out = new ArrayList<>(n);
            for (int i = 0; i < n; i++) out.add(UUIDUtil.STREAM_CODEC.decode(b));
            return new Holders(id, out);
        });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** {@code stint:choreography}: one start message for a short timeline every watcher plays from its start in game time. */
    public record Choreography(TargetIdentity identity, ResourceLocation id, long start, int ticks, CompoundTag params) implements CustomPacketPayload {
        public static final Type<Choreography> TYPE = new Type<>(rl("choreography"));
        public static final StreamCodec<ByteBuf, Choreography> CODEC = StreamCodec.of((b, p) -> {
            TargetIdentity.STREAM_CODEC.encode(b, p.identity);
            final FriendlyByteBuf buf = new FriendlyByteBuf(b);
            buf.writeResourceLocation(p.id);
            buf.writeLong(p.start);
            buf.writeVarInt(p.ticks);
            buf.writeNbt(p.params);
        }, b -> {
            final TargetIdentity identity = TargetIdentity.STREAM_CODEC.decode(b);
            final FriendlyByteBuf buf = new FriendlyByteBuf(b);
            return new Choreography(identity, buf.readResourceLocation(), buf.readLong(), buf.readVarInt(), (CompoundTag) buf.readNbt(NbtAccounter.unlimitedHeap()));
        });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** {@code stint:act}: a client's act on a step, as bytes coded by the step type's own codec (at most {@link Acts#MAX_BYTES}). */
    public record Act(TargetIdentity identity, String step, byte[] bytes) implements CustomPacketPayload {
        public static final Type<Act> TYPE = new Type<>(rl("act"));
        public static final StreamCodec<ByteBuf, Act> CODEC = StreamCodec.of((b, p) -> {
            TargetIdentity.STREAM_CODEC.encode(b, p.identity);
            final FriendlyByteBuf buf = new FriendlyByteBuf(b);
            buf.writeUtf(p.step, 32);
            buf.writeByteArray(p.bytes);
        }, b -> {
            final TargetIdentity identity = TargetIdentity.STREAM_CODEC.decode(b);
            final FriendlyByteBuf buf = new FriendlyByteBuf(b);
            return new Act(identity, buf.readUtf(32), buf.readByteArray(Acts.MAX_BYTES));
        });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** {@code stint:live} (0.9.0): a live session's view, as bytes coded by its mechanic's own codec (at most {@link #MAX_VIEW}). */
    public record Live(TargetIdentity identity, String step, ResourceLocation mechanic, byte[] bytes) implements CustomPacketPayload {
        public static final Type<Live> TYPE = new Type<>(rl("live"));
        public static final StreamCodec<ByteBuf, Live> CODEC = StreamCodec.of((b, p) -> {
            TargetIdentity.STREAM_CODEC.encode(b, p.identity);
            final FriendlyByteBuf buf = new FriendlyByteBuf(b);
            buf.writeUtf(p.step, 32);
            buf.writeResourceLocation(p.mechanic);
            buf.writeByteArray(p.bytes);
        }, b -> {
            final TargetIdentity identity = TargetIdentity.STREAM_CODEC.decode(b);
            final FriendlyByteBuf buf = new FriendlyByteBuf(b);
            return new Live(identity, buf.readUtf(32), buf.readResourceLocation(), buf.readByteArray(MAX_VIEW));
        });

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** {@code stint:format}: never sent; its version is checked at login. */
    public record Format() implements CustomPacketPayload {
        public static final Type<Format> TYPE = new Type<>(rl("format"));
        public static final StreamCodec<ByteBuf, Format> CODEC = StreamCodec.unit(new Format());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
