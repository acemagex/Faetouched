package dev.acemagex.qualia.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.api.Shape;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;

/**
 * One requirement of a recipe ingredient (0.8.0): a quale and one test, written as {@code qualia:quale_is} writes it
 * ({@code {"quale": "mypack:purity", "at_least": 90}}), plus {@code stored} ({@code true} or {@code false}: whether the
 * stack carries any value for the quale). The value is kept as written; it is resolved against the definitions of the
 * calling side when first tested ({@link DemandCheck}), never when a recipe is read.
 */
public record Demand(ResourceLocation quale, String test, JsonElement written) {

    /** The ingredient's own test, beside the shape's; a reserved name in {@code Shape.RESERVED}. */
    public static final String STORED = "stored";

    /**
     * The written value is normalised through its JSON text, so equal requirements hash alike whatever number class
     * they arrived with (a recipe file's lazily parsed number, a script's BigDecimal, an NBT byte).
     */
    public Demand {
        written = JsonParser.parseString(written.toString());
    }

    @Override
    public JsonElement written() {
        return written.deepCopy();
    }

    /** Reads one requirement from its JSON object. */
    public static DataResult<Demand> read(final JsonElement json) {
        if (json == null || !json.isJsonObject()) return DataResult.error(() -> "a requirement is an object with \"quale\" and one test, such as {\"quale\": \"mypack:purity\", \"at_least\": 90}");
        final JsonObject o = json.getAsJsonObject();
        final JsonElement q = o.get("quale");
        if (q == null || !q.isJsonPrimitive() || !q.getAsJsonPrimitive().isString()) return DataResult.error(() -> "a requirement needs \"quale\", a quale's ID");
        final ResourceLocation id = ResourceLocation.tryParse(q.getAsString());
        if (id == null) return DataResult.error(() -> "\"quale\": not an ID: " + q.getAsString());
        // As a quale file's ID (B-114): without a namespace the ID reads as minecraft:, where no quale is declared.
        if (!q.getAsString().contains(":")) return DataResult.error(() -> "\"quale\": " + q.getAsString() + " has no namespace; write it as a quale file names it, such as mypack:" + q.getAsString());
        if (id.getNamespace().equals("minecraft") || id.getNamespace().equals("qualia")) {
            return DataResult.error(() -> "\"quale\": " + id + " is in the namespace \"" + id.getNamespace() + "\", where no quale is declared");
        }
        String test = null;
        for (final Map.Entry<String, JsonElement> e : o.entrySet()) {
            final String key = e.getKey();
            if (key.equals("quale")) continue;
            if (key.equals("carrier")) return DataResult.error(() -> "a requirement takes no \"carrier\": the carrier is the stack the recipe is given");
            if (!STORED.equals(key) && Shape.reserved(key)) return DataResult.error(() -> "\"" + key + "\" is not a test (a requirement has \"quale\" and one test)");
            if (test != null) {
                final String first = test;
                return DataResult.error(() -> "a requirement has one test, not two (\"" + first + "\" and \"" + key + "\"): write two requirements");
            }
            test = key;
        }
        if (test == null) return DataResult.error(() -> "a requirement needs one test, such as at_least, at_most, exactly, has, lacks or stored");
        JsonElement value = o.get(test);
        if (STORED.equals(test)) {
            // NBT has no booleans: a value that went through NBT comes back as 1 or 0
            if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
                final double n = value.getAsDouble();
                if (n == 0 || n == 1) value = new com.google.gson.JsonPrimitive(n == 1);
            }
            if (!(value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean())) return DataResult.error(() -> "\"stored\" is true or false");
        }
        return DataResult.success(new Demand(id, test, value));
    }

    /** The JSON object it was read from. */
    public JsonObject toJson() {
        final JsonObject o = new JsonObject();
        o.addProperty("quale", quale.toString());
        o.add(test, written.deepCopy());
        return o;
    }

    /** As written in a recipe, with any data format (JSON, NBT, KubeJS's script objects). */
    public static final Codec<Demand> CODEC = ExtraCodecs.JSON.flatXmap(Demand::read, d -> DataResult.success(d.toJson()));

    /** On the network: the quale, the test, and the written value as JSON text. */
    public static final StreamCodec<ByteBuf, Demand> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, Demand::quale,
            ByteBufCodecs.STRING_UTF8, Demand::test,
            ByteBufCodecs.STRING_UTF8, d -> d.written.toString(),
            (q, t, w) -> new Demand(q, t, JsonParser.parseString(w)));
}
