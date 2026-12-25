package dev.acemagex.anneal.data;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.anneal.rules.Shaping;
import dev.acemagex.anneal.rules.Smelt;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code data/<namespace>/anneal/charge/<path>.json}: an ore a bloomery smelts, and what comes of it (docs/data-formats.md). Generic
 * over how items are read, as {@link WorkFile} is.
 *
 * @param ore    the item, or the tag of items, a layer is laid of
 * @param count  how many of them make a layer
 * @param metal  the metal file whose colours the flame shows
 * @param forms  the ticks in the right colour a layer needs
 * @param burn   how long its metal bears burning
 * @param leaves what is left of a layer burnt away
 * @param result what a layer gives: a hot piece where it is the blank of a work
 */
public record ChargeFile<I>(Ore<I> ore, int count, ResourceLocation metal, int forms, Shaping.Limit burn, List<WorkFile.Portion<I>> leaves, WorkFile.Portion<I> result) {

    /** An item's ID, or a tag of items' written with a {@code #} before it. */
    public record Ore<I>(Either<ResourceLocation, I> is) {
        private static final Codec<ResourceLocation> TAG = Codec.STRING.comapFlatMap(s -> {
            final ResourceLocation id = s.startsWith("#") && s.contains(":") ? ResourceLocation.tryParse(s.substring(1)) : null;
            return id == null ? DataResult.error(() -> "\"" + s + "\" is no tag of items (write \"#namespace:path\")") : DataResult.success(id);
        }, id -> "#" + id);

        static <I> Codec<Ore<I>> codec(final Codec<I> items) {
            return Codec.either(TAG, items).xmap(Ore::new, Ore::is);
        }

        @Override
        public String toString() {
            return is.map(tag -> "#" + tag, String::valueOf);
        }
    }

    /** What it needs of the flame; its metal has been found smeltable as it was read ({@link Definitions#read}). */
    public Smelt smelt(final Metal of) {
        return Smelt.of(of, forms, burn);
    }

    public static <I> Codec<ChargeFile<I>> codec(final Codec<I> items) {
        return Strict.object(RecordCodecBuilder.create(i -> i.group(
                Ore.codec(items).fieldOf("ore").forGetter(ChargeFile::ore),
                Strict.whole(1, 64).optionalFieldOf("count", 1).forGetter(ChargeFile::count),
                ResourceLocation.CODEC.fieldOf("metal").forGetter(ChargeFile::metal),
                Strict.whole(1, 72000).fieldOf("forms").forGetter(ChargeFile::forms),
                WorkFile.Loss.codec(items, 72000).fieldOf("burn").forGetter(c -> new WorkFile.Loss<>(c.burn().most(), c.burn().warn(), c.leaves())),
                WorkFile.Portion.codec(items).fieldOf("result").forGetter(ChargeFile::result)
        ).apply(i, (ore, count, metal, forms, burn, result) -> new ChargeFile<>(ore, count, metal, forms, burn.rules(), burn.leaves(), result))),
                "ore", "count", "metal", "forms", "burn", "result");
    }
}
