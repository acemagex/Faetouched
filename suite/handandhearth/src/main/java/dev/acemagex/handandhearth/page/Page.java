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
import dev.acemagex.handandhearth.rules.Span;
import dev.acemagex.handandhearth.rules.Stage;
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
import net.minecraft.resources.ResourceLocation;

/**
 * What a recipe viewer shows of a process at a station, worked out from the files alone (docs/scripts-and-viewers.md). A long
 * process has several.
 *
 * @param part   which of them this is, from 1
 * @param takes  what starts it; neither this nor {@code mix} where it begins by itself
 * @param mix    the batch that starts it in a vessel
 * @param stocks the pools it goes by that a hand can fill
 */
public record Page<I>(ResourceLocation station, ResourceLocation process, int part, int parts, Optional<What<I>> takes, Optional<Mix<I>> mix, List<Stock<I>> stocks,
        List<Step<I>> steps) {

    /** The stages on one page: with what goes above them they fit on a small screen. */
    static final int STEPS = 4;

    /** A pool, what fills it, and the handles that do. */
    public record Stock<I>(String pool, long holds, List<Fill<I>> fills, Map<String, Handle<I>> handles) { }

    /**
     * One stage.
     *
     * @param gives what lifting makes of it, by how it then stands
     * @param goes  what it becomes by itself
     */
    public record Step<I>(String name, List<Want> wants, Map<Fit, Lift.Gives<Yield<I>>> gives, Map<Fit, String> goes) { }

    /** What one dose of a stage wants to be right. */
    public sealed interface Want {

        /**
         * So long, all of it while these hold.
         *
         * @param best whether that is the shortest there is: it gains less in some ticks, or loses
         */
        record Takes(Lasting time, List<When> when, boolean best) implements Want { }

        /** So much out of a pool; without an end where it takes no more by itself. */
        record Eats(String pool, OptionalLong least, OptionalLong most, List<When> when) implements Want { }

        /** So long at most without finding enough in a pool. */
        record Lacks(String pool, Lasting time) implements Want { }
    }

    /** Every page there is, those of one station together. */
    public static <I> List<Page<I>> all(final Definitions<I> files) {
        final Map<ResourceLocation, ProcessFile<I>> processes = new TreeMap<>(files.processes());
        final List<Page<I>> out = new ArrayList<>();
        new TreeMap<>(files.stations()).forEach((station, file) -> processes.forEach((id, process) -> {
            if (process.at().contains(station)) out.addAll(of(station, file, id, process));
        }));
        return out;
    }

    private static <I> List<Page<I>> of(final ResourceLocation station, final StationFile<I> file, final ResourceLocation id, final ProcessFile<I> process) {
        final boolean days = file.clock() == TimeClock.DAY;
        final List<Step<I>> steps = process.process().stages().stream().map(s -> Page.<I>step(s, days)).toList();
        final List<Stock<I>> stocks = stocks(file, process);
        final int parts = (steps.size() + STEPS - 1) / STEPS;
        final List<Page<I>> out = new ArrayList<>();
        for (int k = 0; k < parts; k++) {
            out.add(new Page<>(station, id, k + 1, parts, process.takes(), process.mix(), stocks, steps.subList(k * STEPS, Math.min(steps.size(), (k + 1) * STEPS))));
        }
        return out;
    }

    private static <I> Step<I> step(final Stage<Yield<I>> stage, final boolean days) {
        final Map<Fit, Lift.Gives<Yield<I>>> gives = new EnumMap<>(Fit.class);
        stage.lift().forEach((fit, lift) -> {
            if (lift instanceof final Lift.Gives<Yield<I>> thing) gives.put(fit, thing);
        });
        return new Step<>(stage.name(), stage.doses().stream().flatMap(d -> want(d, days).stream()).toList(), gives, stage.goes());
    }

    /** Nothing for a dose that is right whatever happens. */
    private static Optional<Want> want(final Dose dose, final boolean days) {
        final Span right = dose.right();
        final boolean least = right.min() > 0;
        final boolean most = right.max() < dose.most();
        final List<Gain> up = dose.gains().stream().filter(g -> g.add() > 0).toList();
        if (up.isEmpty() || !least && !most) return Optional.empty();
        // what each of its lines asks for holds whenever it gains at all
        final List<When> when = up.getFirst().when().stream().filter(w -> up.stream().allMatch(g -> g.when().contains(w))).toList();
        if (dose.eats().isPresent()) {
            return Optional.of(new Want.Eats(dose.eats().get(), least ? OptionalLong.of(right.min()) : OptionalLong.empty(), most ? OptionalLong.of(right.max()) : OptionalLong.empty(), when));
        }
        final long rate = up.stream().mapToLong(Gain::add).sum();
        final Lasting time = Lasting.of(days, least ? OptionalLong.of((right.min() - 1) / rate + 1) : OptionalLong.empty(), most ? OptionalLong.of(right.max() / rate) : OptionalLong.empty());
        final Optional<String> lacks = up.getFirst().shortOf().filter(p -> up.stream().allMatch(g -> g.shortOf().equals(Optional.of(p))));
        return Optional.of(lacks.isPresent() ? new Want.Lacks(lacks.get(), time) : new Want.Takes(time, when, dose.gains().size() > 1));
    }

    /** The pools that any of its doses goes by, straight or by way of a level. */
    private static <I> List<Stock<I>> stocks(final StationFile<I> station, final ProcessFile<I> process) {
        final Set<String> names = new TreeSet<>();
        for (final Stage<Yield<I>> stage : process.process().stages()) {
            for (final Dose dose : stage.doses()) {
                dose.eats().ifPresent(names::add);
                for (final Gain g : dose.gains()) {
                    g.shortOf().ifPresent(names::add);
                    g.when().forEach(w -> names.add(w.of()));
                }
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
