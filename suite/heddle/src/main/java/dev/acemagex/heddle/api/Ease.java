package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * How a prop moves between two poses ({@link PropMove}): the share of the way covered at a share of the time.
 * <b>Not frozen:</b> a switch over it needs a default branch. Stored as its lower-case name, sent as its ordinal.
 *
 * <p>Since 0.10.0.
 */
public enum Ease implements StringRepresentable {
    LINEAR, OUT_CUBIC, IN_CUBIC, IN_OUT_CUBIC;

    /** The share of the way at {@code t} (clamped to 0 to 1). */
    public double apply(final double t) {
        final double x = t < 0 ? 0 : (t > 1 ? 1 : t);
        return switch (this) {
            case LINEAR -> x;
            case OUT_CUBIC -> 1 - Math.pow(1 - x, 3);
            case IN_CUBIC -> x * x * x;
            case IN_OUT_CUBIC -> x < 0.5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2;
        };
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static final Codec<Ease> CODEC = StringRepresentable.fromEnum(Ease::values);
    public static final StreamCodec<ByteBuf, Ease> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], Ease::ordinal);
}
