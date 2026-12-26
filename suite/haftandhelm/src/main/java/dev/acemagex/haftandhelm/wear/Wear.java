package dev.acemagex.haftandhelm.wear;

import com.mojang.serialization.Codec;
import dev.acemagex.haftandhelm.data.Part;
import dev.acemagex.haftandhelm.data.Tool;
import io.netty.buffer.ByteBuf;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The {@code haftandhelm:wear} component: how worn each part of a tool is, by the place it has on the tool. A tool without it
 * is new, and so is a part it does not name. A place its tool file no longer has is kept, so a file put back finds its wear again.
 */
public record Wear(Map<String, PartWear> parts) {

    public static final Wear NONE = new Wear(Map.of());

    /** The most places a stack keeps, and the longest name of one: what is sent holds no more, so what is saved does not either. */
    private static final int MOST_PLACES = 64;
    private static final int LONGEST_NAME = 64;

    /** What cannot be read reads as new, so odd data never costs the tool itself. */
    public static final Codec<Wear> CODEC = Codec.unboundedMap(Codec.STRING, PartWear.CODEC).xmap(Wear::new, Wear::parts).orElse(NONE);

    public static final StreamCodec<ByteBuf, Wear> STREAM_CODEC = ByteBufCodecs
            .<ByteBuf, String, PartWear, Map<String, PartWear>>map(n -> new TreeMap<>(), ByteBufCodecs.stringUtf8(LONGEST_NAME), PartWear.STREAM_CODEC, MOST_PLACES)
            .map(Wear::new, Wear::parts);

    public Wear {
        final Map<String, PartWear> kept = new TreeMap<>();
        new TreeMap<>(parts).forEach((place, own) -> {
            if (place.length() <= LONGEST_NAME && kept.size() < MOST_PLACES && !own.equals(PartWear.NONE)) kept.put(place, own);
        });
        parts = Collections.unmodifiableMap(kept);
    }

    public PartWear part(final String place) {
        return parts.getOrDefault(place, PartWear.NONE);
    }

    public Wear with(final String place, final PartWear wear) {
        final Map<String, PartWear> next = new TreeMap<>(parts);
        next.put(place, wear);
        return new Wear(next);
    }

    /** This with the part there as new. */
    public Wear without(final String place) {
        return with(place, PartWear.NONE);
    }

    /**
     * This and more wear, each part held between new and the most its kind takes.
     *
     * @param amounts by place; a place the tool lacks, and an amount that is no number, change nothing
     */
    public Wear plus(final Tool tool, final Map<String, Double> amounts) {
        Wear out = this;
        for (final Map.Entry<String, Double> e : amounts.entrySet()) {
            final Part part = tool.parts().get(e.getKey());
            if (part == null || e.getValue() == 0 || Double.isNaN(e.getValue())) continue;
            final PartWear own = out.part(e.getKey());
            out = out.with(e.getKey(), own.wornTo(Math.clamp(own.wear() + e.getValue(), 0, own.of(part.most()))));
        }
        return out;
    }

    /** Which of its states the part at that place is in: the last one begun. */
    public int index(final Tool tool, final String place) {
        return part(place).index(tool.parts().get(place));
    }

    public Part.State state(final Tool tool, final String place) {
        return tool.parts().get(place).states().get(index(tool, place));
    }

    /** How many of that mark all its parts bear. */
    public int marks(final String mark) {
        return parts.values().stream().mapToInt(p -> p.marks().getOrDefault(mark, 0)).sum();
    }
}
