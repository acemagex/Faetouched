package dev.acemagex.lode.data;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.lode.gen.OreParams;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * One {@code lode:vein} file, one ore (sketch section 2). Generic over how biomes, hosts and vein blocks are read, so
 * the plain tests read the numbers with strings where the game reads holder sets and blocks.
 *
 * @param <B> the biomes ({@code HolderSet<Biome>} in the game)
 * @param <H> a host line's rock ({@code HolderSet<Block>})
 * @param <V> a host line's vein block ({@code Block})
 */
public record VeinFile<B, H, V>(int chance, int count, Size size, Height height, B biomes, List<HostLine<H, V>> hosts,
                                int spacing, int cover, String shape, int tries) {

    /** The keys a file may hold; any other is refused. */
    public static final Set<String> KEYS = Set.of("chance", "count", "size", "height", "biomes", "hosts", "spacing",
            "cover", "shape", "tries");

    /** One host line: the rock the vein may replace, and the block it puts there. */
    public record HostLine<H, V>(H host, V vein) {
        static <H, V> Codec<HostLine<H, V>> codec(final Codec<H> hosts, final Codec<V> veins) {
            return strict(RecordCodecBuilder.create(i -> i.group(
                    hosts.fieldOf("host").forGetter(HostLine::host),
                    veins.fieldOf("vein").forGetter(HostLine::vein)
            ).apply(i, HostLine::new)), Set.of("host", "vein"));
        }
    }

    /** Blocks in one vein: least, usual (the triangle's peak) and most. */
    public record Size(int min, int typical, int max) {
        static final Codec<Size> CODEC = strict(RecordCodecBuilder.<Size>create(i -> i.group(
                Codec.intRange(OreParams.FLOOR, OreParams.CEILING).fieldOf("min").forGetter(Size::min),
                Codec.intRange(OreParams.FLOOR, OreParams.CEILING).fieldOf("typical").forGetter(Size::typical),
                Codec.intRange(OreParams.FLOOR, OreParams.CEILING).fieldOf("max").forGetter(Size::max)
        ).apply(i, Size::new)), Set.of("min", "typical", "max")).validate(s -> s.min() <= s.typical() && s.typical() <= s.max()
                ? DataResult.success(s)
                : DataResult.error(() -> "size: need min <= typical <= max, got " + s.min() + ", " + s.typical() + ", " + s.max()));
    }

    /** The y range a vein's first block is drawn from, and its shape ({@code uniform} or {@code triangle}). */
    public record Height(int min, int max, String shape) {
        static final Codec<Height> CODEC = strict(RecordCodecBuilder.<Height>create(i -> i.group(
                Codec.intRange(-2048, 2047).fieldOf("min").forGetter(Height::min),
                Codec.intRange(-2048, 2047).fieldOf("max").forGetter(Height::max),
                oneOf("height shape", "uniform", "triangle").optionalFieldOf("shape", "uniform").forGetter(Height::shape)
        ).apply(i, Height::new)), Set.of("min", "max", "shape")).validate(h -> h.min() <= h.max()
                ? DataResult.success(h)
                : DataResult.error(() -> "height: need min <= max, got " + h.min() + ", " + h.max()));
    }

    /** The file's codec, refusing unknown keys and values out of range (sketch section 2). */
    public static <B, H, V> Codec<VeinFile<B, H, V>> codec(final Codec<B> biomes, final Codec<H> hosts, final Codec<V> veins) {
        final Codec<HostLine<H, V>> line = HostLine.codec(hosts, veins);
        return strict(RecordCodecBuilder.<VeinFile<B, H, V>>create(i -> i.group(
                Codec.intRange(1, 1000).fieldOf("chance").forGetter(VeinFile::chance),
                Codec.intRange(1, 8).optionalFieldOf("count", 1).forGetter(VeinFile::count),
                Size.CODEC.fieldOf("size").forGetter(VeinFile::size),
                Height.CODEC.fieldOf("height").forGetter(VeinFile::height),
                biomes.fieldOf("biomes").forGetter(VeinFile::biomes),
                Codec.list(line, 1, 16).fieldOf("hosts").forGetter(VeinFile::hosts),
                Codec.intRange(2, 8).optionalFieldOf("spacing", 2).forGetter(VeinFile::spacing),
                Codec.intRange(0, 4).optionalFieldOf("cover", 1).forGetter(VeinFile::cover),
                oneOf("shape", "round", "stringy").optionalFieldOf("shape", "round").forGetter(VeinFile::shape),
                Codec.intRange(1, 64).optionalFieldOf("tries", 20).forGetter(VeinFile::tries)
        ).apply(i, VeinFile::new)), KEYS);
    }

    /** The numbers the planner reads. */
    public OreParams params() {
        return new OreParams(chance, count, size.min(), size.typical(), size.max(), height.min(), height.max(),
                "triangle".equals(height.shape()), spacing, cover, "stringy".equals(shape), tries, spacing);
    }

    static Codec<String> oneOf(final String what, final String... values) {
        final List<String> allowed = List.of(values);
        return Codec.STRING.validate(s -> allowed.contains(s)
                ? DataResult.success(s)
                : DataResult.error(() -> what + ": \"" + s + "\" is not one of " + allowed));
    }

    /** A codec that refuses a map holding a key outside {@code keys}, then reads it with {@code inner}. */
    static <T> Codec<T> strict(final Codec<T> inner, final Set<String> keys) {
        return new Codec<>() {
            @Override
            public <O> DataResult<Pair<T, O>> decode(final DynamicOps<O> ops, final O input) {
                final DataResult<MapLike<O>> map = ops.getMap(input);
                if (map.result().isPresent()) {
                    final List<String> unknown = new ArrayList<>();
                    map.result().get().entries().forEach(e -> {
                        final String k = ops.getStringValue(e.getFirst()).result().orElse(String.valueOf(e.getFirst()));
                        if (!keys.contains(k)) {
                            unknown.add(k);
                        }
                    });
                    if (!unknown.isEmpty()) {
                        return DataResult.error(() -> "unknown key(s) " + unknown + "; allowed: " + keys.stream().sorted().toList());
                    }
                }
                return inner.decode(ops, input);
            }

            @Override
            public <O> DataResult<O> encode(final T value, final DynamicOps<O> ops, final O prefix) {
                return inner.encode(value, ops, prefix);
            }
        };
    }
}
