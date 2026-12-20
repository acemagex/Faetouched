package dev.acemagex.cantrip.staff;

import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.Defs;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Which items are curios of Cantrip's, and what each belongs to ({@code cantrip:curios}, sent as {@link PartsValue} is): for
 * their tooltips.
 */
public record CurioParts(List<Part> parts) {

    /** One curio file. {@code source}: it starts the effect; else it adds to it. */
    public record Part(ResourceLocation id, boolean source, Defs.Things items, ResourceLocation effect) {
        static final StreamCodec<ByteBuf, Part> CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, Part::id, ByteBufCodecs.BOOL, Part::source, Wire.THINGS, Part::items,
                ResourceLocation.STREAM_CODEC, Part::effect, Part::new);
    }

    public static final CurioParts EMPTY = new CurioParts(List.of());

    public CurioParts {
        parts = List.copyOf(parts);
    }

    public static CurioParts of(final Definitions d) {
        final List<Part> out = new ArrayList<>();
        d.curioSources().values().forEach(s -> out.add(new Part(s.id(), true, s.items(), s.effect())));
        d.curioResults().values().forEach(r -> out.add(new Part(r.id(), false, r.items(), r.effect())));
        return new CurioParts(out);
    }

    /** The files a stack is named in: what starts something first. */
    public List<Part> of(final ItemStack stack) {
        return parts.stream().filter(p -> WornCurios.names(p.items(), stack)).toList();
    }

    public static final StreamCodec<ByteBuf, CurioParts> STREAM_CODEC = Part.CODEC.apply(ByteBufCodecs.list()).map(CurioParts::new, CurioParts::parts);
}
