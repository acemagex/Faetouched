package dev.acemagex.qualia.effect;

import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;

/**
 * One side's loaded effect files: on the server what the reload listener accepted, on a client the item files the
 * {@code qualia:effect_files} channel carried. Files are matched to entity types and items lazily, the maps cleared
 * when tags change, since tags are bound only after every reload listener has run.
 */
public final class EffectFiles {

    /** What a load gave: the accepted files in ID order, and each refused file with its reason. */
    public record Loaded(List<EffectFile> files, Map<ResourceLocation, String> refused) {
        public static final Loaded EMPTY = new Loaded(List.of(), Map.of());

        public Loaded {
            files = List.copyOf(files);
            refused = Map.copyOf(refused);
        }
    }

    private volatile Loaded loaded = Loaded.EMPTY;
    private final Map<EntityType<?>, List<EffectFile>> byEntity = new ConcurrentHashMap<>();
    private final Map<Item, List<EffectFile>> byItem = new ConcurrentHashMap<>();

    /** Reads every file of a load, sorted by ID. */
    public static Loaded load(final Map<ResourceLocation, JsonElement> files, final EffectReader reader) {
        final List<EffectFile> accepted = new ArrayList<>();
        final Map<ResourceLocation, String> refused = new TreeMap<>();
        new TreeMap<>(files).forEach((id, json) -> {
            final DataResult<EffectFile> r = reader.read(id, EffectReader.fileOf(id), json);
            r.error().ifPresent(e -> refused.put(id, e.message()));
            r.result().ifPresent(accepted::add);
        });
        accepted.sort(Comparator.comparing(EffectFile::id));
        return new Loaded(accepted, refused);
    }

    public Loaded loaded() {
        return loaded;
    }

    public void set(final Loaded l) {
        loaded = l;
        tagsChanged();
    }

    public void clear() {
        set(Loaded.EMPTY);
    }

    public void tagsChanged() {
        byEntity.clear();
        byItem.clear();
    }

    /** The entity files that name this type, by ID or tag. */
    public List<EffectFile> forEntity(final EntityType<?> type) {
        return byEntity.computeIfAbsent(type, t -> {
            final ResourceLocation key = BuiltInRegistries.ENTITY_TYPE.getKey(t);
            final List<EffectFile> out = new ArrayList<>();
            for (final EffectFile f : loaded.files()) {
                if (f.onItems()) continue;
                if (f.types().contains(key) || f.tags().stream().anyMatch(tag -> t.is(TagKey.create(Registries.ENTITY_TYPE, tag)))) out.add(f);
            }
            return List.copyOf(out);
        });
    }

    /** The item files that name this item, by ID or tag. */
    @SuppressWarnings("deprecation")
    public List<EffectFile> forItem(final Item item) {
        return byItem.computeIfAbsent(item, it -> {
            final ResourceLocation key = BuiltInRegistries.ITEM.getKey(it);
            final List<EffectFile> out = new ArrayList<>();
            for (final EffectFile f : loaded.files()) {
                if (!f.onItems()) continue;
                if (f.types().contains(key) || f.tags().stream().anyMatch(tag -> it.builtInRegistryHolder().is(TagKey.create(Registries.ITEM, tag)))) out.add(f);
            }
            return List.copyOf(out);
        });
    }

    /** Whether any loaded file drives this quale. */
    public boolean drives(final ResourceLocation quale) {
        for (final EffectFile f : loaded.files()) if (f.quale().equals(quale)) return true;
        return false;
    }
}
