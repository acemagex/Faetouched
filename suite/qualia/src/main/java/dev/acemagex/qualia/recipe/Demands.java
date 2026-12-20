package dev.acemagex.qualia.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * An ingredient's requirements, every one of which must hold (0.8.0). Also the value of the {@code qualia:demand}
 * marker, the temporary component on the example stacks a recipe viewer shows: never saved (the component type has no
 * persistent codec), read only by Qualia's tooltip.
 */
public record Demands(List<Demand> list) {

    public Demands {
        if (list.isEmpty()) throw new IllegalArgumentException("an ingredient needs at least one requirement");
        list = List.copyOf(list);
    }

    /** One requirement or a list of them. */
    public static final Codec<Demands> CODEC = Codec.either(Demand.CODEC.listOf(), Demand.CODEC).flatXmap(
            e -> e.map(l -> l.isEmpty() ? DataResult.error(() -> "\"require\" needs at least one requirement") : DataResult.success(new Demands(l)),
                    d -> DataResult.success(new Demands(List.of(d)))),
            d -> DataResult.success(com.mojang.datafixers.util.Either.left(d.list())));

    public static final StreamCodec<ByteBuf, Demands> STREAM_CODEC = Demand.STREAM_CODEC.apply(ByteBufCodecs.list()).map(Demands::new, Demands::list);
}
