package dev.acemagex.handandhearth.data;

import com.google.gson.JsonElement;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.handandhearth.rules.Amount;
import dev.acemagex.handandhearth.rules.Level;
import dev.acemagex.handandhearth.rules.Pool;
import dev.acemagex.handandhearth.rules.Reading;
import dev.acemagex.handandhearth.rules.Span;
import dev.acemagex.handandhearth.rules.Station;
import dev.acemagex.handandhearth.rules.When;
import dev.acemagex.heddle.api.TimeClock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.TreeMap;

/**
 * A station as its file tells it (docs/data-formats.md).
 *
 * @param <I>   an item: the game's own, or a name in the tests
 * @param clock what it counts its time by
 * @param fills what a hand or a machine fills each pool with; a pool nothing fills is not named
 * @param reads the rule each reading is taken with, as the file has it: the server's alone, so empty on a client
 * @param colour what a vessel's contents are drawn in, where their stage says nothing: the server's alone
 */
public record StationFile<I>(TimeClock clock, Station station, Map<String, List<Fill<I>>> fills, Map<String, JsonElement> reads, Optional<Integer> colour) {

    /** One thing that fills a pool: how much of it there is in one, and what is left of that. */
    public record Fill<I>(What<I> item, long gives, Optional<I> leaves) { }

    /** A pool as its file has it. */
    private record Stock<I>(Pool pool, List<Fill<I>> fills) { }

    private static final int NAMES = 16;
    static final Codec<Long> ANY_AMOUNT = Strict.amount(-Amount.MOST, Amount.MOST);

    /** A bound at one end or at both. */
    static final Codec<Span> SPAN = Strict.object(RecordCodecBuilder.<Span>create(i -> i.group(
            Strict.optional("min", ANY_AMOUNT).forGetter(s -> s.min() == Long.MIN_VALUE ? Optional.empty() : Optional.of(s.min())),
            Strict.optional("max", ANY_AMOUNT).forGetter(s -> s.max() == Long.MAX_VALUE ? Optional.empty() : Optional.of(s.max()))
    ).apply(i, (min, max) -> new Span(min.orElse(Long.MIN_VALUE), max.orElse(Long.MAX_VALUE)))), "min", "max").validate(s -> {
        if (s.equals(Span.ALL)) return DataResult.error(() -> "neither min nor max is given");
        return s.min() <= s.max() ? DataResult.success(s) : DataResult.error(() -> "min is more than max");
    });

    /** The same, or a word: {@code any} is more than 0, {@code none} is 0. */
    private static final Codec<Span> STANDS = Strict.either(Strict::text, Strict.word(Map.of("any", Span.ANY, "none", Span.NONE)), SPAN)
            .xmap(Either::unwrap, s -> s.equals(Span.ANY) || s.equals(Span.NONE) ? Either.left(s) : Either.right(s));

    /** What must hold: each name, and where it must stand. */
    static final Codec<List<When>> WHEN = Strict.named(STANDS, NAMES).xmap(
            m -> new TreeMap<>(m).entrySet().stream().map(e -> new When(e.getKey(), e.getValue())).toList(), l -> {
                final Map<String, Span> out = new HashMap<>();
                for (final When w : l) out.put(w.of(), w.in());
                return out;
            });

    private static final Codec<Level.Aim> AIM = Strict.object(RecordCodecBuilder.create(i -> i.group(
            Strict.field("to", Strict.either(Strict::text, Strict.NAMED, ANY_AMOUNT))
                    .forGetter(a -> a.reading().<Either<String, Long>>map(Either::left).orElseGet(() -> Either.right(a.to()))),
            Strict.field("when", WHEN, List.of()).forGetter(Level.Aim::when)
    ).apply(i, (to, when) -> new Level.Aim(to.right().orElse(0L), to.left(), when))), "to", "when");

    private static final Codec<Level> LEVEL = Strict.object(RecordCodecBuilder.create(i -> i.group(
            Strict.field("starts", ANY_AMOUNT, 0L).forGetter(Level::starts),
            Strict.field("rises", Strict.amount(0, Amount.MOST)).forGetter(Level::rises),
            Strict.field("falls", Strict.amount(0, Amount.MOST)).forGetter(Level::falls),
            Strict.field("towards", Strict.list(AIM, 1, NAMES)).forGetter(Level::towards)
    ).apply(i, Level::new)), "starts", "rises", "falls", "towards");

    private static <I> Codec<Stock<I>> stock(final Codec<I> items) {
        final Codec<Fill<I>> fill = Strict.object(RecordCodecBuilder.create(i -> i.group(
                Strict.field("item", What.codec(items)).forGetter(Fill::item),
                Strict.field("gives", Strict.amount(1, Amount.MOST)).forGetter(Fill::gives),
                Strict.optional("leaves", items).forGetter(Fill::leaves)
        ).apply(i, Fill::new)), "item", "gives", "leaves");
        return Strict.object(RecordCodecBuilder.<Stock<I>>create(i -> i.group(
                Strict.field("holds", Strict.amount(1, Amount.MOST)).forGetter(s -> s.pool().holds()),
                Strict.field("drains", Strict.amount(0, Amount.MOST), 0L).forGetter(s -> s.pool().drains()),
                Strict.field("fills", Strict.list(fill, 1, NAMES), List.of()).forGetter(Stock::fills)
        ).apply(i, (holds, drains, fills) -> new Stock<>(new Pool(holds, drains), fills))), "holds", "drains", "fills")
                .validate(s -> s.fills().stream().filter(f -> f.gives() > s.pool().holds()).findFirst()
                        .<DataResult<Stock<I>>>map(f -> DataResult.error(() -> "fills: one " + f.item() + " is more than the pool holds")).orElseGet(() -> DataResult.success(s)));
    }

    private record Read(Optional<JsonElement> is, Reading reading) { }

    private static final Codec<Read> READ = Strict.object(RecordCodecBuilder.create(i -> i.group(
            Strict.unsent("is", Strict.JSON).forGetter(Read::is),
            Strict.optional("only", Strict.word(Map.of("day", Reading.Only.DAY, "night", Reading.Only.NIGHT)))
                    .forGetter(r -> Optional.of(r.reading().only()).filter(o -> o != Reading.Only.ALWAYS)),
            Strict.optional("away", ANY_AMOUNT).forGetter(r -> r.reading().away().isPresent() ? Optional.of(r.reading().away().getAsLong()) : Optional.empty())
    ).apply(i, (is, only, away) -> new Read(is, new Reading(only.orElse(Reading.Only.ALWAYS), away.map(OptionalLong::of).orElseGet(OptionalLong::empty))))), "is", "only", "away");

    public static <I> Codec<StationFile<I>> codec(final Codec<I> items) {
        return Strict.object(RecordCodecBuilder.<StationFile<I>>create(i -> i.group(
                Strict.field("clock", TimeClock.CODEC, TimeClock.GAME).forGetter(StationFile::clock),
                Strict.field("readings", Strict.named(READ, NAMES), Map.of()).forGetter(StationFile::written),
                Strict.field("levels", Strict.named(LEVEL, NAMES), Map.of()).forGetter(f -> f.station().levels()),
                Strict.field("pools", Strict.named(stock(items), NAMES), Map.of()).forGetter(StationFile::stocks),
                Strict.unsent("colour", Strict.COLOUR).forGetter(StationFile::colour)
        ).apply(i, StationFile::of)), "clock", "readings", "levels", "pools", "colour");
    }

    public StationFile {
        fills = Map.copyOf(fills);
        reads = Map.copyOf(reads);
    }

    private static <I> StationFile<I> of(final TimeClock clock, final Map<String, Read> read, final Map<String, Level> levels, final Map<String, Stock<I>> stocks, final Optional<Integer> colour) {
        final Map<String, Reading> readings = new HashMap<>();
        final Map<String, JsonElement> reads = new HashMap<>();
        read.forEach((name, r) -> {
            readings.put(name, r.reading());
            r.is().ifPresent(is -> reads.put(name, is));
        });
        final Map<String, Pool> pools = new HashMap<>();
        final Map<String, List<Fill<I>>> fills = new HashMap<>();
        stocks.forEach((name, s) -> {
            pools.put(name, s.pool());
            if (!s.fills().isEmpty()) fills.put(name, List.copyOf(s.fills()));
        });
        return new StationFile<>(clock, new Station(readings, levels, pools), fills, reads, colour);
    }

    private Map<String, Stock<I>> stocks() {
        final Map<String, Stock<I>> out = new HashMap<>();
        station.pools().forEach((name, p) -> out.put(name, new Stock<>(p, fills.getOrDefault(name, List.of()))));
        return out;
    }

    private Map<String, Read> written() {
        final Map<String, Read> out = new HashMap<>();
        station.readings().forEach((name, r) -> out.put(name, new Read(Optional.empty(), r)));
        return out;
    }
}
