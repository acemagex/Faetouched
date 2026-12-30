package dev.acemagex.cantrip.staff;

import dev.acemagex.cantrip.data.Definitions;
import dev.acemagex.cantrip.data.Defs;
import dev.acemagex.cantrip.engine.Curios;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.WornSlot;
import dev.acemagex.heddle.api.WornStack;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Which items are curios of Cantrip's, and what each belongs to ({@code cantrip:curios}, sent as {@link PartsValue} is): for
 * their tooltips, and for the spellbook's page of what its reader wears.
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

    /** What someone wears of each effect, whole or not, as {@link Curios#worn} tells it on the server. */
    public List<Curios.Worn> worn(final LivingEntity who) {
        final List<Part> on = new ArrayList<>();
        for (final WornStack w : HeddleApi.worn().of(who)) if (w.slot().group().equals(WornSlot.CURIOS)) on.addAll(of(w.stack()));
        return worn(on);
    }

    /** These parts joined by their effects, each once however often worn, in the order of their IDs. */
    static List<Curios.Worn> worn(final List<Part> on) {
        return on.stream().map(Part::effect).distinct().sorted().map(e -> new Curios.Worn(e, half(on, e, true), half(on, e, false))).toList();
    }

    private static List<ResourceLocation> half(final List<Part> on, final ResourceLocation effect, final boolean source) {
        return on.stream().filter(p -> p.source() == source && p.effect().equals(effect)).map(Part::id).distinct().sorted().toList();
    }

    public static final StreamCodec<ByteBuf, CurioParts> STREAM_CODEC = Part.CODEC.apply(ByteBufCodecs.list()).map(CurioParts::new, CurioParts::parts);
}
