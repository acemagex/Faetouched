package dev.acemagex.heddle.input;

import io.netty.buffer.ByteBuf;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * {@code heddle:unused_use}, client to server (suite/heddle/docs/zone-watches-and-input.md): a fresh right-click the game found nothing
 * to do with. What it was aimed at (a block with its face and the point hit, an entity's ID, or a miss), the hotbar slot
 * selected, whether a block was being mined, and the mods' client notes, one {@code long} each (since 0.9.0). Internal.
 */
public record UnusedUsePayload(Kind kind, BlockPos pos, Direction face, Vec3 location, int entityId, int slot, boolean whileMining,
        Map<ResourceLocation, Long> notes) implements CustomPacketPayload {

    public enum Kind { MISS, BLOCK, ENTITY }

    /** The most notes a report carries; a report with more is refused when read (so at most 16 x (an ID + 8 bytes)). */
    public static final int MAX_NOTES = 16;

    public static final Type<UnusedUsePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("heddle", "unused_use"));

    public UnusedUsePayload {
        Objects.requireNonNull(kind, "kind");
        pos = Objects.requireNonNull(pos, "pos").immutable();
        Objects.requireNonNull(face, "face");
        Objects.requireNonNull(location, "location");
        notes = Map.copyOf(notes);
    }

    public static final StreamCodec<ByteBuf, UnusedUsePayload> STREAM_CODEC = StreamCodec.of(UnusedUsePayload::write, UnusedUsePayload::read);

    private static void write(final ByteBuf b, final UnusedUsePayload p) {
        final FriendlyByteBuf buf = new FriendlyByteBuf(b);
        buf.writeEnum(p.kind);
        buf.writeBlockPos(p.pos);
        buf.writeEnum(p.face);
        buf.writeDouble(p.location.x);
        buf.writeDouble(p.location.y);
        buf.writeDouble(p.location.z);
        buf.writeVarInt(p.entityId);
        buf.writeVarInt(p.slot);
        buf.writeBoolean(p.whileMining);
        buf.writeVarInt(p.notes.size());
        for (final Map.Entry<ResourceLocation, Long> e : p.notes.entrySet()) {
            buf.writeResourceLocation(e.getKey());
            buf.writeLong(e.getValue());
        }
    }

    private static UnusedUsePayload read(final ByteBuf b) {
        final FriendlyByteBuf buf = new FriendlyByteBuf(b);
        final Kind kind = buf.readEnum(Kind.class);
        final BlockPos pos = buf.readBlockPos();
        final Direction face = buf.readEnum(Direction.class);
        final Vec3 location = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
        final int entityId = buf.readVarInt();
        final int slot = buf.readVarInt();
        final boolean whileMining = buf.readBoolean();
        final int n = buf.readVarInt();
        if (n < 0 || n > MAX_NOTES) throw new IllegalArgumentException("heddle:unused_use carries " + n + " notes (at most " + MAX_NOTES + ")");
        final Map<ResourceLocation, Long> notes = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            final ResourceLocation id = buf.readResourceLocation();
            notes.put(id, buf.readLong());
        }
        return new UnusedUsePayload(kind, pos, face, location, entityId, slot, whileMining, notes);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
