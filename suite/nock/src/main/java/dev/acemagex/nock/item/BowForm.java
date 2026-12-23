package dev.acemagex.nock.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.nock.rules.Bow;
import dev.acemagex.nock.rules.Limbs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** How the {@code nock:bow} component is stored and sent: {@code { "limbs": [8 numbers], "notch"?: 0, "strokes"?: 0 }}. */
public final class BowForm {

    private static final Codec<Limbs> LIMBS = Codec.DOUBLE.listOf().comapFlatMap(l -> {
        try {
            return DataResult.success(new Limbs(l));
        } catch (final IllegalArgumentException e) {
            return DataResult.error(e::getMessage);
        }
    }, Limbs::stiffness);

    public static final Codec<Bow> CODEC = RecordCodecBuilder.create(i -> i.group(
            LIMBS.fieldOf("limbs").forGetter(Bow::limbs),
            Codec.intRange(0, 64).optionalFieldOf("notch", 0).forGetter(Bow::notch),
            Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("strokes", 0).forGetter(Bow::strokes)).apply(i, Bow::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, Bow> STREAM_CODEC = StreamCodec.of((buf, b) -> {
        for (final double s : b.limbs().stiffness()) buf.writeDouble(s);
        buf.writeVarInt(b.notch());
        buf.writeVarInt(b.strokes());
    }, buf -> {
        final List<Double> limbs = new ArrayList<>(Limbs.PARTS);
        for (int i = 0; i < Limbs.PARTS; i++) limbs.add(buf.readDouble());
        return new Bow(new Limbs(limbs), buf.readVarInt(), buf.readVarInt());
    });

    private BowForm() {
    }
}
