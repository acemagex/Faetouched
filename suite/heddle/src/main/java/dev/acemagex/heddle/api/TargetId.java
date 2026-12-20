package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.Vec3i;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * What tells one target from another of its kind (api-sketch-0.9.md, section 3): a blob by its lowest member, a zone
 * by its minimum corner and size as staked, an entity by its UUID. Stored with a type tag, so a reader never needs the
 * kind to read it: {@code { "type": "block", "pos": <packed long> }}, {@code { "type": "zone", "corner": [x, y, z],
 * "size": [x, y, z] }}, {@code { "type": "entity", "uuid": <int array> }}.
 *
 * <p>The cases are frozen. Since 0.9.0.
 */
public sealed interface TargetId {

    /** A blob: its lowest member (by y, then x, then z; {@link BlobFill#lowest}). */
    record AtBlock(BlockPos pos) implements TargetId {
        public AtBlock {
            pos = Objects.requireNonNull(pos, "pos").immutable();
        }
    }

    /** A zone: its minimum corner and its size in blocks (each at least 1), as staked. */
    record Zone(BlockPos corner, Vec3i size) implements TargetId {
        public Zone {
            corner = Objects.requireNonNull(corner, "corner").immutable();
            Objects.requireNonNull(size, "size");
            if (size.getX() < 1 || size.getY() < 1 || size.getZ() < 1) throw new IllegalArgumentException("a zone's size is at least 1 each way, not " + size);
        }
    }

    /** An entity, wherever it is. */
    record OfEntity(UUID uuid) implements TargetId {
        public OfEntity {
            Objects.requireNonNull(uuid, "uuid");
        }
    }

    /** The type tag stored for each case. */
    default String type() {
        return switch (this) {
            case AtBlock b -> "block";
            case Zone z -> "zone";
            case OfEntity e -> "entity";
        };
    }

    MapCodec<AtBlock> BLOCK_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.LONG.xmap(BlockPos::of, BlockPos::asLong).fieldOf("pos").forGetter(AtBlock::pos)).apply(i, AtBlock::new));
    MapCodec<Zone> ZONE_CODEC = RecordCodecBuilder.<java.util.Map.Entry<BlockPos, Vec3i>>mapCodec(i -> i.group(
            BlockPos.CODEC.fieldOf("corner").forGetter(java.util.Map.Entry::getKey),
            Vec3i.CODEC.fieldOf("size").forGetter(java.util.Map.Entry::getValue)).apply(i, java.util.Map::entry))
            .flatXmap(e -> e.getValue().getX() >= 1 && e.getValue().getY() >= 1 && e.getValue().getZ() >= 1
                    ? DataResult.success(new Zone(e.getKey(), e.getValue()))
                    : DataResult.error(() -> "a zone's size is at least 1 each way, not " + e.getValue()),
                    z -> DataResult.success(java.util.Map.entry(z.corner(), z.size())));
    MapCodec<OfEntity> ENTITY_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            UUIDUtil.CODEC.fieldOf("uuid").forGetter(OfEntity::uuid)).apply(i, OfEntity::new));

    /** The stored form, tagged by {@code type}. A zone with a size under 1 is refused, not thrown. */
    Codec<TargetId> CODEC = Codec.STRING.validate(t -> t.equals("block") || t.equals("zone") || t.equals("entity")
            ? DataResult.success(t) : DataResult.error(() -> "unknown target id type " + t)).dispatch("type", TargetId::type, t -> switch (t) {
        case "block" -> BLOCK_CODEC;
        case "zone" -> ZONE_CODEC;
        default -> ENTITY_CODEC;
    });

    /** The sent form: a type byte (0 block, 1 zone, 2 entity), then the fields. */
    StreamCodec<ByteBuf, TargetId> STREAM_CODEC = StreamCodec.of((b, id) -> {
        final FriendlyByteBuf buf = new FriendlyByteBuf(b);
        switch (id) {
            case AtBlock a -> {
                buf.writeByte(0);
                buf.writeLong(a.pos().asLong());
            }
            case Zone z -> {
                buf.writeByte(1);
                buf.writeLong(z.corner().asLong());
                buf.writeVarInt(z.size().getX());
                buf.writeVarInt(z.size().getY());
                buf.writeVarInt(z.size().getZ());
            }
            case OfEntity e -> {
                buf.writeByte(2);
                buf.writeUUID(e.uuid());
            }
        }
    }, b -> {
        final FriendlyByteBuf buf = new FriendlyByteBuf(b);
        final int type = buf.readByte();
        return switch (type) {
            case 0 -> new AtBlock(BlockPos.of(buf.readLong()));
            case 1 -> new Zone(BlockPos.of(buf.readLong()), new Vec3i(buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));
            case 2 -> new OfEntity(buf.readUUID());
            default -> throw new IllegalArgumentException("a target id of unknown type " + type);
        };
    });
}
