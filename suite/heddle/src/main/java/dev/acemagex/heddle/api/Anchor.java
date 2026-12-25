package dev.acemagex.heddle.api;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * A point props, drawings and effects attach to (api-sketch-0.9.md, section 3): on a block face, in a zone, or in an
 * entity's own frame. Read against its target (a zone point needs the zone's corner), placed in the world by
 * {@link Targets#position}. Stored with a type tag and a format number, so a record written now holds entities:
 * {@code { "type": "face", "format": 1, "pos": <long>, "face": "north", "u": 0.5, "v": 0.5 }},
 * {@code { "type": "zone", "format": 1, "offset": [x, y, z], "normal": "up" }},
 * {@code { "type": "entity", "format": 1, "uuid": <int array>, "part": -1, "local": [x, y, z], "normal": [x, y, z] }},
 * and since 0.11.0 a free point,
 * {@code { "type": "point", "format": 1, "dimension": "minecraft:overworld", "pos": [x, y, z], "normal"?: [x, y, z] }}.
 * A missing format reads as 1; a higher one is refused with its number.
 *
 * <p><b>Not frozen:</b> a line or edge anchor may come in a later release (0.10.0 added none: a ribbon is a list of
 * points), so a switch over it needs a default branch (skip it, log once). Since 0.9.0.
 */
public sealed interface Anchor {

    /** The format every anchor is written in. */
    int FORMAT = 1;

    /**
     * A point on a block face. {@code u} and {@code v} run as a texture on that face appears from outside, upright: u left
     * to right, v top to bottom, (0, 0) the top left; each from 0 to 1. See {@link #local()} for the six faces.
     */
    record Face(BlockPos pos, Direction face, float u, float v) implements Anchor {
        public Face {
            pos = Objects.requireNonNull(pos, "pos").immutable();
            Objects.requireNonNull(face, "face");
            if (!(u >= 0 && u <= 1 && v >= 0 && v <= 1)) throw new IllegalArgumentException("a face anchor's u and v are from 0 to 1, not " + u + ", " + v);
        }

        /**
         * The point in the block's own coordinates (0 to 1 each way): north {@code (1 - u, 1 - v, 0)}, south
         * {@code (u, 1 - v, 1)}, west {@code (0, 1 - v, u)}, east {@code (1, 1 - v, 1 - u)}, up {@code (u, 1, v)}, down
         * {@code (u, 0, 1 - v)}.
         */
        public Vec3 local() {
            return switch (face) {
                case NORTH -> new Vec3(1 - u, 1 - v, 0);
                case SOUTH -> new Vec3(u, 1 - v, 1);
                case WEST -> new Vec3(0, 1 - v, u);
                case EAST -> new Vec3(1, 1 - v, 1 - u);
                case UP -> new Vec3(u, 1, v);
                case DOWN -> new Vec3(u, 0, 1 - v);
            };
        }

        /** The point in the world. */
        public Vec3 world() {
            return local().add(pos.getX(), pos.getY(), pos.getZ());
        }
    }

    /** A point in a zone: an offset in blocks from the zone's minimum corner, and the way the surface there faces. */
    record ZonePoint(Vec3 offset, Direction normal) implements Anchor {
        public ZonePoint {
            Objects.requireNonNull(offset, "offset");
            Objects.requireNonNull(normal, "normal");
        }
    }

    /**
     * A point in an entity's own frame ({@link Targets#position}): {@code part} -1 for the entity itself, else the index of
     * one of its parts; {@code local} in blocks; {@code normal} a direction in the same frame.
     */
    record EntityPoint(UUID uuid, int part, Vec3 local, Vec3 normal) implements Anchor {
        public EntityPoint {
            Objects.requireNonNull(uuid, "uuid");
            if (part < -1) throw new IllegalArgumentException("an entity anchor's part is -1 (the entity) or a part's index, not " + part);
            Objects.requireNonNull(local, "local");
            Objects.requireNonNull(normal, "normal");
        }
    }

    /**
     * A free point (H-C1): a position in a dimension, not on a face, in a zone or on an entity, with an optional normal (a
     * unit vector; up when absent). Read without a target. Not in a pick volume (a {@code PickVolume} at a point is refused).
     * Since 0.11.0 (api-sketch-0.11.md, section 3).
     */
    record Point(ResourceKey<Level> dimension, Vec3 pos, Optional<Vec3> normal) implements Anchor {
        public Point {
            Objects.requireNonNull(dimension, "dimension");
            Objects.requireNonNull(pos, "pos");
            Objects.requireNonNull(normal, "normal");
            if (!(Double.isFinite(pos.x) && Double.isFinite(pos.y) && Double.isFinite(pos.z))) throw new IllegalArgumentException("a point's position is finite, not " + pos);
            if (normal.isPresent()) {
                final double len = normal.get().length();
                if (!(len > 1e-6 && Double.isFinite(len))) throw new IllegalArgumentException("a point's normal is a direction, not " + normal.get());
                normal = Optional.of(normal.get().scale(1 / len));
            }
        }

        /** A point with no normal (up). */
        public Point(final ResourceKey<Level> dimension, final Vec3 pos) {
            this(dimension, pos, Optional.empty());
        }

        /** The normal, up when none was given. */
        public Vec3 normalOrUp() {
            return normal.orElse(new Vec3(0, 1, 0));
        }
    }

    /** The type tag stored for each case. */
    default String type() {
        return switch (this) {
            case Face f -> "face";
            case ZonePoint z -> "zone";
            case EntityPoint e -> "entity";
            case Point p -> "point";
        };
    }

    Codec<Float> UNIT = Codec.FLOAT.validate(f -> f >= 0 && f <= 1 ? DataResult.success(f) : DataResult.error(() -> "expected 0 to 1, not " + f));

    MapCodec<Face> FACE_CODEC = versioned(RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.LONG.xmap(BlockPos::of, BlockPos::asLong).fieldOf("pos").forGetter(Face::pos),
            Direction.CODEC.fieldOf("face").forGetter(Face::face),
            UNIT.fieldOf("u").forGetter(Face::u),
            UNIT.fieldOf("v").forGetter(Face::v)).apply(i, Face::new)));
    MapCodec<ZonePoint> ZONE_CODEC = versioned(RecordCodecBuilder.mapCodec(i -> i.group(
            Vec3.CODEC.fieldOf("offset").forGetter(ZonePoint::offset),
            Direction.CODEC.fieldOf("normal").forGetter(ZonePoint::normal)).apply(i, ZonePoint::new)));
    MapCodec<EntityPoint> ENTITY_CODEC = versioned(RecordCodecBuilder.mapCodec(i -> i.group(
            UUIDUtil.CODEC.fieldOf("uuid").forGetter(EntityPoint::uuid),
            Codec.intRange(-1, Integer.MAX_VALUE).optionalFieldOf("part", -1).forGetter(EntityPoint::part),
            Vec3.CODEC.fieldOf("local").forGetter(EntityPoint::local),
            Vec3.CODEC.fieldOf("normal").forGetter(EntityPoint::normal)).apply(i, EntityPoint::new)));

    MapCodec<Point> POINT_CODEC = versioned(RecordCodecBuilder.mapCodec(i -> i.group(
            ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(Point::dimension),
            Vec3.CODEC.fieldOf("pos").forGetter(Point::pos),
            Vec3.CODEC.optionalFieldOf("normal").forGetter(Point::normal)).apply(i, Point::new)));

    /** The stored form, tagged by {@code type}, with its format number. 0.11.0 adds {@code "point"}. */
    Codec<Anchor> CODEC = FormCodecs.refusing(Codec.STRING.validate(t -> t.equals("face") || t.equals("zone") || t.equals("entity") || t.equals("point")
            ? DataResult.success(t) : DataResult.error(() -> "unknown anchor type " + t)).dispatch("type", Anchor::type, t -> switch (t) {
        case "face" -> FACE_CODEC;
        case "zone" -> ZONE_CODEC;
        case "point" -> POINT_CODEC;
        default -> ENTITY_CODEC;
    }));

    /** The sent form: a type byte (0 face, 1 zone, 2 entity, 3 point since 0.11.0), a format byte, then the fields. */
    StreamCodec<ByteBuf, Anchor> STREAM_CODEC = StreamCodec.of((b, a) -> {
        final FriendlyByteBuf buf = new FriendlyByteBuf(b);
        switch (a) {
            case Face f -> {
                buf.writeByte(0);
                buf.writeByte(FORMAT);
                buf.writeLong(f.pos().asLong());
                buf.writeByte(f.face().get3DDataValue());
                buf.writeFloat(f.u());
                buf.writeFloat(f.v());
            }
            case ZonePoint z -> {
                buf.writeByte(1);
                buf.writeByte(FORMAT);
                buf.writeVec3(z.offset());
                buf.writeByte(z.normal().get3DDataValue());
            }
            case EntityPoint e -> {
                buf.writeByte(2);
                buf.writeByte(FORMAT);
                buf.writeUUID(e.uuid());
                buf.writeVarInt(e.part() + 1);
                buf.writeVec3(e.local());
                buf.writeVec3(e.normal());
            }
            case Point p -> {
                buf.writeByte(3);
                buf.writeByte(FORMAT);
                buf.writeResourceKey(p.dimension());
                buf.writeVec3(p.pos());
                buf.writeBoolean(p.normal().isPresent());
                if (p.normal().isPresent()) buf.writeVec3(p.normal().get());
            }
        }
    }, b -> {
        final FriendlyByteBuf buf = new FriendlyByteBuf(b);
        final int type = buf.readByte();
        final int format = buf.readByte();
        if (format != FORMAT) throw new IllegalArgumentException("an anchor in format " + format + " (this Heddle reads " + FORMAT + ")");
        return switch (type) {
            case 0 -> new Face(BlockPos.of(buf.readLong()), Direction.from3DDataValue(buf.readByte()), buf.readFloat(), buf.readFloat());
            case 1 -> new ZonePoint(buf.readVec3(), Direction.from3DDataValue(buf.readByte()));
            case 2 -> new EntityPoint(buf.readUUID(), buf.readVarInt() - 1, buf.readVec3(), buf.readVec3());
            case 3 -> {
                final ResourceKey<Level> dim = buf.readResourceKey(Registries.DIMENSION);
                final Vec3 pos = buf.readVec3();
                yield new Point(dim, pos, buf.readBoolean() ? Optional.of(buf.readVec3()) : Optional.empty());
            }
            default -> throw new IllegalArgumentException("an anchor of unknown type " + type);
        };
    });

    /** Adds the format number to a variant's map: written as {@link #FORMAT}, read as 1 when missing, refused when higher. */
    private static <T> MapCodec<T> versioned(final MapCodec<T> inner) {
        // an optional field with a default leaves the default out when writing, so the format is read as an Optional and always written
        return Codec.mapPair(Codec.INT.optionalFieldOf("format"), inner).flatXmap(
                p -> p.getFirst().orElse(FORMAT) == FORMAT ? DataResult.success(p.getSecond())
                        : DataResult.error(() -> "an anchor in format " + p.getFirst().get() + " (this Heddle reads " + FORMAT + ")"),
                t -> DataResult.success(Pair.of(java.util.Optional.of(FORMAT), t)));
    }
}
