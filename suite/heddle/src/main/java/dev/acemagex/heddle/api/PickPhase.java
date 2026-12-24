package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * Where in a stroke a pick report is. A {@link PickMode#CLICK} volume reports one {@code CLICK} and opens no stroke. A
 * {@link PickMode#HOLD} volume's stroke runs {@code PRESS}, any number of {@code SAMPLES}, then {@code RELEASE}; a stroke
 * that ends without a release ends with {@code CANCEL}: the client sends it for an aborted stroke (its volume or scene
 * gone, a screen opened, the level changed), and Heddle sends it to the handler itself for a stroke still open when its
 * player logs out, dies, changes dimension (the End's credits included) or presses again, or for one
 * whose own end it refuses (0.26.2). <b>Not frozen:</b> a switch over
 * it needs a default branch. Sent by its place in this list, so new phases are added at its end.
 *
 * <p>Since 0.10.0.
 */
public enum PickPhase implements StringRepresentable {
    PRESS, SAMPLES, RELEASE, CANCEL, CLICK;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Whether this phase opens, continues or ends a held stroke (every phase but {@code CLICK}). */
    public boolean inStroke() {
        return this != CLICK;
    }

    public static final Codec<PickPhase> CODEC = StringRepresentable.fromEnum(PickPhase::values);
    public static final StreamCodec<ByteBuf, PickPhase> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[i], PickPhase::ordinal);
}
