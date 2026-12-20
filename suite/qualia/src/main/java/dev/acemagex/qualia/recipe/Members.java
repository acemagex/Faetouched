package dev.acemagex.qualia.recipe;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

/**
 * The items or fluids an ingredient takes (0.8.0): IDs and {@code #tags}, as written. Read through the game's static
 * registry, not the game's holder-set codec, whose tag form needs registry access through the data format: KubeJS
 * parses a script's object with plain {@code JavaOps}. A tag is read when asked (at every test, and when examples are
 * first built), never when a recipe is read.
 *
 * @param entries each an ID's holder or a tag key, in the order written
 */
public record Members<T>(Registry<T> registry, List<Either<TagKey<T>, Holder<T>>> entries) {

    public Members {
        if (entries.isEmpty()) throw new IllegalArgumentException("an ingredient names at least one item, fluid or tag");
        entries = List.copyOf(entries);
    }

    /** Whether a thing (by its holder) is one of the entries, a tag read now. */
    public boolean contains(final Holder<T> holder) {
        for (final Either<TagKey<T>, Holder<T>> e : entries) {
            final boolean hit = e.map(holder::is, h -> h.value() == holder.value());
            if (hit) return true;
        }
        return false;
    }

    /** The members now, in order, each once; empty when every entry is an empty tag. */
    public List<Holder<T>> now() {
        final Set<Holder<T>> out = new LinkedHashSet<>();
        for (final Either<TagKey<T>, Holder<T>> e : entries) {
            e.ifLeft(tag -> registry.getTag(tag).ifPresent(set -> set.forEach(out::add)));
            e.ifRight(out::add);
        }
        return new ArrayList<>(out);
    }

    /** The first tag written, for the empty-tag stand-in's name. */
    public Optional<TagKey<T>> firstTag() {
        for (final Either<TagKey<T>, Holder<T>> e : entries) if (e.left().isPresent()) return e.left();
        return Optional.empty();
    }

    /** As written: one ID or {@code #tag}, or a list of them. An unknown ID is refused; a tag is not checked. */
    public static <T> Codec<Members<T>> codec(final Registry<T> registry) {
        final Codec<Either<TagKey<T>, Holder<T>>> one = Codec.STRING.flatXmap(s -> entry(registry, s), e -> DataResult.success(written(registry, e)));
        return Codec.either(one.listOf(), one).flatXmap(
                e -> e.map(l -> l.isEmpty() ? DataResult.error(() -> "an ingredient names at least one item, fluid or tag") : DataResult.success(new Members<>(registry, l)),
                        x -> DataResult.success(new Members<>(registry, List.of(x)))),
                m -> DataResult.success(m.entries().size() == 1 ? Either.right(m.entries().get(0)) : Either.left(m.entries())));
    }

    /** As written, one string per entry, for the network form. */
    public List<String> written() {
        return writtenAll();
    }

    /** Reads entries as written (the network form); an unknown ID fails. */
    public static <T> DataResult<Members<T>> read(final Registry<T> registry, final List<String> written) {
        final List<Either<TagKey<T>, Holder<T>>> out = new ArrayList<>(written.size());
        for (final String s : written) {
            final DataResult<Either<TagKey<T>, Holder<T>>> e = entry(registry, s);
            if (e.error().isPresent()) return e.map(x -> null);
            out.add(e.getOrThrow());
        }
        if (out.isEmpty()) return DataResult.error(() -> "an ingredient names at least one item, fluid or tag");
        return DataResult.success(new Members<>(registry, out));
    }

    private static <T> DataResult<Either<TagKey<T>, Holder<T>>> entry(final Registry<T> registry, final String s) {
        if (s.startsWith("#")) {
            final ResourceLocation id = ResourceLocation.tryParse(s.substring(1));
            if (id == null) return DataResult.error(() -> "not a tag: " + s);
            return DataResult.success(Either.left(TagKey.create(registry.key(), id)));
        }
        final ResourceLocation id = ResourceLocation.tryParse(s);
        if (id == null) return DataResult.error(() -> "not an ID: " + s);
        final Optional<Holder.Reference<T>> h = registry.getHolder(ResourceKey.create(registry.key(), id));
        if (h.isEmpty()) return DataResult.error(() -> "no such entry in " + registry.key().location() + ": " + s);
        return DataResult.success(Either.right(h.get()));
    }

    private static <T> String written(final Registry<T> registry, final Either<TagKey<T>, Holder<T>> e) {
        return e.map(tag -> "#" + tag.location(), h -> h.unwrapKey().map(k -> k.location().toString()).orElseGet(() -> String.valueOf(registry.getKey(h.value()))));
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof Members<?> m && m.registry == registry && writtenAll().equals(m.writtenAll());
    }

    @Override
    public int hashCode() {
        return writtenAll().hashCode();
    }

    private List<String> writtenAll() {
        final List<String> out = new ArrayList<>(entries.size());
        for (final Either<TagKey<T>, Holder<T>> e : entries) out.add(written(registry, e));
        return out;
    }
}
