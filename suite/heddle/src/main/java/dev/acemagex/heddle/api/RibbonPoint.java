package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.network.codec.StreamCodec;

/**
 * One point of a ribbon ({@link Drawing.Ribbon}): an anchor, whose surface (a face, a zone point's normal, an entity
 * point's normal) the ribbon lies on there. A record, so a width or colour per point can join with a default.
 * Stored as its anchor's own form.
 *
 * <p>Since 0.10.0.
 */
public record RibbonPoint(Anchor at) {
    public RibbonPoint {
        Objects.requireNonNull(at, "at");
    }

    public static final Codec<RibbonPoint> CODEC = Anchor.CODEC.xmap(RibbonPoint::new, RibbonPoint::at);
    public static final StreamCodec<ByteBuf, RibbonPoint> STREAM_CODEC = Anchor.STREAM_CODEC.map(RibbonPoint::new, RibbonPoint::at);
}
