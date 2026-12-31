package dev.acemagex.handandhearth.page;

import dev.acemagex.handandhearth.data.Definitions;
import dev.acemagex.handandhearth.data.Mix;
import dev.acemagex.handandhearth.data.ProcessFile;
import dev.acemagex.handandhearth.data.ProcessFile.Yield;
import dev.acemagex.handandhearth.data.StationFile;
import dev.acemagex.handandhearth.data.StationFile.Fill;
import dev.acemagex.handandhearth.data.StationFile.Handle;
import dev.acemagex.handandhearth.data.What;
import dev.acemagex.handandhearth.rules.Dose;
import dev.acemagex.handandhearth.rules.Fit;
import dev.acemagex.handandhearth.rules.Gain;
import dev.acemagex.handandhearth.rules.Lasting;
import dev.acemagex.handandhearth.rules.Level;
import dev.acemagex.handandhearth.rules.Lift;
import dev.acemagex.handandhearth.rules.Pool;
import dev.acemagex.handandhearth.rules.Reading;
import dev.acemagex.handandhearth.rules.Reading.Only;
import dev.acemagex.handandhearth.rules.Span;
import dev.acemagex.handandhearth.rules.Stage;
import dev.acemagex.handandhearth.rules.Station;
import dev.acemagex.handandhearth.rules.When;
import dev.acemagex.heddle.api.TimeClock;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;
import net.minecraft.resources.ResourceLocation;

/**
 * What a recipe viewer shows of a process at a station, worked out from the files alone (docs/scripts-and-viewers.md). A long
 * process has several.
 *
 * @param part   which of them this is, from 1
 * @param takes  what starts it; neither this nor {@code mix} where it begins by itself
 * @param mix    the batch that starts it in a vessel
 * @param stocks the pools it goes by that a hand can fill
 * @param machines whether machines may work at the station
 */
public record Page<I>(ResourceLocation station, ResourceLocation process, int part, int parts, Optional<What<I>> takes, Optional<Mix<I>> mix, List<Stock<I>> stocks,
        boolean machines, List<Step<I>> steps) {

    /** Ticks. What is eaten in less is told without a time. */
    private static final long MOMENTS = 1_200;

    /** The stages on one page: with what goes above them they fit on a small screen. */
    static final int STEPS = 4;

    /** A pool, what fills it, and the handles that do. */
    public record Stock<I>(String pool, long holds, List<Fill<I>> fills, Map<String, Handle<I>> handles) { }

    /**
     * One stage.
     *
     * @param gives what lifting makes of it, by how it then stands
     * @param goes  what it becomes by itself
     * @param measured whether there is a right measure to it, or it is as it is
     * @param airs  the gases it gives off
     * @param falls what is left of it if its station is broken, where that is no half-worked piece
     * @param drops whether it falls out beneath by itself once it is done
     * @param machines whether a machine may lift in it, or hands alone
     */
    public record Step<I>(String name, List<Want> wants, Map<Fit, Lift.Gives<Yield<I>>> gives, Map<Fit, String> goes, boolean measured, List<Air> airs, Optional<Yield<I>> falls, boolean drops, boolean machines) { }

    /**
     * A gas that a stage gives off.
     *
     * @param spoils whether it is too much if it cannot get out
     */
    public record Air(ResourceLocation gas, boolean spoils) { }

    /** What one dose of a stage wants to be right. */
    public sealed interface Want {

        /**
         * So long, all of it while these hold.
         *
         * @param best whether that is as fast as it can go: it gains less in some ticks, or loses
         */
        record Takes(Lasting time, List<When> when, boolean best) implements Want { }

        /** So much out of a pool; without an end where it takes no more by itself. */
        record Eats(String pool, OptionalLong least, OptionalLong most, List<When> when) implements Want { }

        /** So long without finding enough in one of these pools, or in several; the rest as in {@link Takes}. */
        record Lacks(List<String> pools, Lasting time, List<When> when, boolean best) implements Want { }

        /** The same, and how long that takes where it is no matter of moments; the rest as in {@link Takes}. */
        record Over(Want all, Lasting time, boolean best) implements Want { }

        /** The same, with what the dose of this name had before this stage counted in. */
        record Carried(Want all) implements Want { }
    }

    /** Every page there is, those of one station together. What only lies somewhere has none: it would stand before the page of how it is made. */
    public static <I> List<Page<I>> all(final Definitions<I> files) {
        final Map<ResourceLocation, ProcessFile<I>> processes = new TreeMap<>(files.processes());
        final List<Page<I>> out = new ArrayList<>();
        new TreeMap<>(files.stations()).forEach((station, file) -> processes.forEach((id, process) -> {
            if (process.at().contains(station) && !keeps(process)) out.addAll(of(station, file, id, process));
        }));
        return out;
    }

    /** Whether nothing happens in it, and what comes off is what went in. */
    private static <I> boolean keeps(final ProcessFile<I> process) {
        final Optional<I> taken = process.takes().flatMap(t -> t.is().left());
        final List<Stage<Yield<I>>> stages = process.process().stages();
        if (taken.isEmpty() || stages.size() != 1 || !stages.getFirst().doses().isEmpty() || stages.getFirst().lift().isEmpty()) return false;
        return stages.getFirst().lift().values().stream().allMatch(l -> l instanceof final Lift.Gives<Yield<I>> gives && gives.thing().pour().isEmpty()
                && gives.thing().things().equals(List.of(new ProcessFile.Thing<>(taken.get(), 1))));
    }

    private static <I> List<Page<I>> of(final ResourceLocation station, final StationFile<I> file, final ResourceLocation id, final ProcessFile<I> process) {
        final boolean days = file.clock() == TimeClock.DAY;
        final List<Stage<Yield<I>>> stages = process.process().stages();
        final List<Step<I>> steps = stages.stream().map(s -> Page.<I>step(s, stages, file.station(), days)).toList();
        final List<Stock<I>> stocks = stocks(file, process);
        final int parts = (steps.size() + STEPS - 1) / STEPS;
        final List<Page<I>> out = new ArrayList<>();
        for (int k = 0; k < parts; k++) {
            out.add(new Page<>(station, id, k + 1, parts, process.takes(), process.mix(), stocks, file.machines(), steps.subList(k * STEPS, Math.min(steps.size(), (k + 1) * STEPS))));
        }
        return out;
    }

    private static <I> Step<I> step(final Stage<Yield<I>> stage, final List<Stage<Yield<I>>> all, final Station station, final boolean days) {
        final Map<Fit, Lift.Gives<Yield<I>>> gives = new EnumMap<>(Fit.class);
        stage.lift().forEach((fit, lift) -> {
            if (lift instanceof final Lift.Gives<Yield<I>> thing) gives.put(fit, thing);
        });
        final List<Want> wants = stage.doses().stream().flatMap(d -> want(d, station, days).map(w -> carried(d, stage, all) ? new Want.Carried(w) : w).stream()).toList();
        final List<Air> airs = stage.doses().stream().flatMap(d -> d.airs().map(gas -> new Air(ResourceLocation.parse(gas), d.right().max() < d.most())).stream()).toList();
        return new Step<>(stage.name(), wants, gives, stage.goes(), stage.measured(), airs, stage.falls(), stage.drops(), stage.machines());
    }

    /** Whether a stage that turns into this one has a dose of the name, which this one goes on from. What a hand starts over begins with none. */
    private static <I> boolean carried(final Dose dose, final Stage<Yield<I>> stage, final List<Stage<Yield<I>>> all) {
        return dose.carries() && all.stream().anyMatch(s -> s.goes().containsValue(stage.name()) && s.doses().stream().anyMatch(d -> d.name().equals(dose.name())));
    }

    /** Nothing for a dose that is right whatever happens, or that never gains; nor for a gas, which no time says anything of. */
    private static Optional<Want> want(final Dose dose, final Station station, final boolean days) {
        if (dose.airs().isPresent()) return Optional.empty();
        final Span right = dose.right();
        final boolean least = right.min() > 0;
        final boolean most = right.max() < dose.most();
        final List<Gain> up = dose.gains().stream().filter(g -> g.add() > 0 && together(g, g, station)).toList();
        if (up.isEmpty() || !least && !most) return Optional.empty();
        final List<When> when = asked(up, station);
        final long rate = fastest(dose.gains(), station, 0, List.of());
        final boolean best = dose.gains().size() > 1;
        if (dose.eats().isPresent()) {
            final Want eats = new Want.Eats(dose.eats().get(), least ? OptionalLong.of(right.min()) : OptionalLong.empty(), most ? OptionalLong.of(right.max()) : OptionalLong.empty(), when);
            final long ticks = !least || rate <= 0 ? 0 : Math.ceilDiv(right.min(), rate);
            return Optional.of(ticks < MOMENTS ? eats : new Want.Over(eats, Lasting.of(days, OptionalLong.of(ticks), OptionalLong.empty()), best));
        }
        if (rate <= 0) return Optional.empty();
        final Lasting time = Lasting.of(days, least ? OptionalLong.of((right.min() - 1) / rate + 1) : OptionalLong.empty(), most ? OptionalLong.of(right.max() / rate) : OptionalLong.empty());
        final List<String> lacks = up.stream().flatMap(g -> g.shortOf().stream()).distinct().toList();
        return Optional.of(up.stream().allMatch(g -> g.shortOf().isPresent()) ? new Want.Lacks(lacks, time, when, best) : new Want.Takes(time, when, best));
    }

    /**
     * What must hold for it to gain at all: each thing that every one of these lines asks for, from the lowest to the highest
     * that any of them is content with. Where that is every number there may be, it is no condition.
     */
    private static List<When> asked(final List<Gain> up, final Station station) {
        final List<When> out = new ArrayList<>();
        for (final When first : up.getFirst().when()) {
            final String of = first.of();
            final List<Span> each = up.stream().flatMap(g -> g.when().stream()).filter(w -> w.of().equals(of)).map(When::in).toList();
            if (each.size() < up.size()) continue;
            final Span all = new Span(each.stream().mapToLong(Span::min).min().getAsLong(), each.stream().mapToLong(Span::max).max().getAsLong());
            // with nothing of it and with any of it: what lies under 0 is not meant, and a pool has no such thing
            final boolean always = all.equals(Span.ALL) || all.min() <= 0 && all.max() == Span.ALL.max() && (each.contains(Span.NONE) || station.pools().containsKey(of));
            if (!always) out.add(new When(of, all));
        }
        return out;
    }

    /**
     * The most a dose gains in one tick, with these lines and any from {@code next} on: lines that never hold together do not
     * add up, and what is lost whenever they hold goes off.
     */
    private static long fastest(final List<Gain> gains, final Station station, final int next, final List<Gain> held) {
        if (next == gains.size()) {
            return held.stream().mapToLong(Gain::add).sum() + gains.stream().filter(g -> g.add() < 0 && follows(g, held, station)).mapToLong(Gain::add).sum();
        }
        final Gain g = gains.get(next);
        final long without = fastest(gains, station, next + 1, held);
        // a line that asks for the sun and the moon does not even hold with itself
        if (g.add() <= 0 || !together(g, g, station) || !held.stream().allMatch(h -> together(h, g, station))) return without;
        return Math.max(without, fastest(gains, station, next + 1, Stream.concat(held.stream(), Stream.of(g)).toList()));
    }

    /** Whether two lines can hold in one tick. */
    private static boolean together(final Gain a, final Gain b, final Station station) {
        return a.when().stream().allMatch(x -> b.when().stream().allMatch(y -> x.of().equals(y.of()) ? x.in().max() >= y.in().min() && y.in().max() >= x.in().min()
                : x.in().has(0) || y.in().has(0) || !apart(only(x, station), only(y, station))));
    }

    /** What counts by day alone and what counts by night alone: one of the two is 0 in every tick. */
    private static boolean apart(final Only a, final Only b) {
        return a != b && a != Only.ALWAYS && b != Only.ALWAYS;
    }

    private static Only only(final When when, final Station station) {
        final Reading reading = station.readings().get(when.of());
        return reading == null ? Only.ALWAYS : reading.only();
    }

    /** Whether a line holds whenever all of these do. */
    private static boolean follows(final Gain g, final List<Gain> held, final Station station) {
        return g.when().stream().allMatch(w -> held.stream().flatMap(h -> h.when().stream()).anyMatch(v -> v.of().equals(w.of()) ? v.in().min() >= w.in().min() && v.in().max() <= w.in().max()
                // by day there is no moon: what the one asks for leaves the other at 0
                : w.in().has(0) && !v.in().has(0) && apart(only(v, station), only(w, station))))
                && (g.shortOf().isEmpty() || held.stream().anyMatch(h -> h.shortOf().equals(g.shortOf())));
    }

    /** The pools that any of its doses goes by, straight or by way of a level. A stage that goes short of a pool eats from it. */
    private static <I> List<Stock<I>> stocks(final StationFile<I> station, final ProcessFile<I> process) {
        final Set<String> names = new TreeSet<>();
        for (final Stage<Yield<I>> stage : process.process().stages()) {
            for (final Dose dose : stage.doses()) {
                dose.eats().ifPresent(names::add);
                dose.gains().forEach(g -> g.when().forEach(w -> names.add(w.of())));
            }
        }
        for (final String name : List.copyOf(names)) {
            final Level level = station.station().levels().get(name);
            if (level != null) level.towards().forEach(aim -> aim.when().forEach(w -> names.add(w.of())));
        }
        final List<Stock<I>> out = new ArrayList<>();
        for (final String name : names) {
            final Pool pool = station.station().pools().get(name);
            final List<Fill<I>> fills = station.fills().getOrDefault(name, List.of());
            final Map<String, Handle<I>> handles = new TreeMap<>();
            station.handles().forEach((key, handle) -> {
                if (handle.fills().equals(name)) handles.put(key, handle);
            });
            if (pool != null && !(fills.isEmpty() && handles.isEmpty())) out.add(new Stock<>(name, pool.holds(), fills, handles));
        }
        return out;
    }
}
