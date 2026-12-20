package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * How a pick volume takes its button (interface point 3): {@code CLICK} reports one press; {@code HOLD} reports the
 * press, samples while the button is held, and the release. <b>Not frozen:</b> a switch over it needs a default branch.
 *
 * <p>Since 0.10.0.
 */
public enum PickMode implements StringRepresentable {
    CLICK, HOLD;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static final Codec<PickMode> CODEC = StringRepresentable.fromEnum(PickMode::values);
    public static final StreamCodec<ByteBuf, PickMode> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], PickMode::ordinal);
}
