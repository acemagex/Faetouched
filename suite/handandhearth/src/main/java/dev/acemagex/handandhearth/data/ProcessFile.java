package dev.acemagex.handandhearth.data;

import com.google.gson.JsonElement;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

/**
 * A process as its file tells it (docs/data-formats.md).
 *
 * @param <I>   an item: the game's own, or a name in the tests
 * @param at    the stations it runs on
 * @param takes what a hand lays down to start it; without it, and without a batch, it starts by itself in any empty slot
 * @param mix   the batch it takes instead, at a vessel
 * @param looks how the work is drawn in each stage that says so, as the file has it: the server's alone, so empty on a client
 * @param colours what a vessel's contents are drawn in, in each stage that says so: the server's alone too
 */
public record ProcessFile<I>(List<ResourceLocation> at, Optional<What<I>> takes, Optional<Mix<I>> mix, Process<Yield<I>> process, Map<String, JsonElement> looks, Map<String, Integer> colours) {

    /** So many of one thing. */
    public record Thing<I>(I item, int count) { }

    /** So much of a fluid. */
    public record Pour(ResourceLocation fluid, int amount) { }

    /**
     * What lifting gives: one thing, or all that a batch makes once over.
     *
     * @param run what Heddle does with it then: the server's alone, so empty on a client
     */
    public record Yield<I>(List<Thing<I>> things, Optional<Pour> pour, Optional<JsonElement> run) {

        public Yield {
            things = List.copyOf(things);
        }

        public Yield(final I item, final int count, final Optional<JsonElement> run) {
            this(List.of(new Thing<>(item, count)), Optional.empty(), run);
        }

        /** The one thing of what is no batch. */
        public I item() {
            return things.getFirst().item();
        }

        public int count() {
            return things.getFirst().count();
        }

        /** Whether only a batch makes this. */
        boolean batch() {
            return things.size() != 1 || pour.isPresent();
        }
    }

    private record Told<I>(Stage<Yield<I>> stage, Optional<JsonElement> look, Optional<Integer> colour) { }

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
            Strict.field("carries", Codec.BOOL, false).forGetter(Dose::carries),
            Strict.optional("gives_off", ResourceLocation.CODEC).forGetter(d -> d.airs().map(ResourceLocation::parse))
    ).apply(i, (name, gains, eats, right, most, carries, airs) -> new Dose(name, gains, eats, right.orElse(Span.ALL), most, carries, airs.map(ResourceLocation::toString)))),
            "name", "gains", "eats", "right", "most", "carries", "gives_off");

    private static final Codec<Pour> POUR = Strict.object(RecordCodecBuilder.<Pour>create(i -> i.group(
            Strict.field("fluid", ResourceLocation.CODEC).forGetter(Pour::fluid),
            Strict.field("amount", Strict.whole(1, Mix.POURED)).forGetter(p -> (long) p.amount())
    ).apply(i, (fluid, amount) -> new Pour(fluid, amount.intValue()))), "fluid", "amount");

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
        final Codec<Lift.Gives<Yield<I>>> one = Strict.object(RecordCodecBuilder.create(i -> i.group(
                Strict.field("item", items).forGetter(g -> g.thing().item()),
                Strict.field("count", Strict.whole(1, STACK), 1L).forGetter(g -> (long) g.thing().count()),
                Strict.unsent("run", Strict.JSON).forGetter(g -> g.thing().run()),
                Strict.optional("then", Strict.NAMED).forGetter(Lift.Gives::then)
        ).apply(i, (item, count, run, then) -> new Lift.Gives<>(new Yield<>(item, count.intValue(), run), then))), "item", "count", "run", "then");
        final Codec<Lift.Gives<Yield<I>>> gives = Strict.either(d -> d.get("gives").result().isPresent() || d.get("fluid").result().isPresent(), batch(items), one)
                .xmap(Either::unwrap, g -> g.thing().batch() ? Either.left(g) : Either.right(g));
        final Codec<Lift<Yield<I>>> words = Strict.word(Map.of("piece", new Lift.Piece<>(), "refused", new Lift.Refused<>()));
        return Strict.either(Strict::text, words, gives).xmap(e -> e.map(Function.identity(), g -> g),
                l -> l instanceof Lift.Gives<Yield<I>> g ? Either.right(g) : Either.left(l));
    }

    private static <I> Codec<List<Thing<I>>> things(final Codec<I> items) {
        return Strict.list(Strict.object(RecordCodecBuilder.<Thing<I>>create(i -> i.group(
                Strict.field("item", items).forGetter(Thing::item),
                Strict.field("count", Strict.whole(1, STACK), 1L).forGetter(t -> (long) t.count())
        ).apply(i, (item, count) -> new Thing<>(item, count.intValue()))), "item", "count"), 1, Mix.KINDS);
    }

    /** All that a batch makes once over. */
    private static <I> Codec<Lift.Gives<Yield<I>>> batch(final Codec<I> items) {
        return Strict.object(RecordCodecBuilder.<Lift.Gives<Yield<I>>>create(i -> i.group(
                Strict.field("gives", things(items), List.of()).forGetter(g -> g.thing().things()),
                Strict.optional("fluid", POUR).forGetter(g -> g.thing().pour()),
                Strict.unsent("run", Strict.JSON).forGetter(g -> g.thing().run())
        ).apply(i, (things, pour, run) -> new Lift.Gives<>(new Yield<>(things, pour, run), Optional.empty()))), "gives", "fluid", "run");
    }

    private static <I> Codec<Told<I>> stage(final Codec<I> items) {
        final Codec<Lift<Yield<I>>> lift = lift(items);
        final Codec<Map<Fit, Lift<Yield<I>>>> lifts = Strict.object(RecordCodecBuilder.create(i -> i.group(
                Strict.optional("too_little", lift).forGetter(m -> Optional.ofNullable(m.get(Fit.TOO_LITTLE))),
                Strict.optional("right", lift).forGetter(m -> Optional.ofNullable(m.get(Fit.RIGHT))),
                Strict.optional("too_much", lift).forGetter(m -> Optional.ofNullable(m.get(Fit.TOO_MUCH)))
        ).apply(i, ProcessFile::fits)), "too_little", "right", "too_much");
        return Strict.object(RecordCodecBuilder.<Told<I>>create(i -> i.group(
                Strict.field("name", Strict.NAMED).forGetter(t -> t.stage().name()),
                Strict.field("doses", Strict.list(DOSE, 0, DOSES), List.of()).forGetter(t -> t.stage().doses()),
                Strict.field("goes", GOES, Map.of()).forGetter(t -> t.stage().goes()),
                Strict.field("lift", lifts, Map.of()).forGetter(t -> t.stage().lift()),
                Strict.optional("shows", SHOWS).forGetter(t -> t.stage().shows()),
                Strict.optional("falls", things(items)).forGetter(t -> t.stage().falls().map(Yield::things)),
                Strict.field("drops", Codec.BOOL, false).forGetter(t -> t.stage().drops()),
                Strict.field("machines", Codec.BOOL, true).forGetter(t -> t.stage().machines()),
                Strict.unsent("look", Strict.JSON).forGetter(Told::look),
                Strict.unsent("colour", Strict.COLOUR).forGetter(Told::colour)
        ).apply(i, (name, doses, goes, lifted, shows, falls, drops, machines, look, colour) -> new Told<>(new Stage<>(name, doses, goes, lifted, shows, falls.map(t -> new Yield<>(t, Optional.empty(), Optional.empty())), drops, machines), look, colour))),
                "name", "doses", "goes", "lift", "shows", "falls", "drops", "machines", "look", "colour");
    }

    public static <I> Codec<ProcessFile<I>> codec(final Codec<I> items) {
        return Strict.object(RecordCodecBuilder.<ProcessFile<I>>create(i -> i.group(
                Strict.field("at", Strict.list(ResourceLocation.CODEC, 1, STAGES)).forGetter(ProcessFile::at),
                Strict.optional("takes", Strict.either(d -> d.getMapValues().isSuccess(), Mix.codec(items), What.codec(items)))
                        .forGetter(p -> p.mix().<Either<Mix<I>, What<I>>>map(Either::left).or(() -> p.takes().<Either<Mix<I>, What<I>>>map(Either::right))),
                Strict.field("away", AWAY, Amount.NEVER).forGetter(p -> p.process().away()),
                Strict.field("spoils_away", Codec.BOOL, false).forGetter(p -> p.process().spoils()),
                Strict.field("stages", Strict.list(stage(items), 1, STAGES)).forGetter(p -> p.process().stages().stream().map(s -> new Told<>(s, Optional.empty(), Optional.empty())).toList())
        ).apply(i, ProcessFile::of)),
                "at", "takes", "away", "spoils_away", "stages")
                .validate(p -> p.at().stream().distinct().count() == p.at().size() ? DataResult.success(p) : DataResult.error(() -> "at: a station is named twice"))
                .validate(p -> wrong(p).<DataResult<ProcessFile<I>>>map(why -> DataResult.error(() -> why)).orElseGet(() -> DataResult.success(p)));
    }

    /** What only a batch gives, or only what is none. */
    private static <I> Optional<String> wrong(final ProcessFile<I> p) {
        for (final Stage<Yield<I>> s : p.process().stages()) {
            if (s.drops() && p.mix().isPresent()) return Optional.of("stage " + s.name() + ": drops: a batch stays in its vessel");
            if (!s.machines() && p.mix().isPresent()) return Optional.of("stage " + s.name() + ": machines: a vessel is shut to them by its station's file");
            for (final Lift<Yield<I>> l : s.lift().values()) {
                if (!(l instanceof final Lift.Gives<Yield<I>> g)) continue;
                if (p.mix().isEmpty() && g.thing().batch()) return Optional.of("stage " + s.name() + ": lift: only what takes a batch gives a list of things, or a fluid");
                if (p.mix().isPresent() && g.then().isPresent()) return Optional.of("stage " + s.name() + ": lift: then: a batch does not start over once it is taken");
            }
        }
        return Optional.empty();
    }

    private static <I> ProcessFile<I> of(final List<ResourceLocation> at, final Optional<Either<Mix<I>, What<I>>> takes, final long away, final boolean spoils, final List<Told<I>> told) {
        final List<Stage<Yield<I>>> stages = told.stream().map(Told::stage).toList();
        final Map<String, JsonElement> looks = new HashMap<>();
        final Map<String, Integer> colours = new HashMap<>();
        for (final Told<I> t : told) {
            t.look().ifPresent(look -> looks.put(t.stage().name(), look));
            t.colour().ifPresent(colour -> colours.put(t.stage().name(), colour));
        }
        return new ProcessFile<>(at, takes.flatMap(t -> t.right()), takes.flatMap(t -> t.left()), new Process<>(away, spoils, takes.isEmpty(), takes.isPresent() ? stages : unlifted(stages)), looks, colours);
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
            return new Stage<>(s.name(), s.doses(), s.goes(), lift, s.shows(), s.falls(), s.drops(), s.machines());
        }).toList();
    }

    public ProcessFile {
        at = List.copyOf(at);
        looks = Map.copyOf(looks);
        colours = Map.copyOf(colours);
    }
}
