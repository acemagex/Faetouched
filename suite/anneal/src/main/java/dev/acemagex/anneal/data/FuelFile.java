package dev.acemagex.anneal.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * {@code data/<namespace>/anneal/fuel/<path>.json}: how steady a bloomery's flame burns on a fuel (docs/data-formats.md). Anything that burns is
 * a fuel without one, and burns as the furnace's own {@code drift} says. Generic over how items are read, as {@link WorkFile} is.
 *
 * @param fuel  the item, or the tag of items
 * @param drift how far the flame drifts up and down on it, at most, in degrees
 */
public record FuelFile<I>(ChargeFile.Ore<I> fuel, double drift) {

    public static <I> Codec<FuelFile<I>> codec(final Codec<I> items) {
        return Strict.object(RecordCodecBuilder.create(i -> i.group(
                ChargeFile.Ore.codec(items).fieldOf("fuel").forGetter(FuelFile::fuel),
                Strict.number(0, 5000).fieldOf("drift").forGetter(FuelFile::drift)
        ).apply(i, FuelFile::new)), "fuel", "drift");
    }
}
