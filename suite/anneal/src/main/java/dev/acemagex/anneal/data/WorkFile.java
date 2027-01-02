package dev.acemagex.anneal.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.anneal.rules.Shaping;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code data/<namespace>/anneal/work/<path>.json}: one thing to forge (docs/data-formats.md). Generic over how items are
 * read, so the plain tests read names where the game reads items. The file's {@code finish} is the server's alone and is read
 * beside this ({@link Definitions}).
 *
 * @param metal  the metal file it is made of
 * @param blank  the item that becomes the piece when it is first laid on a station
 * @param look   the item whose model the piece is drawn with while it is worked, from its first good blow on where several works share its blank
 * @param result what it becomes: at the last blow, or for a work that is quenched as it is lifted from tempering. Where the last blow makes the
 *               blank of another work, the piece goes on with that one, still hot ({@link Definitions#next})
 * @param burntLeaves  what is left of a piece burnt away
 * @param brokenLeaves what is left of a piece that broke
 * @param plate  for a sheet worked mark by mark over a stake
 * @param pattern the item that picks this work at the anvil, where several share its blank ({@link Definitions#chosen})
 */
public record WorkFile<I>(ResourceLocation metal, I blank, I look, Portion<I> result, Shaping shaping, List<Portion<I>> burntLeaves,
        List<Portion<I>> brokenLeaves, Optional<Plate> plate, Optional<I> pattern) {

    /** A bar's work. */
    public WorkFile(final ResourceLocation metal, final I blank, final I look, final Portion<I> result, final Shaping shaping, final List<Portion<I>> burntLeaves,
            final List<Portion<I>> brokenLeaves) {
        this(metal, blank, look, result, shaping, burntLeaves, brokenLeaves, Optional.empty(), Optional.empty());
    }

    /** Some of an item. */
    public record Portion<I>(I item, int count) {
        static <I> Codec<Portion<I>> codec(final Codec<I> items) {
            return Strict.object(RecordCodecBuilder.create(i -> i.group(
                    items.fieldOf("item").forGetter(Portion::item),
                    Strict.whole(1, 64).optionalFieldOf("count", 1).forGetter(Portion::count)
            ).apply(i, Portion::new)), "item", "count");
        }
    }

    /** How long or how often the metal bears something, and what is left of it. */
    record Loss<I>(int limit, int warn, List<Portion<I>> leaves) {
        static <I> Codec<Loss<I>> codec(final Codec<I> items, final int most) {
            return Strict.object(RecordCodecBuilder.<Loss<I>>create(i -> i.group(
                    Strict.whole(2, most).fieldOf("limit").forGetter(Loss::limit),
                    Strict.whole(1, most).fieldOf("warn").forGetter(Loss::warn),
                    Portion.codec(items).listOf(0, 9).optionalFieldOf("leaves", List.of()).forGetter(Loss::leaves)
            ).apply(i, Loss::new)), "limit", "warn", "leaves").validate(l -> l.warn() < l.limit()
                    ? DataResult.success(l)
                    : DataResult.error(() -> "warn: " + l.warn() + " is not below the limit of " + l.limit() + ", so the danger would never be shown before it"));
        }

        Shaping.Limit rules() {
            return new Shaping.Limit(limit, warn);
        }
    }

    private static final Codec<Shaping.Forging> FORGING = Strict.object(RecordCodecBuilder.<Shaping.Forging>create(i -> i.group(
            Strict.whole(1, 64).fieldOf("heats").forGetter(Shaping.Forging::heats),
            Strict.number(0, 1).fieldOf("per_heat").forGetter(Shaping.Forging::perHeat),
            Strict.number(0, 1).fieldOf("per_crack").forGetter(Shaping.Forging::perCrack),
            Strict.number(0, 1).fieldOf("burnt").forGetter(Shaping.Forging::burnt)
    ).apply(i, Shaping.Forging::new)), "heats", "per_heat", "per_crack", "burnt");

    private static final Codec<Shaping.Quench> QUENCH = Strict.object(RecordCodecBuilder.<Shaping.Quench>create(i -> i.group(
            Strict.number(0, 1).fieldOf("soft").forGetter(Shaping.Quench::soft),
            Strict.number(0, 1).fieldOf("warp").forGetter(Shaping.Quench::warp)
    ).apply(i, Shaping.Quench::new)), "soft", "warp");

    public static <I> Codec<WorkFile<I>> codec(final Codec<I> items) {
        return Strict.object(RecordCodecBuilder.<WorkFile<I>>create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("metal").forGetter(WorkFile::metal),
                items.fieldOf("blank").forGetter(WorkFile::blank),
                items.fieldOf("look").forGetter(WorkFile::look),
                Portion.codec(items).fieldOf("result").forGetter(WorkFile::result),
                Strict.whole(1, 1000).fieldOf("blows").forGetter(w -> w.shaping().blows()),
                Strict.number(0, 2000).fieldOf("chill").forGetter(w -> w.shaping().chill()),
                Loss.codec(items, 72000).fieldOf("burn").forGetter(w -> new Loss<>(w.shaping().burn().most(), w.shaping().burn().warn(), w.burntLeaves())),
                Loss.codec(items, 1000).fieldOf("crack").forGetter(w -> new Loss<>(w.shaping().crack().most(), w.shaping().crack().warn(), w.brokenLeaves())),
                FORGING.fieldOf("forging").forGetter(w -> w.shaping().forging()),
                QUENCH.optionalFieldOf("quench").forGetter(w -> w.shaping().quench()),
                Plate.CODEC.optionalFieldOf("plate").forGetter(WorkFile::plate),
                items.optionalFieldOf("pattern").forGetter(WorkFile::pattern)
        ).apply(i, (metal, blank, look, result, blows, chill, burn, crack, forging, quench, plate, pattern) -> new WorkFile<>(metal, blank, look, result,
                new Shaping(blows, chill, burn.rules(), crack.rules(), forging, quench), burn.leaves(), crack.leaves(), plate, pattern))),
                "metal", "blank", "look", "result", "blows", "chill", "burn", "crack", "forging", "quench", "plate", "pattern")
                .validate(w -> w.plate().flatMap(p -> Plate.why(p, w.shaping().blows(), w.shaping().quench().isPresent()))
                        .map(why -> DataResult.<WorkFile<I>>error(() -> why)).orElseGet(() -> DataResult.success(w)));
    }
}
