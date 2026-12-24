package dev.acemagex.handandhearth.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.handandhearth.data.ProcessFile.Yield;
import dev.acemagex.handandhearth.rules.Checks;
import dev.acemagex.handandhearth.rules.Engine;
import dev.acemagex.handandhearth.rules.Fit;
import dev.acemagex.handandhearth.rules.Lift;
import dev.acemagex.handandhearth.rules.Process;
import dev.acemagex.handandhearth.rules.Stage;
import dev.acemagex.heddle.api.DataFormat;
import dev.acemagex.heddle.api.TimeClock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

/** Every station and process that loaded, and the engine each station runs on: what a client is sent too, so both sides work a station out alike. */
public final class Definitions<I> {

    public static final String STATIONS = "handandhearth/station";
    public static final String PROCESSES = "handandhearth/process";
    /** NeoForge's own key: a file whose conditions do not hold is passed over in silence. */
    public static final String CONDITIONS = "neoforge:conditions";

    private static final DataFormat STATION = DataFormat.builder(id("station"), 1).build();
    private static final DataFormat PROCESS = DataFormat.builder(id("process"), 1).build();

    private final Map<ResourceLocation, StationFile<I>> stations;
    private final Map<ResourceLocation, ProcessFile<I>> processes;
    private final Map<ResourceLocation, Engine<Yield<I>>> engines = new HashMap<>();

    /** The files as they were read, by ID, and a line for each that is no JSON at all. */
    public record Files(Map<ResourceLocation, JsonElement> stations, Map<ResourceLocation, JsonElement> processes, List<String> unread) { }

    /** The end of a stage: what a thing lifted out of it is made by. */
    public record End(ResourceLocation process, String stage, Fit fit) { }

    /** A stage of a process: what its work is drawn as goes by it. */
    public record Seen(ResourceLocation process, String stage) { }

    /** A pool that a thing fills, and how. */
    public record Filling<I>(String pool, StationFile.Fill<I> fill) { }

    /**
     * What loaded.
     *
     * @param readings how each station takes its readings, which only the server does
     * @param runs     what Heddle does with a thing as it is lifted, which only the server does
     * @param looks    how the work is drawn in the stages that say so: the server hands it to whoever draws
     * @param refused  how many files were
     */
    public record Loaded<I, Q, F, L>(Definitions<I> definitions, Map<ResourceLocation, Map<String, Q>> readings, Map<End, F> runs, Map<Seen, L> looks, int refused) { }

    /** What Heddle and NeoForge read of a file: stand-ins in the tests. {@code holds} throws for conditions that cannot be read. */
    public record Readers<I, Q, F, L>(Codec<I> items, Function<JsonElement, DataResult<Q>> quantity, Function<JsonElement, DataResult<F>> outcome,
                                      Function<JsonElement, DataResult<L>> look, Predicate<JsonObject> holds) { }

    public Definitions(final Map<ResourceLocation, StationFile<I>> stations, final Map<ResourceLocation, ProcessFile<I>> processes) {
        this.stations = Map.copyOf(stations);
        this.processes = Map.copyOf(processes);
        stations.forEach((id, s) -> engines.put(id, new Engine<>(s.station(), at(id))));
    }

    /** The processes that run on a station, by ID. */
    private Map<String, Process<Yield<I>>> at(final ResourceLocation station) {
        final Map<String, Process<Yield<I>>> out = new TreeMap<>();
        processes.forEach((id, p) -> {
            if (p.at().contains(station)) out.put(id.toString(), p.process());
        });
        return out;
    }

    public static <I> Definitions<I> empty() {
        return new Definitions<>(Map.of(), Map.of());
    }

    public Map<ResourceLocation, StationFile<I>> stations() {
        return stations;
    }

    public Map<ResourceLocation, ProcessFile<I>> processes() {
        return processes;
    }

    /** What works a station out, if its file loaded. */
    public Optional<Engine<Yield<I>>> engine(final ResourceLocation station) {
        return Optional.ofNullable(engines.get(station));
    }

    /** The process an item starts at a station: one that names the item before one that names a tag of it, and then the first by ID. */
    public Optional<ResourceLocation> startedBy(final ResourceLocation station, final I item, final Predicate<ResourceLocation> inTag) {
        return processes.entrySet().stream()
                .filter(e -> e.getValue().at().contains(station) && e.getValue().takes().filter(t -> t.by(item, inTag)).isPresent())
                .min(Map.Entry.<ResourceLocation, ProcessFile<I>>comparingByValue((a, b) -> Boolean.compare(b.takes().orElseThrow().one(), a.takes().orElseThrow().one()))
                        .thenComparing(Map.Entry.comparingByKey())).map(Map.Entry::getKey);
    }

    /** Every pool of a station that an item fills: where it is named itself before where a tag of it is, and then by the pools' names. */
    public List<Filling<I>> fillings(final ResourceLocation station, final I item, final Predicate<ResourceLocation> inTag) {
        final StationFile<I> file = stations.get(station);
        if (file == null) return List.of();
        final List<Filling<I>> out = new ArrayList<>();
        new TreeMap<>(file.fills()).forEach((pool, fills) -> fills.stream().filter(f -> f.item().by(item, inTag)).forEach(f -> out.add(new Filling<>(pool, f))));
        out.sort(Comparator.comparing(f -> !f.fill().item().one()));
        return out;
    }

    /** How the whole set is written to a client. */
    public static <I> Codec<Definitions<I>> codec(final Codec<I> items) {
        return RecordCodecBuilder.create(i -> i.group(
                Codec.unboundedMap(ResourceLocation.CODEC, StationFile.codec(items)).fieldOf("stations").forGetter(Definitions::stations),
                Codec.unboundedMap(ResourceLocation.CODEC, ProcessFile.codec(items)).fieldOf("processes").forGetter(Definitions::processes)
        ).apply(i, Definitions::new));
    }

    /**
     * Reads every file, the stations first. A file that fails is refused with one line naming it and why, and the rest load.
     *
     * @param error takes one line for each file refused
     * @param warn  takes one line for each that loads and may not do what its writer thinks
     */
    public static <I, Q, F, L> Loaded<I, Q, F, L> read(final Files files, final Readers<I, Q, F, L> readers, final Consumer<String> error, final Consumer<String> warn) {
        final int[] refused = {0};
        final Consumer<String> refuse = line -> {
            refused[0]++;
            error.accept("Hand and Hearth: " + line);
        };
        files.unread().forEach(refuse);

        final Map<ResourceLocation, StationFile<I>> stations = new TreeMap<>();
        final Map<ResourceLocation, Map<String, Q>> readings = new HashMap<>();
        for (final Map.Entry<ResourceLocation, JsonElement> e : new TreeMap<>(files.stations()).entrySet()) {
            final Map<String, Q> taken = new HashMap<>();
            final DataResult<Optional<StationFile<I>>> read = one(e.getValue(), e.getKey(), STATION, StationFile.codec(readers.items()), readers.holds()).flatMap(file -> file.isEmpty() ? DataResult.success(file)
                    : right(file, Checks.station(file.get().station(), file.get().clock() == TimeClock.DAY).or(() -> filled(file.get())).or(() -> taken(file.get(), readers.quantity(), taken))));
            read.error().ifPresent(why -> refuse.accept("station file " + e.getKey() + " refused: " + why.message()));
            read.result().flatMap(f -> f).ifPresent(f -> {
                stations.put(e.getKey(), f);
                readings.put(e.getKey(), Map.copyOf(taken));
            });
        }

        final Map<ResourceLocation, ProcessFile<I>> processes = new TreeMap<>();
        final Map<End, F> runs = new HashMap<>();
        final Map<Seen, L> looks = new HashMap<>();
        for (final Map.Entry<ResourceLocation, JsonElement> e : new TreeMap<>(files.processes()).entrySet()) {
            final Map<End, F> ends = new HashMap<>();
            final Map<Seen, L> seen = new HashMap<>();
            final DataResult<Optional<ProcessFile<I>>> read = one(e.getValue(), e.getKey(), PROCESS, ProcessFile.codec(readers.items()), readers.holds()).flatMap(file -> file.isEmpty() ? DataResult.success(file)
                    : right(file, Checks.process(file.get().process()).or(() -> placed(file.get(), stations, processes)).or(() -> ends(e.getKey(), file.get(), readers.outcome(), ends))
                            .or(() -> seen(e.getKey(), file.get(), readers.look(), seen))));
            read.error().ifPresent(why -> refuse.accept("process file " + e.getKey() + " refused: " + why.message()));
            read.result().flatMap(f -> f).ifPresent(f -> {
                processes.put(e.getKey(), f);
                runs.putAll(ends);
                looks.putAll(seen);
            });
        }

        final Definitions<I> all = new Definitions<>(stations, processes);
        stations.forEach((id, s) -> {
            if (s.clock() == TimeClock.DAY) Checks.remarks(s.station(), all.at(id)).forEach(line -> warn.accept("Hand and Hearth: station " + id + ": " + line));
        });
        return new Loaded<>(all, Map.copyOf(readings), Map.copyOf(runs), Map.copyOf(looks), refused[0]);
    }

    private static <T> DataResult<T> right(final T file, final Optional<String> why) {
        return why.<DataResult<T>>map(w -> DataResult.error(() -> w)).orElseGet(() -> DataResult.success(file));
    }

    /** Whether no thing is said twice to fill a pool: the second line would never count, or only while the first pool is full. */
    private static <I> Optional<String> filled(final StationFile<I> file) {
        final Map<What<I>, String> by = new HashMap<>();
        for (final Map.Entry<String, List<StationFile.Fill<I>>> e : new TreeMap<>(file.fills()).entrySet()) {
            for (final StationFile.Fill<I> f : e.getValue()) {
                final String before = by.put(f.item(), e.getKey());
                if (before != null) return Optional.of("pools: " + e.getKey() + ": fills: " + f.item() + " fills " + before + " already");
            }
        }
        return Optional.empty();
    }

    private static <I, Q> Optional<String> taken(final StationFile<I> file, final Function<JsonElement, DataResult<Q>> quantity, final Map<String, Q> into) {
        for (final String name : file.station().readings().keySet().stream().sorted().toList()) {
            if (!file.reads().containsKey(name)) return Optional.of("readings: " + name + ": \"is\" is missing: what it reads");
            final DataResult<Q> read = quantity.apply(file.reads().get(name));
            if (read.isError()) return Optional.of("readings: " + name + ": is: " + read.error().orElseThrow().message());
            into.put(name, read.getOrThrow());
        }
        return Optional.empty();
    }

    /** Whether every station it names is there, has what it needs, and has no process yet that takes the same. */
    private static <I> Optional<String> placed(final ProcessFile<I> file, final Map<ResourceLocation, StationFile<I>> stations, final Map<ResourceLocation, ProcessFile<I>> before) {
        for (final ResourceLocation at : file.at()) {
            if (!stations.containsKey(at)) return Optional.of("at: no station file " + at + " has loaded");
            final Optional<String> why = Checks.at(file.process(), stations.get(at).station());
            if (why.isPresent()) return why.map(w -> "at " + at + ": " + w);
            for (final Map.Entry<ResourceLocation, ProcessFile<I>> other : before.entrySet()) {
                if (!other.getValue().at().contains(at)) continue;
                if (file.takes().isEmpty() || other.getValue().takes().isEmpty()) return Optional.of("at " + at + ": " + (file.takes().isEmpty() ? "it" : other.getKey()) + " starts by itself in every empty slot, which leaves none for " + (file.takes().isEmpty() ? other.getKey() : "this"));
                if (file.takes().equals(other.getValue().takes())) return Optional.of("takes: " + file.takes().get() + " starts " + other.getKey() + " at " + at + " already");
            }
        }
        return Optional.empty();
    }

    private static <I, F> Optional<String> ends(final ResourceLocation id, final ProcessFile<I> file, final Function<JsonElement, DataResult<F>> outcome, final Map<End, F> into) {
        for (final Stage<Yield<I>> stage : file.process().stages()) {
            for (final Fit fit : Fit.values()) {
                if (!(stage.lift().get(fit) instanceof Lift.Gives<Yield<I>> g) || g.thing().run().isEmpty()) continue;
                final DataResult<F> read = outcome.apply(g.thing().run().get());
                if (read.isError()) return Optional.of("stage " + stage.name() + ": lift: " + fit.name().toLowerCase(java.util.Locale.ROOT) + ": run: " + read.error().orElseThrow().message());
                into.put(new End(id, stage.name(), fit), read.getOrThrow());
            }
        }
        return Optional.empty();
    }

    private static <I, L> Optional<String> seen(final ResourceLocation id, final ProcessFile<I> file, final Function<JsonElement, DataResult<L>> look, final Map<Seen, L> into) {
        for (final Map.Entry<String, JsonElement> e : new TreeMap<>(file.looks()).entrySet()) {
            final DataResult<L> read = look.apply(e.getValue());
            if (read.isError()) return Optional.of("stage " + e.getKey() + ": look: " + read.error().orElseThrow().message());
            into.put(new Seen(id, e.getKey()), read.getOrThrow());
        }
        return Optional.empty();
    }

    /** One file: its conditions, its format, then the rest; empty where a condition does not hold. */
    private static <T> DataResult<Optional<T>> one(final JsonElement json, final ResourceLocation id, final DataFormat format, final Codec<T> codec, final Predicate<JsonObject> holds) {
        if (!json.isJsonObject()) return DataResult.error(() -> "the file is not a JSON object");
        final JsonObject rest = json.getAsJsonObject().deepCopy();
        if (rest.has(CONDITIONS)) {
            try {
                if (!holds.test(rest)) return DataResult.success(Optional.empty());
            } catch (final RuntimeException ex) {
                return DataResult.error(() -> CONDITIONS + ": " + ex.getMessage());
            }
            rest.remove(CONDITIONS);
        }
        final DataResult<Integer> version = format.check(rest, id);
        rest.remove(DataFormat.KEY);
        return version.flatMap(v -> codec.parse(JsonOps.INSTANCE, rest)).map(Optional::of);
    }

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath("handandhearth", path);
    }
}
