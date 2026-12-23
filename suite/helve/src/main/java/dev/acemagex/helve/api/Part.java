package dev.acemagex.helve.api;

import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One thing on a surface that a player looks at and works.
 *
 * @param key   its name on the surface: lower-case letters, digits and underscores, at most {@value #MAX_KEY}
 * @param box   what the crosshair must meet, measured from the surface's origin along the world's axes
 * @param model what Helve draws there; empty when the owner draws it, or nothing is there
 * @param pose  how the model stands, its offset measured from the surface's origin; the ghost of a held item stands the same way
 * @param alpha how solid the model is, 0 to 1
 */
public record Part(String key, AABB box, Optional<PropModel> model, PropPose pose, float alpha) {

    public static final int MAX_KEY = 32;
    /** Blocks from the surface's origin that a part reaches at most. */
    public static final double MAX_REACH = 16;

    public static final StreamCodec<RegistryFriendlyByteBuf, Part> STREAM_CODEC = StreamCodec.of((b, p) -> {
        b.writeUtf(p.key(), MAX_KEY);
        for (final double d : new double[] {p.box().minX, p.box().minY, p.box().minZ, p.box().maxX, p.box().maxY, p.box().maxZ}) b.writeDouble(d);
        b.writeBoolean(p.model().isPresent());
        p.model().ifPresent(m -> PropModel.STREAM_CODEC.encode(b, m));
        PropPose.STREAM_CODEC.encode(b, p.pose());
        b.writeFloat(p.alpha());
    }, b -> {
        final String key = b.readUtf(MAX_KEY);
        final AABB box = new AABB(b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble());
        final Optional<PropModel> model = b.readBoolean() ? Optional.of(PropModel.STREAM_CODEC.decode(b)) : Optional.empty();
        return new Part(key, box, model, PropPose.STREAM_CODEC.decode(b), b.readFloat());
    });

    public Part {
        if (!isKey(key)) throw new IllegalArgumentException("a part's key is 1 to " + MAX_KEY + " lower-case letters, digits or underscores, not " + key);
        Objects.requireNonNull(box, "box");
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(pose, "pose");
        for (final double d : new double[] {box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, pose.offset().length()}) {
            if (!(Math.abs(d) <= MAX_REACH)) throw new IllegalArgumentException("a part reaches at most " + MAX_REACH + " blocks from its surface's origin: " + key + ", " + box + ", " + pose.offset());
        }
        if (!(alpha >= 0 && alpha <= 1)) throw new IllegalArgumentException("a part's alpha is 0 to 1, not " + alpha);
    }

    static boolean isKey(final String key) {
        return key != null && !key.isEmpty() && key.length() <= MAX_KEY && key.chars().allMatch(c -> c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_');
    }

    /** A part with its box around a point and nothing drawn there. */
    public static Part at(final String key, final Vec3 centre, final double wide, final double high) {
        return new Part(key, AABB.ofSize(centre, wide, high, wide), Optional.empty(), new PropPose(centre, new org.joml.Vector3f(), 1, Vec3.ZERO), 1);
    }

    public Part posed(final PropPose p) {
        return new Part(key, box, model, p, alpha);
    }

    public Part showing(final PropModel m) {
        return new Part(key, box, Optional.of(m), pose, alpha);
    }

    /** Nothing drawn: the place is empty, or the owner draws it. */
    public Part bare() {
        return new Part(key, box, Optional.empty(), pose, alpha);
    }

    public Part withAlpha(final float a) {
        return new Part(key, box, model, pose, a);
    }
}
