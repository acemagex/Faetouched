package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.AABB;

/**
 * A scene's reach for picking across a plot (Stint's contract, H5: "a zone-scoped reach"): while the player's eye is
 * inside {@code within} (a box in the world, a plot's grown by a margin), picks in the scene reach {@code blocks}
 * rather than the game's block interaction range. The server's {@link PickHandler#reach} must give the same figure for
 * the scene, since the server checks picks by what it says. Stored {@code { "blocks": 12, "within": [6 numbers] }}.
 *
 * <p>Since 0.10.0.
 */
public record Reach(float blocks, AABB within) {
    public static final float MAX = 64;

    public Reach {
        Objects.requireNonNull(within, "within");
        if (!(blocks >= 1 && blocks <= MAX)) throw new IllegalArgumentException("a reach is 1 to " + MAX + " blocks, not " + blocks);
    }

    public static final Codec<Reach> CODEC = FormCodecs.refusing(RecordCodecBuilder.create(i -> i.group(
            Codec.floatRange(1, MAX).fieldOf("blocks").forGetter(Reach::blocks),
            FormCodecs.AABB_CODEC.fieldOf("within").forGetter(Reach::within)).apply(i, Reach::new)));

    /** Sent as a float and the box as six doubles (a world box may be far from the origin). */
    public static final StreamCodec<ByteBuf, Reach> STREAM_CODEC = StreamCodec.of((b, r) -> {
        b.writeFloat(r.blocks());
        b.writeDouble(r.within().minX);
        b.writeDouble(r.within().minY);
        b.writeDouble(r.within().minZ);
        b.writeDouble(r.within().maxX);
        b.writeDouble(r.within().maxY);
        b.writeDouble(r.within().maxZ);
    }, b -> new Reach(b.readFloat(), new AABB(b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble())));
}
