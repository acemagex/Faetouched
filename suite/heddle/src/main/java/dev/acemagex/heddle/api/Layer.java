package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * A drawing's depth slot (H6): how far above its surface it is drawn, so layers on one face never fight for depth.
 * Heddle's cue sits at 0.002; each layer 0.002 above the one before (the drawing trial's spacing, seen with shaders off
 * and on, close up). Each layer's lift is a field, not its place in the list. <b>Not frozen:</b> later layers may
 * join; a switch over it needs a default branch. Stored as its lower-case name, sent by its name's index here.
 *
 * <p>Since 0.10.0.
 */
public enum Layer implements StringRepresentable {
    DECAL(0.004), RIBBON(0.006), MARK(0.008), METER(0.010), FILL(0.012);

    private final double lift;

    Layer(final double lift) {
        this.lift = lift;
    }

    /** Blocks above the surface. */
    public double lift() {
        return lift;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static final Codec<Layer> CODEC = StringRepresentable.fromEnum(Layer::values);
    public static final StreamCodec<ByteBuf, Layer> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], Layer::ordinal);
}
