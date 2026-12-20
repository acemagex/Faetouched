package dev.acemagex.qualia;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;

import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.api.Shape;
import dev.acemagex.qualia.quale.QualeReader;
import dev.acemagex.qualia.shape.Shapes;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Shared pieces for the tests, which run without a game: a shape lookup with one unordered test shape, and a reader. */
public final class TestQualia {

    /** {@code test:origin}: an unordered shape of three marks, allowing no combine rule. */
    public static final ResourceLocation ORIGIN = ResourceLocation.fromNamespaceAndPath("test", "origin");

    private TestQualia() {
    }

    public static Shapes shapes() {
        final Shapes s = Shapes.withBuiltins();
        s.register(ORIGIN, settings -> DataResult.success(new Origin(settings)));
        s.fix();
        return s;
    }

    public static QualeReader reader() {
        return new QualeReader(shapes());
    }

    public static ResourceLocation id(final String text) {
        return ResourceLocation.parse(text);
    }

    public static JsonObject json(final String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    public static DataResult<Quale> read(final String id, final String json) {
        final ResourceLocation q = id(id);
        return reader().read(q, QualeReader.fileOf(q), json(json));
    }

    public static Quale quale(final String id, final String json) {
        return read(id, json).getOrThrow();
    }

    /** An unordered shape: marks 0 to 2, written as their number, no combine allowed. */
    static final class Origin implements Shape {
        private final JsonObject settings;

        Origin(final JsonObject settings) {
            this.settings = settings;
        }

        @Override
        public ResourceLocation type() {
            return ORIGIN;
        }

        @Override
        public JsonObject settings() {
            return settings.deepCopy();
        }

        @Override
        public int min() {
            return 0;
        }

        @Override
        public int max() {
            return 2;
        }

        @Override
        public boolean ordered() {
            return false;
        }

        @Override
        public double read(final int stored) {
            return stored;
        }

        @Override
        public java.util.OptionalInt fromNumber(final double number) {
            return java.util.OptionalInt.empty();
        }

        @Override
        public java.util.OptionalInt fromScore(final double score) {
            return java.util.OptionalInt.empty();
        }

        @Override
        public Set<String> combines() {
            return Set.of();
        }

        @Override
        public int combine(final dev.acemagex.qualia.api.Combining combining, final java.util.List<dev.acemagex.qualia.api.Portion> portions) {
            throw new IllegalArgumentException("origin combines by no rule");
        }

        @Override
        public Component display(final ResourceLocation quale, final int stored) {
            return Component.literal(String.valueOf(stored));
        }

        @Override
        public DataResult<Integer> parse(final JsonElement written) {
            if (written.isJsonPrimitive() && written.getAsJsonPrimitive().isNumber()) {
                final int v = written.getAsInt();
                if (v >= 0 && v <= 2) return DataResult.success(v);
            }
            return DataResult.error(() -> "not a mark: " + written);
        }

        @Override
        public JsonElement written(final int stored) {
            return new com.google.gson.JsonPrimitive(stored);
        }
    }
}
