package dev.acemagex.handandhearth.data;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

/** One item, or every item of a tag, which a file writes with a {@code #}. */
public record What<I>(Either<I, ResourceLocation> is) {

    static <I> Codec<What<I>> codec(final Codec<I> items) {
        final Codec<ResourceLocation> tag = Codec.STRING.<ResourceLocation>comapFlatMap(s -> ResourceLocation.read(s.substring(1)), id -> "#" + id)
                .validate(id -> id.getPath().isEmpty() ? DataResult.error(() -> "it names no tag") : DataResult.success(id));
        final Predicate<Dynamic<?>> hash = d -> d.asString().result().filter(s -> s.startsWith("#")).isPresent();
        return Strict.either(hash, tag, items).xmap(e -> new What<>(e.swap()), w -> w.is().swap());
    }

    boolean by(final I item, final Predicate<ResourceLocation> inTag) {
        return is.map(item::equals, inTag::test);
    }

    /** Whether it names the item itself: that goes before a tag. */
    boolean one() {
        return is.left().isPresent();
    }

    @Override
    public String toString() {
        return is.map(String::valueOf, tag -> "#" + tag);
    }
}
