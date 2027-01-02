package dev.acemagex.anneal.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.anneal.rules.Bloomery;
import dev.acemagex.anneal.rules.Fire;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.anneal.rules.Smelt;
import dev.acemagex.heddle.api.DataFormat;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.minecraft.resources.ResourceLocation;

/** Every metal, work, fire, bath, bloomery, charge and fuel that loaded: what a client is sent too, so both sides work a temperature out alike. */
public record Definitions<I>(Map<ResourceLocation, Metal> metals, Map<ResourceLocation, WorkFile<I>> works, Map<ResourceLocation, Fire> fires,
        Map<ResourceLocation, BathFile> baths, Map<ResourceLocation, Bloomery> bloomeries, Map<ResourceLocation, ChargeFile<I>> charges,
        Map<ResourceLocation, FuelFile<I>> fuels) {

    public static final String METALS = "anneal/metal";
    public static final String WORKS = "anneal/work";
    public static final String FIRES = "anneal/fire";
    public static final String BATHS = "anneal/bath";
    public static final String BLOOMERIES = "anneal/bloomery";
    public static final String CHARGES = "anneal/charge";
    public static final String FUELS = "anneal/fuel";
    /** NeoForge's own key: a file, or a work's {@code finish}, whose conditions do not hold is passed over in silence. */
    public static final String CONDITIONS = "neoforge:conditions";

    private static final DataFormat METAL = DataFormat.builder(id("metal"), 1).build();
    private static final DataFormat WORK = DataFormat.builder(id("work"), 1).build();
    private static final DataFormat FIRE = DataFormat.builder(id("fire"), 1).build();
    private static final DataFormat BATH = DataFormat.builder(id("bath"), 1).build();
    private static final DataFormat BLOOMERY = DataFormat.builder(id("bloomery"), 1).build();
    private static final DataFormat CHARGE = DataFormat.builder(id("charge"), 1).build();
    private static final DataFormat FUEL = DataFormat.builder(id("fuel"), 1).build();

    /** The files as they were read, by ID, and a line for each that is no JSON at all. */
    public record Files(Map<ResourceLocation, JsonElement> metals, Map<ResourceLocation, JsonElement> works, Map<ResourceLocation, JsonElement> fires,
            Map<ResourceLocation, JsonElement> baths, Map<ResourceLocation, JsonElement> bloomeries, Map<ResourceLocation, JsonElement> charges,
            Map<ResourceLocation, JsonElement> fuels, List<String> unread) { }

    /** What loaded, with each work's {@code finish}, which only the server runs, and how many files were refused. */
    public record Loaded<I, F>(Definitions<I> definitions, Map<ResourceLocation, F> finishes, int refused) { }

    public Definitions {
        metals = Map.copyOf(metals);
        works = Map.copyOf(works);
        fires = Map.copyOf(fires);
        baths = Map.copyOf(baths);
        bloomeries = Map.copyOf(bloomeries);
        charges = Map.copyOf(charges);
        fuels = Map.copyOf(fuels);
    }

    public static <I> Definitions<I> empty() {
        return new Definitions<>(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
    }

    /** How the whole set is written to a client. */
    public static <I> Codec<Definitions<I>> codec(final Codec<I> items) {
        return RecordCodecBuilder.create(i -> i.group(
                Codec.unboundedMap(ResourceLocation.CODEC, MetalFile.CODEC).fieldOf("metals").forGetter(Definitions::metals),
                Codec.unboundedMap(ResourceLocation.CODEC, WorkFile.codec(items)).fieldOf("works").forGetter(Definitions::works),
                Codec.unboundedMap(ResourceLocation.CODEC, FireFile.CODEC).fieldOf("fires").forGetter(Definitions::fires),
                Codec.unboundedMap(ResourceLocation.CODEC, BathFile.CODEC).fieldOf("baths").forGetter(Definitions::baths),
                Codec.unboundedMap(ResourceLocation.CODEC, BloomeryFile.CODEC).fieldOf("bloomeries").forGetter(Definitions::bloomeries),
                Codec.unboundedMap(ResourceLocation.CODEC, ChargeFile.codec(items)).fieldOf("charges").forGetter(Definitions::charges),
                Codec.unboundedMap(ResourceLocation.CODEC, FuelFile.codec(items)).fieldOf("fuels").forGetter(Definitions::fuels)
        ).apply(i, Definitions::new));
    }

    public Optional<Metal> metalOf(final WorkFile<I> work) {
        return Optional.ofNullable(metals.get(work.metal()));
    }

    /** Every work an item is the blank of, in ID order. */
    public List<ResourceLocation> allOfBlank(final I item) {
        return works.entrySet().stream().filter(e -> e.getValue().blank().equals(item)).map(Map.Entry::getKey).sorted(Comparator.naturalOrder()).toList();
    }

    /**
     * The work an item is the blank of. Where there are several it is the first, and only stands in until a pattern has picked one: their
     * metal and limits are the same, so the piece heats, burns and cracks alike.
     */
    public Optional<ResourceLocation> ofBlank(final I item) {
        return allOfBlank(item).stream().findFirst();
    }

    /** Whether a blank can become several things, so that a pattern has to say which. */
    public boolean forks(final I blank) {
        return allOfBlank(blank).size() > 1;
    }

    /** The work of this blank that the pattern picks, if one does; the only one there is needs no pattern. */
    public Optional<ResourceLocation> chosen(final I blank, final Optional<I> pattern) {
        final List<ResourceLocation> all = allOfBlank(blank);
        return all.size() < 2 ? all.stream().findFirst() : all.stream().filter(id -> pattern.isPresent() && works.get(id).pattern().equals(pattern)).findFirst();
    }

    /** Whether it is still open what a piece becomes: its blank has several works, and no good blow has shaped it yet. */
    public boolean open(final WorkFile<I> work, final int blows) {
        return blows == 0 && forks(work.blank());
    }

    /** Whether an item is the pattern of some work. */
    public boolean isPattern(final I item) {
        return works.values().stream().anyMatch(w -> w.pattern().filter(item::equals).isPresent());
    }

    /** The work a piece of this one goes on with after its last blow, still hot; empty where it is finished then. Of several, the first ({@link #ofBlank}). */
    public Optional<ResourceLocation> next(final WorkFile<I> work) {
        return work.shaping().quench().isPresent() ? Optional.empty() : ofBlank(work.result().item());
    }

    /**
     * Reads every file, the metals first. A file that fails is refused with one line naming it and why, and the rest load.
     *
     * @param stacks how many of an item one stack holds
     * @param finish reads a work's {@code finish}
     * @param holds  whether an object's {@link #CONDITIONS} hold; throws for ones that cannot be read
     * @param log    takes one line for each file refused
     */
    public static <I, F> Loaded<I, F> read(final Files files, final Codec<I> items, final ToIntFunction<I> stacks, final Function<JsonElement, DataResult<F>> finish,
            final Predicate<JsonObject> holds, final Consumer<String> log) {
        final int[] refused = {0};
        final Consumer<String> refuse = line -> {
            refused[0]++;
            log.accept(line);
        };
        files.unread().forEach(refuse);
        final Map<ResourceLocation, Metal> metals = each(wanted(files.metals(), "metal", holds, refuse), METAL, "metal", MetalFile.CODEC, refuse);
        final Map<ResourceLocation, Fire> fires = each(wanted(files.fires(), "fire", holds, refuse), FIRE, "fire", FireFile.CODEC, refuse);
        final Map<ResourceLocation, BathFile> baths = new TreeMap<>();
        final Map<BathFile.Fluid, ResourceLocation> fluids = new HashMap<>();
        each(wanted(files.baths(), "bath", holds, refuse), BATH, "bath", BathFile.CODEC, refuse).forEach((id, bath) -> {
            final ResourceLocation other = fluids.putIfAbsent(bath.fluid(), id);
            if (other == null) baths.put(id, bath);
            else refuse.accept("Anneal: bath file " + id + " refused: fluid: " + bath.fluid() + " is the bath " + other + " already");
        });
        final Map<ResourceLocation, WorkFile<I>> works = new TreeMap<>();
        final Map<ResourceLocation, F> finishes = new HashMap<>();
        for (final Map.Entry<ResourceLocation, JsonElement> e : wanted(files.works(), "work", holds, refuse).entrySet()) {
            final ResourceLocation id = e.getKey();
            final DataResult<Optional<JsonElement>> ends = e.getValue().isJsonObject() && e.getValue().getAsJsonObject().has("finish")
                    ? wanted(e.getValue().getAsJsonObject().get("finish"), holds) : DataResult.success(Optional.empty());
            final DataResult<WorkFile<I>> read = one(e.getValue(), id, WORK, WorkFile.codec(items), "finish").flatMap(w -> {
                if (!metals.containsKey(w.metal())) return DataResult.error(() -> "metal: no metal file " + w.metal() + " has loaded");
                if (w.shaping().quench().isPresent() && !metals.get(w.metal()).hardens()) {
                    return DataResult.error(() -> "quench: no band of the metal " + w.metal() + " has \"hardens\": true, so it could never be finished");
                }
                final Optional<String> shares = works.entrySet().stream().filter(o -> o.getValue().blank().equals(w.blank())).flatMap(o -> shares(w, o.getKey(), o.getValue()).stream()).findFirst();
                if (shares.isPresent()) return DataResult.error(shares::get);
                final int stack = stacks.applyAsInt(w.result().item());
                if (w.result().count() > stack) return DataResult.error(() -> "result: " + w.result().count() + " of " + w.result().item() + ", but a stack of it holds " + stack);
                return DataResult.success(w);
            });
            final DataResult<Optional<F>> end = ends.flatMap(json -> json.isEmpty() ? DataResult.success(Optional.<F>empty()) : finish.apply(json.get()).map(Optional::of))
                    .mapError(why -> "finish: " + why);
            final Optional<String> why = read.isError() ? read.error().map(DataResult.Error::message) : end.error().map(DataResult.Error::message);
            if (why.isPresent()) {
                refuse.accept("Anneal: work file " + id + " refused: " + why.get());
                continue;
            }
            works.put(id, read.getOrThrow());
            end.getOrThrow().ifPresent(f -> finishes.put(id, f));
        }
        for (final ResourceLocation id : List.copyOf(works.keySet())) {
            goesOn(id, works).ifPresent(why -> {
                works.remove(id);
                finishes.remove(id);
                refuse.accept("Anneal: work file " + id + " refused: result: " + why);
            });
        }
        final Map<ResourceLocation, Bloomery> bloomeries = each(wanted(files.bloomeries(), "bloomery", holds, refuse), BLOOMERY, "bloomery", BloomeryFile.CODEC, refuse);
        final Map<ResourceLocation, ChargeFile<I>> charges = new TreeMap<>();
        final Map<ChargeFile.Ore<I>, ResourceLocation> ores = new HashMap<>();
        each(wanted(files.charges(), "charge", holds, refuse), CHARGE, "charge", ChargeFile.codec(items), refuse).forEach((id, charge) -> {
            final Metal metal = metals.get(charge.metal());
            final int stack = charge.ore().is().map(tag -> charge.count(), stacks::applyAsInt);
            final String why = metal == null ? "metal: no metal file " + charge.metal() + " has loaded"
                    : !Smelt.smeltable(metal) ? "metal: " + charge.metal() + " has no colour between its coldest and one that \"burns\": there would be none to hold the flame at"
                    : charge.count() > stack ? "count: " + charge.count() + " of " + charge.ore() + ", but a stack of it holds " + stack + ": no hand could lay a layer"
                    : ores.containsKey(charge.ore()) ? "ore: " + charge.ore() + " is the ore of " + ores.get(charge.ore()) + " already" : null;
            if (why != null) {
                refuse.accept("Anneal: charge file " + id + " refused: " + why);
                return;
            }
            charges.put(id, charge);
            ores.put(charge.ore(), id);
        });
        final Map<ResourceLocation, FuelFile<I>> fuels = new TreeMap<>();
        final Map<ChargeFile.Ore<I>, ResourceLocation> named = new HashMap<>();
        each(wanted(files.fuels(), "fuel", holds, refuse), FUEL, "fuel", FuelFile.codec(items), refuse).forEach((id, fuel) -> {
            final ResourceLocation other = named.putIfAbsent(fuel.fuel(), id);
            if (other == null) fuels.put(id, fuel);
            else refuse.accept("Anneal: fuel file " + id + " refused: fuel: " + fuel.fuel() + " is the fuel of " + other + " already");
        });
        return new Loaded<>(new Definitions<>(metals, works, fires, baths, bloomeries, charges, fuels), Map.copyOf(finishes), refused[0]);
    }

    /** Why a work cannot start from the same blank as another one that has loaded; empty where a pattern tells them apart and nothing else has to. */
    private static <I> Optional<String> shares(final WorkFile<I> work, final ResourceLocation id, final WorkFile<I> other) {
        final String blank = "blank: " + work.blank() + " is the blank of " + id + " already, and ";
        if (work.pattern().isEmpty() || other.pattern().isEmpty()) return Optional.of(blank + "works share one only where each names its \"pattern\"");
        if (work.pattern().equals(other.pattern())) return Optional.of("pattern: " + work.pattern().get() + " is the pattern of " + id + " already, which has the same blank");
        if (work.plate().isPresent() || other.plate().isPresent()) return Optional.of(blank + "a plate shares its blank with no other work");
        // until the pattern has picked one, the piece is heated and can be lost as any of them
        if (!work.metal().equals(other.metal())) return Optional.of(blank + "that one is made of another metal");
        if (!work.shaping().burn().equals(other.shaping().burn())) return Optional.of(blank + "that one has another \"burn\" limit or warning");
        if (!work.shaping().crack().equals(other.shaping().crack())) return Optional.of(blank + "that one has another \"crack\" limit or warning");
        return Optional.empty();
    }

    /** Why the piece a work becomes could not go on with its next one ({@link #next}), whichever a pattern picks; empty where it can, or where it is finished. */
    private static <I> Optional<String> goesOn(final ResourceLocation id, final Map<ResourceLocation, WorkFile<I>> works) {
        final Definitions<I> all = new Definitions<>(Map.of(), works, Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
        final WorkFile<I> work = works.get(id);
        final Optional<ResourceLocation> next = all.next(work);
        if (next.isEmpty()) return Optional.empty();
        final String blank = work.result().item() + " is the blank of " + next.get();
        if (work.result().count() > 1) return Optional.of(blank + ", so one piece makes one, not " + work.result().count());
        if (!works.get(next.get()).metal().equals(work.metal())) return Optional.of(blank + ", which is made of another metal");
        final Set<ResourceLocation> seen = new HashSet<>();
        final Deque<WorkFile<I>> open = new ArrayDeque<>(List.of(work));
        while (!open.isEmpty()) {
            final WorkFile<I> at = open.pop();
            if (at.shaping().quench().isPresent()) continue;
            for (final ResourceLocation then : all.allOfBlank(at.result().item())) {
                if (then.equals(id)) return Optional.of(blank + ", and that leads back here, so it would never be finished");
                if (seen.add(then)) open.push(works.get(then));
            }
        }
        return Optional.empty();
    }

    /** The files whose conditions hold, in ID order. */
    private static Map<ResourceLocation, JsonElement> wanted(final Map<ResourceLocation, JsonElement> files, final String kind, final Predicate<JsonObject> holds,
            final Consumer<String> refuse) {
        final Map<ResourceLocation, JsonElement> out = new TreeMap<>();
        for (final Map.Entry<ResourceLocation, JsonElement> e : new TreeMap<>(files).entrySet()) {
            final DataResult<Optional<JsonElement>> file = wanted(e.getValue(), holds);
            file.result().flatMap(f -> f).ifPresent(f -> out.put(e.getKey(), f));
            file.error().ifPresent(why -> refuse.accept("Anneal: " + kind + " file " + e.getKey() + " refused: " + why.message()));
        }
        return out;
    }

    /** The same without its conditions, when they hold; empty when they do not. */
    private static DataResult<Optional<JsonElement>> wanted(final JsonElement json, final Predicate<JsonObject> holds) {
        if (!json.isJsonObject() || !json.getAsJsonObject().has(CONDITIONS)) return DataResult.success(Optional.of(json));
        try {
            if (!holds.test(json.getAsJsonObject())) return DataResult.success(Optional.empty());
        } catch (final RuntimeException ex) {
            return DataResult.error(() -> CONDITIONS + ": " + ex.getMessage());
        }
        final JsonObject rest = json.getAsJsonObject().deepCopy();
        rest.remove(CONDITIONS);
        return DataResult.success(Optional.of(rest));
    }

    private static <T> Map<ResourceLocation, T> each(final Map<ResourceLocation, JsonElement> files, final DataFormat format, final String kind,
            final Codec<T> codec, final Consumer<String> refuse) {
        final Map<ResourceLocation, T> out = new TreeMap<>();
        for (final Map.Entry<ResourceLocation, JsonElement> e : new TreeMap<>(files).entrySet()) {
            final DataResult<T> read = one(e.getValue(), e.getKey(), format, codec);
            read.result().ifPresent(v -> out.put(e.getKey(), v));
            read.error().ifPresent(why -> refuse.accept("Anneal: " + kind + " file " + e.getKey() + " refused: " + why.message()));
        }
        return out;
    }

    /** One file: its format, then the rest with the keys read elsewhere taken out. */
    private static <T> DataResult<T> one(final JsonElement json, final ResourceLocation id, final DataFormat format, final Codec<T> codec, final String... elsewhere) {
        if (!json.isJsonObject()) return DataResult.error(() -> "the file is not a JSON object");
        final JsonObject rest = json.getAsJsonObject().deepCopy();
        final DataResult<Integer> version = format.check(rest, id);
        rest.remove(DataFormat.KEY);
        for (final String key : elsewhere) rest.remove(key);
        return version.flatMap(v -> codec.parse(JsonOps.INSTANCE, rest));
    }

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath("anneal", path);
    }
}
