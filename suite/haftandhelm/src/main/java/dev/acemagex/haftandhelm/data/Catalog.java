package dev.acemagex.haftandhelm.data;

import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Every part, tool, mend and cause of one load, read together. Never changes; a reload makes a new one. */
public final class Catalog {

    public static final Catalog EMPTY = new Catalog(Map.of(), Map.of(), Map.of(), List.of(), Map.of());

    /**
     * The raw files of one load, by kind and then by file ID.
     *
     * @param unread each file that is no JSON at all ({@code tool mypack:pick}) and why
     */
    public record Files(Map<ResourceLocation, JsonElement> parts, Map<ResourceLocation, JsonElement> tools, Map<ResourceLocation, JsonElement> mends,
            Map<ResourceLocation, JsonElement> causes, Map<String, String> unread) { }

    private final Map<ResourceLocation, Part> parts;
    private final Map<ResourceLocation, Tool> tools;
    private final Map<ResourceLocation, Tool> byItem;
    private final Map<ResourceLocation, Mend> mends;
    private final Map<String, String> marks;
    private final Map<Cause.On, List<Cause>> causes;
    private final Map<String, String> refused;

    private Catalog(final Map<ResourceLocation, Part> parts, final Map<ResourceLocation, Tool> tools, final Map<ResourceLocation, Mend> mends,
            final List<Cause> causes, final Map<String, String> refused) {
        this.parts = Collections.unmodifiableMap(parts);
        this.tools = Collections.unmodifiableMap(tools);
        this.byItem = new TreeMap<>();
        for (final Tool t : tools.values()) for (final ResourceLocation item : t.items()) byItem.put(item, t);
        this.mends = Collections.unmodifiableMap(mends);
        this.marks = new TreeMap<>();
        for (final Mend m : mends.values()) m.mark().ifPresent(k -> marks.putIfAbsent(k.id(), k.name()));
        this.causes = new EnumMap<>(Cause.On.class);
        for (final Cause c : causes) this.causes.computeIfAbsent(c.on(), k -> new ArrayList<>()).add(c);
        this.refused = Collections.unmodifiableMap(refused);
    }

    /**
     * Reads parts, then tools and mends against them, then causes against the tools. A file that cannot be used is left out and the rest load.
     *
     * @param log takes each refusal and each warning, as the log should show it
     */
    public static Catalog read(final Files files, final ReadEnv env, final Consumer<String> log) {
        final Map<String, String> refused = new TreeMap<>(files.unread());
        refused.forEach((file, why) -> log.accept("refused " + file + ": " + why));
        final Map<ResourceLocation, Part> parts = each("part", files.parts(), refused, log, (id, json) -> Readers.part(id, json, env));
        final Map<ResourceLocation, Tool> tools = new TreeMap<>();
        final Map<ResourceLocation, ResourceLocation> taken = new TreeMap<>();
        each("tool", files.tools(), refused, log, (id, json) -> {
            final Tool t = Readers.tool(id, json, parts, env, w -> log.accept("tool " + id + ": " + w));
            for (final ResourceLocation item : t.items()) {
                if (taken.containsKey(item)) throw new Json.Refusal("items: " + item + " already belongs to the tool file " + taken.get(item));
            }
            t.items().forEach(item -> taken.put(item, id));
            tools.put(id, t);
            return t;
        });
        final Map<ResourceLocation, Mend> mends = each("mend", files.mends(), refused, log, (id, json) -> Readers.mend(id, json, parts, env, w -> log.accept("mend " + id + ": " + w)));
        final Map<ResourceLocation, Cause> causes = each("cause", files.causes(), refused, log,
                (id, json) -> Readers.cause(id, json, tools, env, w -> log.accept("cause " + id + ": " + w)));
        return new Catalog(parts, tools, mends, List.copyOf(causes.values()), refused);
    }

    private static <T> Map<ResourceLocation, T> each(final String kind, final Map<ResourceLocation, JsonElement> files, final Map<String, String> refused,
            final Consumer<String> log, final BiFunction<ResourceLocation, JsonElement, T> read) {
        final Map<ResourceLocation, T> out = new TreeMap<>();
        for (final Map.Entry<ResourceLocation, JsonElement> e : new TreeMap<>(files).entrySet()) {
            final String file = kind + " " + e.getKey();
            try {
                out.put(e.getKey(), read.apply(e.getKey(), e.getValue()));
            } catch (final Json.Refusal r) {
                refused.put(file, r.getMessage());
                log.accept("refused " + file + ": " + r.getMessage());
            }
        }
        return out;
    }

    public Map<ResourceLocation, Part> parts() {
        return parts;
    }

    public Map<ResourceLocation, Tool> tools() {
        return tools;
    }

    public Optional<Tool> toolOf(final ResourceLocation item) {
        return Optional.ofNullable(byItem.get(item));
    }

    public Optional<Tool> toolOf(final ItemStack stack) {
        return toolOf(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    public Map<ResourceLocation, Mend> mends() {
        return mends;
    }

    /** The words of a mark, or its bare name when no mend leaves it any more. */
    public String markName(final String mark) {
        return marks.getOrDefault(mark, mark);
    }

    public int causes() {
        return causes.values().stream().mapToInt(List::size).sum();
    }

    public List<Cause> causes(final Cause.On on) {
        return causes.getOrDefault(on, List.of());
    }

    /** Each file left out ({@code tool mypack:pick}) and why. */
    public Map<String, String> refused() {
        return refused;
    }
}
