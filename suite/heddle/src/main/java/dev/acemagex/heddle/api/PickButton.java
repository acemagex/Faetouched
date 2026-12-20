package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * Which of the game's two buttons a pick takes: the attack key or the use key. <b>Frozen.</b>
 *
 * <p>Since 0.10.0.
 */
public enum PickButton implements StringRepresentable {
    ATTACK, USE;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static final Codec<PickButton> CODEC = StringRepresentable.fromEnum(PickButton::values);
    public static final StreamCodec<ByteBuf, PickButton> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], PickButton::ordinal);
}
