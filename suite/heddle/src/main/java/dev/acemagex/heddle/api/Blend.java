package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * How a drawing's colour meets the surface under it ({@link Drawing.Ribbon}, its {@link Drawing.Mark}s and
 * {@link Drawing.Decal}). <b>Not frozen:</b> more ways may join later; a switch over it needs a default branch. Stored as
 * its lower-case name, sent by its name's index here.
 *
 * <p>Since 0.19.0.
 */
public enum Blend implements StringRepresentable {

    /** The colour laid over the surface, as see-through as its alpha says. */
    TINT,

    /**
     * The surface's own pixels made darker, their texture and light kept: each channel of a pixel is multiplied by
     * {@code 1 - strength * (1 - colour)}, the colour the drawing's rgb and the strength its alpha ({@link #dark}). Drawn
     * as the game draws its block-breaking cracks, so a shader pack treats it as it treats those. On an entity,
     * where Iris is installed, it goes over every tint, whatever their layers. A player whose shader pack draws it wrongly
     * can have it drawn as {@link #TINT} ({@code drawing_darken} in {@code config/heddle-client.toml}).
     */
    DARKEN;

    /** A plain darkening for {@link #DARKEN}: black at this strength, 0 (no change) to 1 (black). */
    public static int dark(final float strength) {
        if (!(strength >= 0 && strength <= 1)) throw new IllegalArgumentException("a darkening's strength is 0 to 1, not " + strength);
        return Math.round(strength * 255) << 24;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static final Codec<Blend> CODEC = StringRepresentable.fromEnum(Blend::values);
    public static final StreamCodec<ByteBuf, Blend> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], Blend::ordinal);
}
