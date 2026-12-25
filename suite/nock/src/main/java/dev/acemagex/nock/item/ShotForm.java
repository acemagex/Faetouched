package dev.acemagex.nock.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.nock.rules.Shot;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** How the {@code nock:shot} component is stored and sent: {@code { "weight": 1.05, "trueness": 0.8 }}. */
public final class ShotForm {

    private record Raw(double weight, double trueness) { }

    private static final Codec<Raw> RAW = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.fieldOf("weight").forGetter(Raw::weight),
            Codec.DOUBLE.fieldOf("trueness").forGetter(Raw::trueness)).apply(i, Raw::new));

    public static final Codec<Shot> CODEC = RAW.comapFlatMap(r -> {
        try {
            return DataResult.success(new Shot(r.weight(), r.trueness()));
        } catch (final IllegalArgumentException e) {
            return DataResult.error(e::getMessage);
        }
    }, s -> new Raw(s.weight(), s.trueness()));

    public static final StreamCodec<RegistryFriendlyByteBuf, Shot> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.DOUBLE, Shot::weight, ByteBufCodecs.DOUBLE, Shot::trueness, Shot::new);

    private ShotForm() {
    }
}
