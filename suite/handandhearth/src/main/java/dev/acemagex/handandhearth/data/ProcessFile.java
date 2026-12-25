package dev.acemagex.handandhearth.data;

import com.google.gson.JsonElement;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.handandhearth.rules.Amount;
import dev.acemagex.handandhearth.rules.Dose;
import dev.acemagex.handandhearth.rules.Fit;
import dev.acemagex.handandhearth.rules.Gain;
import dev.acemagex.handandhearth.rules.Lift;
import dev.acemagex.handandhearth.rules.Process;
import dev.acemagex.handandhearth.rules.Span;
import dev.acemagex.handandhearth.rules.Stage;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

/**
 * A process as its file tells it (docs/data-formats.md).
 *
 * @param <I>   an item: the game's own, or a name in the tests
 * @param at    the stations it runs on
 * @param takes what a hand lays down to start it; without it, it starts by itself in any empty slot
 */
public record ProcessFile<I>(List<ResourceLocation> at, Optional<Takes<I>> takes, Process<Yield<I>> process) {

    /** What lifting gives. {@code run} is what Heddle does with it then: the server's alone, so empty on a client. */
    public record Yield<I>(I item, int count, Optional<JsonElement> run) { }

    /** One item, or every item of a tag. */
    public record Takes<I>(Either<I, ResourceLocation> what) {

        boolean by(final I item, final Predicate<ResourceLocation> inTag) {
            return what.map(item::equals, inTag::test);
        }

        boolean one() {
            return what.left().isPresent();
        }

        @Override
        public String toString() {
            return what.map(String::valueOf, tag -> "#" + tag);
        }
    }

    private static final int STAGES = 64;
    private static final int DOSES = 16;
    private static final int LINES = 16;
    private static final int STACK = 64;
    /** Ten years of a server that never stops. */
    private static final long LONGEST = 10L * 365 * 24 * 60 * 60 * 20;

    private static final Codec<Gain> GAIN = Strict.object(RecordCodecBuilder.create(i -> i.group(
            Strict.field("add", StationFile.ANY_AMOUNT).forGetter(Gain::add),
            Strict.field("when", StationFile.WHEN, List.of()).forGetter(Gain::when),
            Strict.optional("short_of", Strict.NAMED).forGetter(Gain::shortOf)
    ).apply(i, Gain::new)), "add", "when", "short_of");

    /** The lines of a dose, or one number for a dose that always gains the same. */
    private static final Codec<List<Gain>> GAINS = Strict.either(Strict::number, StationFile.ANY_AMOUNT, Strict.list(GAIN, 1, LINES))
            .xmap(e -> e.map(add -> List.of(new Gain(add, List.of(), Optional.empty())), Function.identity()),
                    l -> l.size() == 1 && l.getFirst().when().isEmpty() && l.getFirst().shortOf().isEmpty() ? Either.left(l.getFirst().add()) : Either.right(l));

    private static final Codec<Dose> DOSE = Strict.object(RecordCodecBuilder.create(i -> i.group(
            Strict.field("name", Strict.NAMED).forGetter(Dose::name),
            Strict.field("gains", GAINS, List.of()).forGetter(Dose::gains),
            Strict.optional("eats", Strict.NAMED).forGetter(Dose::eats),
            Strict.optional("right", StationFile.SPAN).forGetter(d -> Optional.of(d.right()).filter(s -> !s.equals(Span.ALL))),
            Strict.field("most", Strict.amount(1, Amount.MOST), Amount.MOST).forGetter(Dose::most),
            Strict.field("carries", Codec.BOOL, false).forGetter(Dose::carries)
    ).apply(i, (name, gains, eats, right, most, carries) -> new Dose(name, gains, eats, right.orElse(Span.ALL), most, carries))),
            "name", "gains", "eats", "right", "most", "carries");

    private static final Codec<Map<Fit, String>> GOES = Strict.object(RecordCodecBuilder.create(i -> i.group(
            Strict.optional("right", Strict.NAMED).forGetter(m -> Optional.ofNullable(m.get(Fit.RIGHT))),
            Strict.optional("too_much", Strict.NAMED).forGetter(m -> Optional.ofNullable(m.get(Fit.TOO_MUCH)))
    ).apply(i, (right, tooMuch) -> fits(Optional.empty(), right, tooMuch))), "right", "too_much");

    private static final Codec<Fit> SHOWS = Strict.word(Map.of("too_little", Fit.TOO_LITTLE, "right", Fit.RIGHT, "too_much", Fit.TOO_MUCH));

    /** For how long it goes on with nobody there. */
    private static final Codec<Long> AWAY = Strict.either(Strict::text, Strict.word(Map.of("goes_on", Amount.NEVER, "waits", 0L)), Strict.whole(1, LONGEST))
            .xmap(Either::unwrap, v -> v == 0 || v == Amount.NEVER ? Either.left(v) : Either.right(v));

    private static <V> Map<Fit, V> fits(final Optional<V> tooLittle, final Optional<V> right, final Optional<V> tooMuch) {
        final Map<Fit, V> out = new EnumMap<>(Fit.class);
        tooLittle.ifPresent(v -> out.put(Fit.TOO_LITTLE, v));
        right.ifPresent(v -> out.put(Fit.RIGHT, v));
        tooMuch.ifPresent(v -> out.put(Fit.TOO_MUCH, v));
        return out;
    }

    private static <I> Codec<Lift<Yield<I>>> lift(final Codec<I> items) {
        final Codec<Lift.Gives<Yield<I>>> gives = Strict.object(RecordCodecBuilder.create(i -> i.group(
                Strict.field("item", items).forGetter(g -> g.thing().item()),
                Strict.field("count", Strict.whole(1, STACK), 1L).forGetter(g -> (long) g.thing().count()),
                Strict.unsent("run", Strict.JSON).forGetter(g -> g.thing().run()),
                Strict.optional("then", Strict.NAMED).forGetter(Lift.Gives::then)
        ).apply(i, (item, count, run, then) -> new Lift.Gives<>(new Yield<>(item, count.intValue(), run), then))), "item", "count", "run", "then");
        final Codec<Lift<Yield<I>>> words = Strict.word(Map.of("piece", new Lift.Piece<>(), "refused", new Lift.Refused<>()));
        return Strict.either(Strict::text, words, gives).xmap(e -> e.map(Function.identity(), g -> g),
                l -> l instanceof Lift.Gives<Yield<I>> g ? Either.right(g) : Either.left(l));
    }

    private static <I> Codec<Stage<Yield<I>>> stage(final Codec<I> items) {
        final Codec<Lift<Yield<I>>> lift = lift(items);
        final Codec<Map<Fit, Lift<Yield<I>>>> lifts = Strict.object(RecordCodecBuilder.create(i -> i.group(
                Strict.optional("too_little", lift).forGetter(m -> Optional.ofNullable(m.get(Fit.TOO_LITTLE))),
                Strict.optional("right", lift).forGetter(m -> Optional.ofNullable(m.get(Fit.RIGHT))),
                Strict.optional("too_much", lift).forGetter(m -> Optional.ofNullable(m.get(Fit.TOO_MUCH)))
        ).apply(i, ProcessFile::fits)), "too_little", "right", "too_much");
        return Strict.object(RecordCodecBuilder.create(i -> i.group(
                Strict.field("name", Strict.NAMED).forGetter(Stage::name),
                Strict.field("doses", Strict.list(DOSE, 0, DOSES), List.of()).forGetter(Stage::doses),
                Strict.field("goes", GOES, Map.of()).forGetter(Stage::goes),
                Strict.field("lift", lifts, Map.of()).forGetter(Stage::lift),
                Strict.optional("shows", SHOWS).forGetter(Stage::shows)
        ).apply(i, Stage::new)), "name", "doses", "goes", "lift", "shows");
    }

    private static <I> Codec<Takes<I>> takes(final Codec<I> items) {
        final Codec<ResourceLocation> tag = Codec.STRING.<ResourceLocation>comapFlatMap(s -> ResourceLocation.read(s.substring(1)), id -> "#" + id)
                .validate(id -> id.getPath().isEmpty() ? DataResult.error(() -> "it names no tag") : DataResult.success(id));
        final Predicate<Dynamic<?>> hash = d -> d.asString().result().filter(s -> s.startsWith("#")).isPresent();
        return Strict.either(hash, tag, items).xmap(e -> new Takes<>(e.swap()), t -> t.what().swap());
    }

    public static <I> Codec<ProcessFile<I>> codec(final Codec<I> items) {
        return Strict.object(RecordCodecBuilder.<ProcessFile<I>>create(i -> i.group(
                Strict.field("at", Strict.list(ResourceLocation.CODEC, 1, STAGES)).forGetter(ProcessFile::at),
                Strict.optional("takes", takes(items)).forGetter(ProcessFile::takes),
                Strict.field("away", AWAY, Amount.NEVER).forGetter(p -> p.process().away()),
                Strict.field("spoils_away", Codec.BOOL, false).forGetter(p -> p.process().spoils()),
                Strict.field("stages", Strict.list(stage(items), 1, STAGES)).forGetter(p -> p.process().stages())
        ).apply(i, (at, takes, away, spoils, stages) -> new ProcessFile<>(at, takes, new Process<>(away, spoils, takes.isEmpty(), takes.isPresent() ? stages : unlifted(stages))))),
                "at", "takes", "away", "spoils_away", "stages")
                .validate(p -> p.at().stream().distinct().count() == p.at().size() ? DataResult.success(p) : DataResult.error(() -> "at: a station is named twice"));
    }

    /** What started by itself cannot be laid down again, so where the file says nothing of lifting it stays. */
    private static <I> List<Stage<Yield<I>>> unlifted(final List<Stage<Yield<I>>> stages) {
        return stages.stream().map(s -> {
            final boolean little = s.doses().stream().anyMatch(d -> d.right().min() > 0);
            final boolean much = s.doses().stream().anyMatch(d -> d.right().max() < d.most());
            final Map<Fit, Lift<Yield<I>>> lift = new EnumMap<>(Fit.class);
            if (little) lift.put(Fit.TOO_LITTLE, new Lift.Refused<>());
            lift.put(Fit.RIGHT, new Lift.Refused<>());
            if (much) lift.put(Fit.TOO_MUCH, new Lift.Refused<>());
            lift.putAll(s.lift());
            return new Stage<>(s.name(), s.doses(), s.goes(), lift, s.shows());
        }).toList();
    }

    public ProcessFile {
        at = List.copyOf(at);
    }
}
