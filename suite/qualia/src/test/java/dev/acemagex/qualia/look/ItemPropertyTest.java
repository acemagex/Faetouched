package dev.acemagex.qualia.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.Combining;
import dev.acemagex.qualia.api.Portion;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.Shape;
import dev.acemagex.qualia.value.QualiaValues;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.IntPredicate;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** L9's item property values, with no game (suite/qualia/docs/look-overlays-and-items.md). */
class ItemPropertyTest {

    static final Quale PURITY = TestQualia.quale("m:purity", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"default\":20}");
    static final Quale GRADE = TestQualia.quale("m:grade", "{\"format\":1,\"shape\":{\"type\":\"levels\",\"steps\":[\"low\",\"mid\",\"high\"]},\"carriers\":[\"item\"]}");
    static final Quale MARKS = TestQualia.quale("m:marks", "{\"format\":1,\"shape\":{\"type\":\"labels\",\"labels\":[\"runed\",\"gilt\"]},\"carriers\":[\"item\"]}");
    static final Quale COAT = TestQualia.quale("m:coat", "{\"format\":1,\"shape\":{\"type\":\"labels\",\"labels\":[\"silver\"]},\"carriers\":[\"entity\"]}");

    static ItemPropertyValues.Property prop(final String id) {
        final List<String> skipped = new ArrayList<>();
        for (final ItemPropertyValues.Property p : ItemPropertyValues.properties(List.of(PURITY, GRADE, MARKS, COAT), skipped)) if (p.id().toString().equals(id)) return p;
        throw new AssertionError("no property " + id);
    }

    @Test
    void onePropertyPerItemQualeAndPerLabel() {
        final List<String> skipped = new ArrayList<>();
        final List<String> ids = ItemPropertyValues.properties(List.of(PURITY, GRADE, MARKS, COAT), skipped).stream().map(p -> p.id().toString()).toList();
        assertEquals(List.of("m:purity", "m:grade", "m:marks", "m:marks/runed", "m:marks/gilt"), ids);
        assertTrue(skipped.isEmpty());
    }

    @Test
    void eachShapesReading() {
        assertEquals(95.0f, ItemPropertyValues.value(prop("m:purity"), Optional.of(PURITY), QualiaValues.of(Map.of(PURITY.id(), 95))));
        assertEquals(2.0f, ItemPropertyValues.value(prop("m:grade"), Optional.of(GRADE), QualiaValues.of(Map.of(GRADE.id(), 2))));
        // a label set reads its size; each label is 1 or 0
        final QualiaValues gilt = QualiaValues.of(Map.of(MARKS.id(), 2));
        assertEquals(1.0f, ItemPropertyValues.value(prop("m:marks"), Optional.of(MARKS), gilt));
        assertEquals(0.0f, ItemPropertyValues.value(prop("m:marks/runed"), Optional.of(MARKS), gilt));
        assertEquals(1.0f, ItemPropertyValues.value(prop("m:marks/gilt"), Optional.of(MARKS), gilt));
    }

    @Test
    void theDefaultWhenNoneIsStored() {
        assertEquals(20.0f, ItemPropertyValues.value(prop("m:purity"), Optional.of(PURITY), null));
    }

    @Test
    void anUndeclaredQualeReadsNegativeInfinity() {
        assertEquals(ItemPropertyValues.NONE, ItemPropertyValues.value(prop("m:purity"), Optional.empty(), null));
        assertEquals(ItemPropertyValues.NONE, ItemPropertyValues.value(prop("m:purity"), Optional.of(COAT), null));
    }

    /**
     * Proves {@link ItemPropertyValues} works against {@link Shape#namedValues()} and {@link Shape#written(int)}
     * without casting to {@code LabelsShape} and without reading {@link Shape#display}: a stand-in shape offering
     * {@code has} and named values gets properties named from its written forms (both primitive and single-element
     * array), reads them through {@code has}, and skips values whose written form is not a valid resource path
     * (B-114, H7).
     */
    @Test
    void anyShapeWithHasAndNamedValuesGetsPropertiesFromWrittenForm() {
        final Shape custom = new Shape() {
            @Override public ResourceLocation type() { return TestQualia.id("test:tags"); }
            @Override public JsonObject settings() { return new JsonObject(); }
            @Override public int min() { return 0; }
            @Override public int max() { return 31; }
            @Override public boolean ordered() { return false; }
            @Override public double read(final int stored) { return Integer.bitCount(stored); }
            @Override public OptionalInt fromNumber(final double number) { return OptionalInt.empty(); }
            @Override public OptionalInt fromScore(final double score) { return OptionalInt.empty(); }
            @Override public Set<String> combines() { return Set.of(); }
            @Override public int combine(final Combining combining, final List<Portion> portions) {
                throw new IllegalArgumentException("no combine");
            }
            @Override public Component display(final ResourceLocation quale, final int stored) {
                // Intentionally not valid resource paths and distinct from written(): proves properties never use display.
                return switch (stored) {
                    case 1 -> Component.translatable("test.tags.ALPHA_DISPLAY");
                    case 2 -> Component.literal("Beta Display");
                    default -> Component.literal("Other " + stored);
                };
            }
            @Override public DataResult<Integer> parse(final JsonElement written) {
                if (written != null && written.isJsonPrimitive() && written.getAsJsonPrimitive().isString()) {
                    return switch (written.getAsString()) {
                        case "alpha" -> DataResult.success(1);
                        case "beta" -> DataResult.success(2);
                        default -> DataResult.error(() -> "unknown: " + written);
                    };
                }
                return DataResult.error(() -> "not a tag: " + written);
            }
            @Override public JsonElement written(final int stored) {
                if (stored == 1) return new JsonPrimitive("alpha");
                if (stored == 2) {
                    final JsonArray one = new JsonArray();
                    one.add(new JsonPrimitive("beta"));
                    return one;
                }
                if (stored == 4) return new JsonPrimitive("Bad Label!");
                if (stored == 8) return new JsonPrimitive("");
                final JsonArray two = new JsonArray();
                two.add(new JsonPrimitive("x"));
                two.add(new JsonPrimitive("y"));
                return two;
            }
            @Override public List<Integer> namedValues() {
                return List.of(1, 2, 4, 8, 16);
            }
            @Override public Set<String> tests() {
                return Set.of("exactly", "has");
            }
            @Override public DataResult<IntPredicate> test(final String name, final JsonElement written) {
                if ("has".equals(name)) {
                    return parse(written).map(bit -> (IntPredicate) v -> (v & bit) == bit);
                }
                return Shape.super.test(name, written);
            }
        };
        final Quale q = new Quale(TestQualia.id("m:tags"), custom, 0, Set.of(Carrier.ITEM), Optional.empty(),
                Component.literal("Tags"), Optional.empty(), List.of(), new JsonObject());

        final List<String> skipped = new ArrayList<>();
        final List<ItemPropertyValues.Property> props = ItemPropertyValues.properties(List.of(q), skipped);
        assertEquals(List.of("m:tags", "m:tags/alpha", "m:tags/beta"), props.stream().map(p -> p.id().toString()).toList());
        assertEquals(List.of("m:tags/Bad Label!", "m:tags/", "m:tags/[\"x\",\"y\"]"), skipped);

        final QualiaValues held = QualiaValues.of(Map.of(q.id(), 2));
        assertEquals(1.0f, ItemPropertyValues.value(props.get(0), Optional.of(q), held));
        assertEquals(0.0f, ItemPropertyValues.value(props.get(1), Optional.of(q), held));
        assertEquals(1.0f, ItemPropertyValues.value(props.get(2), Optional.of(q), held));
    }
}
