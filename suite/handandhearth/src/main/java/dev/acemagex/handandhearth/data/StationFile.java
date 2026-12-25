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
 * @param clock what it counts its time by
 * @param reads the rule each reading is taken with, as the file has it: the server's alone, so empty on a client
 */
public record StationFile(TimeClock clock, Station station, Map<String, JsonElement> reads) {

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

    private static final Codec<Pool> POOL = Strict.object(RecordCodecBuilder.create(i -> i.group(
            Strict.field("holds", Strict.amount(1, Amount.MOST)).forGetter(Pool::holds),
            Strict.field("drains", Strict.amount(0, Amount.MOST), 0L).forGetter(Pool::drains)
    ).apply(i, Pool::new)), "holds", "drains");

    private record Read(Optional<JsonElement> is, Reading reading) { }

    private static final Codec<Read> READ = Strict.object(RecordCodecBuilder.create(i -> i.group(
            Strict.unsent("is", Strict.JSON).forGetter(Read::is),
            Strict.optional("only", Strict.word(Map.of("day", Reading.Only.DAY, "night", Reading.Only.NIGHT)))
                    .forGetter(r -> Optional.of(r.reading().only()).filter(o -> o != Reading.Only.ALWAYS)),
            Strict.optional("away", ANY_AMOUNT).forGetter(r -> r.reading().away().isPresent() ? Optional.of(r.reading().away().getAsLong()) : Optional.empty())
    ).apply(i, (is, only, away) -> new Read(is, new Reading(only.orElse(Reading.Only.ALWAYS), away.map(OptionalLong::of).orElseGet(OptionalLong::empty))))), "is", "only", "away");

    public static final Codec<StationFile> CODEC = Strict.object(RecordCodecBuilder.create(i -> i.group(
            Strict.field("clock", TimeClock.CODEC, TimeClock.GAME).forGetter(StationFile::clock),
            Strict.field("readings", Strict.named(READ, NAMES), Map.of()).forGetter(StationFile::written),
            Strict.field("levels", Strict.named(LEVEL, NAMES), Map.of()).forGetter(f -> f.station().levels()),
            Strict.field("pools", Strict.named(POOL, NAMES), Map.of()).forGetter(f -> f.station().pools())
    ).apply(i, StationFile::of)), "clock", "readings", "levels", "pools");

    public StationFile {
        reads = Map.copyOf(reads);
    }

    private static StationFile of(final TimeClock clock, final Map<String, Read> read, final Map<String, Level> levels, final Map<String, Pool> pools) {
        final Map<String, Reading> readings = new HashMap<>();
        final Map<String, JsonElement> reads = new HashMap<>();
        read.forEach((name, r) -> {
            readings.put(name, r.reading());
            r.is().ifPresent(is -> reads.put(name, is));
        });
        return new StationFile(clock, new Station(readings, levels, pools), reads);
    }

    private Map<String, Read> written() {
        final Map<String, Read> out = new HashMap<>();
        station.readings().forEach((name, r) -> out.put(name, new Read(Optional.empty(), r)));
        return out;
    }
}
