package dev.acemagex.anneal.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.anneal.rules.Fire;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.heddle.api.DataFormat;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

/** Every metal, work and fire that loaded: what a client is sent too, so both sides work a temperature out alike. */
public record Definitions<I>(Map<ResourceLocation, Metal> metals, Map<ResourceLocation, WorkFile<I>> works, Map<ResourceLocation, Fire> fires) {

    public static final String METALS = "anneal/metal";
    public static final String WORKS = "anneal/work";
    public static final String FIRES = "anneal/fire";

    private static final DataFormat METAL = DataFormat.builder(id("metal"), 1).build();
    private static final DataFormat WORK = DataFormat.builder(id("work"), 1).build();
    private static final DataFormat FIRE = DataFormat.builder(id("fire"), 1).build();

    /** A folder's files as they were read, by ID. */
    public record Files(Map<ResourceLocation, JsonElement> metals, Map<ResourceLocation, JsonElement> works, Map<ResourceLocation, JsonElement> fires) { }

    /** What loaded, with each work's {@code finish}, which only the server runs, and how many files were refused. */
    public record Loaded<I, F>(Definitions<I> definitions, Map<ResourceLocation, F> finishes, int refused) { }

    public Definitions {
        metals = Map.copyOf(metals);
        works = Map.copyOf(works);
        fires = Map.copyOf(fires);
    }

    public static <I> Definitions<I> empty() {
        return new Definitions<>(Map.of(), Map.of(), Map.of());
    }

    /** How the whole set is written to a client. */
    public static <I> Codec<Definitions<I>> codec(final Codec<I> items) {
        return RecordCodecBuilder.create(i -> i.group(
                Codec.unboundedMap(ResourceLocation.CODEC, MetalFile.CODEC).fieldOf("metals").forGetter(Definitions::metals),
                Codec.unboundedMap(ResourceLocation.CODEC, WorkFile.codec(items)).fieldOf("works").forGetter(Definitions::works),
                Codec.unboundedMap(ResourceLocation.CODEC, FireFile.CODEC).fieldOf("fires").forGetter(Definitions::fires)
        ).apply(i, Definitions::new));
    }

    public Optional<Metal> metalOf(final WorkFile<I> work) {
        return Optional.ofNullable(metals.get(work.metal()));
    }

    /** The work an item is the blank of. */
    public Optional<ResourceLocation> ofBlank(final I item) {
        return works.entrySet().stream().filter(e -> e.getValue().blank().equals(item)).map(Map.Entry::getKey).findFirst();
    }

    /**
     * Reads every file, the metals first. A file that fails is refused with one line naming it and why, and the rest load.
     *
     * @param finish reads a work's {@code finish}
     * @param log    takes one line for each file refused
     */
    public static <I, F> Loaded<I, F> read(final Files files, final Codec<I> items, final Function<JsonElement, DataResult<F>> finish, final Consumer<String> log) {
        final int[] refused = {0};
        final Consumer<String> refuse = line -> {
            refused[0]++;
            log.accept(line);
        };
        final Map<ResourceLocation, Metal> metals = each(files.metals(), METAL, "metal", MetalFile.CODEC, refuse);
        final Map<ResourceLocation, Fire> fires = each(files.fires(), FIRE, "fire", FireFile.CODEC, refuse);
        final Map<ResourceLocation, WorkFile<I>> works = new TreeMap<>();
        final Map<ResourceLocation, F> finishes = new HashMap<>();
        final Map<I, ResourceLocation> blanks = new HashMap<>();
        for (final Map.Entry<ResourceLocation, JsonElement> e : new TreeMap<>(files.works()).entrySet()) {
            final ResourceLocation id = e.getKey();
            final JsonElement ends = e.getValue().isJsonObject() ? e.getValue().getAsJsonObject().get("finish") : null;
            final DataResult<WorkFile<I>> read = one(e.getValue(), id, WORK, WorkFile.codec(items), "finish").flatMap(w -> {
                if (!metals.containsKey(w.metal())) return DataResult.error(() -> "metal: no metal file " + w.metal() + " has loaded");
                if (blanks.containsKey(w.blank())) return DataResult.error(() -> "blank: " + w.blank() + " is the blank of " + blanks.get(w.blank()) + " already");
                return DataResult.success(w);
            });
            final DataResult<Optional<F>> end = ends == null ? DataResult.success(Optional.empty())
                    : finish.apply(ends).<Optional<F>>map(Optional::of).mapError(why -> "finish: " + why);
            final Optional<String> why = read.isError() ? read.error().map(DataResult.Error::message) : end.error().map(DataResult.Error::message);
            if (why.isPresent()) {
                refuse.accept("Anneal: work file " + id + " refused: " + why.get());
                continue;
            }
            final WorkFile<I> work = read.getOrThrow();
            works.put(id, work);
            blanks.put(work.blank(), id);
            end.getOrThrow().ifPresent(f -> finishes.put(id, f));
        }
        return new Loaded<>(new Definitions<>(metals, works, fires), Map.copyOf(finishes), refused[0]);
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
