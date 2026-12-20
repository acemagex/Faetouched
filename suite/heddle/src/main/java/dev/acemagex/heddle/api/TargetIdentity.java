package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * A target's identity, fixed when it is first found (api-sketch-0.9.md, section 3): its kind, its dimension, and the
 * id that tells it from others of its kind. Stored as {@code { "kind", "dimension"?, "id" }}. An entity's identity has
 * no dimension (a UUID is unique across dimensions, and an entity target that changes dimension keeps one identity); a
 * block's or a zone's always has one.
 *
 * <p>Since 0.9.0.
 */
public record TargetIdentity(ResourceLocation kind, Optional<ResourceKey<Level>> dimension, TargetId id) {

    public TargetIdentity {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(id, "id");
        final String why = problem(dimension, id);
        if (why != null) throw new IllegalArgumentException(why);
    }

    /** A block's or a zone's identity, in this dimension. */
    public static TargetIdentity of(final ResourceLocation kind, final ResourceKey<Level> dimension, final TargetId id) {
        return new TargetIdentity(kind, Optional.of(Objects.requireNonNull(dimension, "dimension")), id);
    }

    /** An entity's identity. */
    public static TargetIdentity ofEntity(final ResourceLocation kind, final java.util.UUID uuid) {
        return new TargetIdentity(kind, Optional.empty(), new TargetId.OfEntity(uuid));
    }

    /** The kind named by {@link #point}: never a registered target kind ({@code Targets} finds nothing for it). Since 0.11.0. */
    public static final ResourceLocation POINT_KIND = ResourceLocation.fromNamespaceAndPath("heddle", "point");

    /**
     * The identity an effect at a free point is sent under (0.11.0): kind {@link #POINT_KIND}, the point's dimension, the
     * block holding the point. A free point has no target; this only lets an {@code EffectCall} carry one.
     */
    public static TargetIdentity point(final Anchor.Point point) {
        Objects.requireNonNull(point, "point");
        return of(POINT_KIND, point.dimension(), new TargetId.AtBlock(net.minecraft.core.BlockPos.containing(point.pos())));
    }

    private static String problem(final Optional<ResourceKey<Level>> dimension, final TargetId id) {
        if (id instanceof TargetId.OfEntity && dimension.isPresent()) return "an entity's target identity has no dimension";
        if (!(id instanceof TargetId.OfEntity) && dimension.isEmpty()) return "a block's or a zone's target identity needs a dimension";
        return null;
    }

    /**
     * A string key, stable across saves: {@code <kind>|<dimension or ->|b:<x>,<y>,<z>}, {@code ...|z:<x>,<y>,<z>+<sx>,<sy>,<sz>}
     * or {@code ...|e:<uuid>}. For an activity's key and for logs.
     */
    public String asKey() {
        final String where = switch (id) {
            case TargetId.AtBlock b -> "b:" + b.pos().getX() + "," + b.pos().getY() + "," + b.pos().getZ();
            case TargetId.Zone z -> "z:" + z.corner().getX() + "," + z.corner().getY() + "," + z.corner().getZ() + "+" + z.size().getX() + ","
                    + z.size().getY() + "," + z.size().getZ();
            case TargetId.OfEntity e -> "e:" + e.uuid();
        };
        return kind + "|" + dimension.map(d -> d.location().toString()).orElse("-") + "|" + where;
    }

    /** The stored form. An entity id with a dimension, or a block or zone id without one, is refused. */
    public static final Codec<TargetIdentity> CODEC = RecordCodecBuilder.<Raw>create(i -> i.group(
            ResourceLocation.CODEC.fieldOf("kind").forGetter(Raw::kind),
            ResourceKey.codec(Registries.DIMENSION).optionalFieldOf("dimension").forGetter(Raw::dimension),
            TargetId.CODEC.fieldOf("id").forGetter(Raw::id)).apply(i, Raw::new))
            .flatXmap(TargetIdentity::checked, t -> DataResult.success(new Raw(t.kind(), t.dimension(), t.id())));

    /** The sent form: the kind, a flag and the dimension, then the id. */
    public static final StreamCodec<ByteBuf, TargetIdentity> STREAM_CODEC = StreamCodec.of((b, t) -> {
        final FriendlyByteBuf buf = new FriendlyByteBuf(b);
        buf.writeResourceLocation(t.kind());
        buf.writeBoolean(t.dimension().isPresent());
        t.dimension().ifPresent(d -> buf.writeResourceLocation(d.location()));
        TargetId.STREAM_CODEC.encode(b, t.id());
    }, b -> {
        final FriendlyByteBuf buf = new FriendlyByteBuf(b);
        final ResourceLocation kind = buf.readResourceLocation();
        final Optional<ResourceKey<Level>> dim = buf.readBoolean() ? Optional.of(ResourceKey.create(Registries.DIMENSION, buf.readResourceLocation())) : Optional.empty();
        return new TargetIdentity(kind, dim, TargetId.STREAM_CODEC.decode(b));
    });

    private static DataResult<TargetIdentity> checked(final Raw r) {
        final String why = problem(r.dimension(), r.id());
        return why != null ? DataResult.error(() -> why) : DataResult.success(new TargetIdentity(r.kind(), r.dimension(), r.id()));
    }

    /** The three fields before the check, so a bad file is refused rather than thrown. */
    private record Raw(ResourceLocation kind, Optional<ResourceKey<Level>> dimension, TargetId id) { }
}
