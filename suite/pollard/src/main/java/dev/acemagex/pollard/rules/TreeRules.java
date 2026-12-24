package dev.acemagex.pollard.rules;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.resources.ResourceLocation;

/**
 * Which trees a target file of the kind {@code pollard:tree} takes: at least this thick (the radius in pixels of the lowest
 * trunk block) and this tall (blocks of straight trunk), and of these species, any when none is named.
 */
public record TreeRules(int minRadius, int minHeight, Set<ResourceLocation> species) {

    /** The thickest trunk Dynamic Trees grows. */
    public static final int THICKEST = 24;
    /** The most blocks of straight trunk that are counted. */
    public static final int TALLEST = 64;

    private static final Set<String> KEYS = Set.of("min_radius", "min_height", "species");
    private static final Codec<TreeRules> CODEC = RecordCodecBuilder.create(i -> i.group(
            whole(THICKEST).optionalFieldOf("min_radius", 5).forGetter(TreeRules::minRadius),
            whole(TALLEST).optionalFieldOf("min_height", 3).forGetter(TreeRules::minHeight),
            ResourceLocation.CODEC.listOf().<Set<ResourceLocation>>xmap(Set::copyOf, List::copyOf).optionalFieldOf("species", Set.of()).forGetter(TreeRules::species)
    ).apply(i, TreeRules::new));

    /** A whole number from 1 to this. The game's own codec cuts a fraction off without a word. */
    private static Codec<Integer> whole(final int most) {
        return Codec.DOUBLE.comapFlatMap(n -> n == Math.rint(n) && n >= 1 && n <= most ? DataResult.success(n.intValue())
                : DataResult.error(() -> n + " is not a whole number from 1 to " + most), Integer::doubleValue);
    }

    public static DataResult<TreeRules> read(final JsonObject json) {
        for (final String key : json.keySet()) {
            if (!KEYS.contains(key)) return DataResult.error(() -> "unknown key \"" + key + "\" (this kind reads " + new TreeSet<>(KEYS) + ")");
        }
        return CODEC.parse(JsonOps.INSTANCE, json);
    }
}
