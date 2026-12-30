package dev.acemagex.qualia.look;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.value.QualiaValues;
import dev.acemagex.qualia.value.Values;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.IntPredicate;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * L9's item properties as pure values (suite/qualia/docs/look-overlays-and-items.md): one per item quale, named by its ID, reading the
 * stack's value as the shape reads it; one per declared label, {@code <quale id>/<label>}, 1 or 0. Negative infinity,
 * what the game reads for a property nobody registered, when there is no answer, so no override matches. Internal.
 */
public final class ItemPropertyValues {

    /** No answer: the plain model. */
    public static final float NONE = Float.NEGATIVE_INFINITY;

    private ItemPropertyValues() {
    }

    /** A property: its name, its quale, and the label it tests (empty for the quale's own reading). */
    public record Property(ResourceLocation id, ResourceLocation quale, Optional<String> label) {
    }

    /**
     * The properties a set of qualia gives, in the given order. A shape offering the {@code has} test also gets one
     * property per {@link dev.acemagex.qualia.api.Shape#namedValues()} entry, named from what a file writes
     * ({@link dev.acemagex.qualia.api.Shape#written(int)}, never {@code display}); a name that is not a valid resource
     * path is skipped and named in {@code skipped} (logged once by the caller).
     */
    public static List<Property> properties(final Iterable<Quale> qualia, final List<String> skipped) {
        final List<Property> out = new ArrayList<>();
        for (final Quale q : qualia) {
            if (!q.carries(Carrier.ITEM)) continue;
            out.add(new Property(q.id(), q.id(), Optional.empty()));
            if (q.shape().tests().contains("has")) {
                for (final int value : q.shape().namedValues()) {
                    final JsonElement written = q.shape().written(value);
                    final String label = writtenName(written);
                    final ResourceLocation id = label == null || label.isEmpty() ? null
                            : ResourceLocation.tryBuild(q.id().getNamespace(), q.id().getPath() + "/" + label);
                    if (id == null) skipped.add(q.id() + "/" + (label != null ? label : String.valueOf(written)));
                    else out.add(new Property(id, q.id(), Optional.of(label)));
                }
            }
        }
        return out;
    }

    /**
     * A single written name from {@code Shape.written(value)}: a primitive's text, or the lone primitive in a
     * one-element array (how {@code qualia:labels} writes one label); null for anything else.
     */
    @Nullable
    private static String writtenName(@Nullable final JsonElement written) {
        if (written == null) return null;
        if (written.isJsonPrimitive()) return written.getAsString();
        if (written.isJsonArray()) {
            final JsonArray a = written.getAsJsonArray();
            if (a.size() == 1 && a.get(0).isJsonPrimitive()) return a.get(0).getAsString();
        }
        return null;
    }

    /**
     * A property's value for a stack's values.
     *
     * @param quale the property's quale as the client declares it now, or empty (an undeclared quale)
     */
    public static float value(final Property property, final Optional<Quale> quale, @Nullable final QualiaValues values) {
        if (quale.isEmpty() || !quale.get().carries(Carrier.ITEM)) return NONE;
        final Quale q = quale.get();
        final int stored = Values.read(values, q);
        if (property.label().isEmpty()) return (float) q.shape().read(stored);
        final DataResult<IntPredicate> has = q.shape().test("has", new JsonPrimitive(property.label().get()));
        if (has.error().isPresent()) return NONE;
        return has.getOrThrow().test(stored) ? 1.0f : 0.0f;
    }
}
