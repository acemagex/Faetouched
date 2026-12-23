package dev.acemagex.anneal.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.anneal.rules.Shaping;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code data/<namespace>/anneal/work/<path>.json}: one thing to forge (docs/data-formats.md). Generic over how items are
 * read, so the plain tests read names where the game reads items. The file's {@code finish} is the server's alone and is read
 * beside this ({@link Definitions}).
 *
 * @param metal  the metal file it is made of
 * @param blank  the item that becomes the piece when it is first laid on a station
 * @param look   the item whose model the piece is drawn with while it is worked
 * @param result what the last blow leaves
 * @param burntLeaves  what is left of a piece burnt away
 * @param brokenLeaves what is left of a piece that broke
 */
public record WorkFile<I>(ResourceLocation metal, I blank, I look, Portion<I> result, Shaping shaping, List<Portion<I>> burntLeaves,
        List<Portion<I>> brokenLeaves) {

    /** Some of an item. */
    public record Portion<I>(I item, int count) {
        static <I> Codec<Portion<I>> codec(final Codec<I> items) {
            return Strict.object(RecordCodecBuilder.create(i -> i.group(
                    items.fieldOf("item").forGetter(Portion::item),
                    Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(Portion::count)
            ).apply(i, Portion::new)), "item", "count");
        }
    }

    private record Loss<I>(int limit, int warn, List<Portion<I>> leaves) {
        static <I> Codec<Loss<I>> codec(final Codec<I> items, final int most) {
            return Strict.object(RecordCodecBuilder.<Loss<I>>create(i -> i.group(
                    Codec.intRange(1, most).fieldOf("limit").forGetter(Loss::limit),
                    Codec.intRange(1, most).fieldOf("warn").forGetter(Loss::warn),
                    Portion.codec(items).listOf(0, 9).optionalFieldOf("leaves", List.of()).forGetter(Loss::leaves)
            ).apply(i, Loss::new)), "limit", "warn", "leaves").validate(l -> l.warn() < l.limit() || l.limit() == 1
                    ? DataResult.success(l)
                    : DataResult.error(() -> "warn: " + l.warn() + " is not below the limit of " + l.limit() + ", so the danger would never be shown before it"));
        }

        Shaping.Limit rules() {
            return new Shaping.Limit(limit, warn);
        }
    }

    private static final Codec<Shaping.Forging> FORGING = Strict.object(RecordCodecBuilder.<Shaping.Forging>create(i -> i.group(
            Codec.intRange(1, 64).fieldOf("heats").forGetter(Shaping.Forging::heats),
            Strict.number(0, 1).fieldOf("per_heat").forGetter(Shaping.Forging::perHeat),
            Strict.number(0, 1).fieldOf("per_crack").forGetter(Shaping.Forging::perCrack),
            Strict.number(0, 1).fieldOf("burnt").forGetter(Shaping.Forging::burnt)
    ).apply(i, Shaping.Forging::new)), "heats", "per_heat", "per_crack", "burnt");

    public static <I> Codec<WorkFile<I>> codec(final Codec<I> items) {
        return Strict.object(RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("metal").forGetter(WorkFile::metal),
                items.fieldOf("blank").forGetter(WorkFile::blank),
                items.fieldOf("look").forGetter(WorkFile::look),
                Portion.codec(items).fieldOf("result").forGetter(WorkFile::result),
                Codec.intRange(1, 1000).fieldOf("blows").forGetter(w -> w.shaping().blows()),
                Strict.number(0, 2000).fieldOf("chill").forGetter(w -> w.shaping().chill()),
                Loss.codec(items, 72000).fieldOf("burn").forGetter(w -> new Loss<>(w.shaping().burn().most(), w.shaping().burn().warn(), w.burntLeaves())),
                Loss.codec(items, 1000).fieldOf("crack").forGetter(w -> new Loss<>(w.shaping().crack().most(), w.shaping().crack().warn(), w.brokenLeaves())),
                FORGING.fieldOf("forging").forGetter(w -> w.shaping().forging())
        ).apply(i, (metal, blank, look, result, blows, chill, burn, crack, forging) -> new WorkFile<>(metal, blank, look, result,
                new Shaping(blows, chill, burn.rules(), crack.rules(), forging), burn.leaves(), crack.leaves()))),
                "metal", "blank", "look", "result", "blows", "chill", "burn", "crack", "forging");
    }
}
