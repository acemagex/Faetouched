package dev.acemagex.stint.step;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.Spelling;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;

/**
 * Reading a built-in step type's settings: every reader throws {@link IllegalArgumentException} with a message naming
 * the key, which the step type turns into a {@code DataResult} error. Internal.
 */
final class Json {

    private final String type;
    private JsonObject json;
    private final RuleReader rules;

    Json(final String type, final JsonObject json, final RuleReader rules) {
        this.type = type;
        this.json = json;
        this.rules = rules;
    }

    /** Refuses a key that is none of these; one of them in its other spelling (American or British) is read as it. */
    void only(final Set<String> keys) {
        json = Spelling.settle(json, keys).getOrThrow(m -> new IllegalArgumentException(type + ": " + m));
        for (final String k : json.keySet()) if (!keys.contains(k)) throw new IllegalArgumentException(type + " has no setting \"" + k + "\" (it takes " + keys + ")");
    }

    boolean has(final String key) {
        return json.has(key) && !json.get(key).isJsonNull();
    }

    int integer(final String key, final int def, final int min, final int max) {
        if (!has(key)) return def;
        final JsonElement e = json.get(key);
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException(type + ": \"" + key + "\" is a whole number");
        final double d = e.getAsDouble();
        if (d != Math.rint(d) || d < min || d > max) throw new IllegalArgumentException(type + ": \"" + key + "\" is a whole number from " + min + " to " + max + ", not " + e);
        return (int) d;
    }

    /** An ARGB colour: a whole number written signed (-2147483648 to 2147483647) or unsigned (up to 4294967295, so 0xFFE0B040's value reads). */
    int argb(final String key, final int def) {
        if (!has(key)) return def;
        final double d = number(key, def, Integer.MIN_VALUE, 4294967295.0);
        if (d != Math.rint(d)) throw new IllegalArgumentException(type + ": \"" + key + "\" is a whole number (an ARGB colour)");
        return (int) (long) d;
    }

    double number(final String key, final double def, final double min, final double max) {
        if (!has(key)) return def;
        final JsonElement e = json.get(key);
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException(type + ": \"" + key + "\" is a number");
        final double d = e.getAsDouble();
        if (!(d >= min && d <= max)) throw new IllegalArgumentException(type + ": \"" + key + "\" is from " + min + " to " + max + ", not " + e);
        return d;
    }

    boolean bool(final String key, final boolean def) {
        if (!has(key)) return def;
        final JsonElement e = json.get(key);
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isBoolean()) throw new IllegalArgumentException(type + ": \"" + key + "\" is true or false");
        return e.getAsBoolean();
    }

    Optional<String> string(final String key) {
        if (!has(key)) return Optional.empty();
        final JsonElement e = json.get(key);
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString()) throw new IllegalArgumentException(type + ": \"" + key + "\" is a string");
        return Optional.of(e.getAsString());
    }

    String oneOf(final String key, final String def, final Set<String> allowed) {
        final String s = Spelling.word(string(key).orElse(def), allowed);
        if (!allowed.contains(s)) throw new IllegalArgumentException(type + ": \"" + key + "\" is one of " + allowed + ", not \"" + s + "\"");
        return s;
    }

    Optional<ResourceLocation> id(final String key) {
        return string(key).map(s -> {
            final ResourceLocation rl = ResourceLocation.tryParse(s);
            if (rl == null) throw new IllegalArgumentException(type + ": \"" + key + "\" is an ID, not \"" + s + "\"");
            return rl;
        });
    }

    String stepId(final String key) {
        final String s = string(key).orElseThrow(() -> new IllegalArgumentException(type + " names its \"" + key + "\" (a step ID)"));
        if (!s.matches("[a-z0-9_]{1,32}")) throw new IllegalArgumentException(type + ": \"" + key + "\" is a step ID, not \"" + s + "\"");
        return s;
    }

    Optional<Quantity> quantity(final String key) {
        if (!has(key)) return Optional.empty();
        return Optional.of(rules.quantity(json.get(key)).getOrThrow(m -> new IllegalArgumentException(type + ": \"" + key + "\": " + m)));
    }

    /** A value read by a codec (a prop model, a pose), with the registries for block states and items. */
    <T> Optional<T> codec(final String key, final Codec<T> codec) {
        if (!has(key)) return Optional.empty();
        // the registries are absent only in plain tests, whose prop models name no block or item
        com.mojang.serialization.DynamicOps<JsonElement> ops;
        try {
            ops = rules.registries() == null ? JsonOps.INSTANCE : RegistryOps.create(JsonOps.INSTANCE, rules.registries());
        } catch (final IllegalStateException noRegistries) {
            ops = JsonOps.INSTANCE;
        }
        return Optional.of(codec.parse(ops, json.get(key)).getOrThrow(m -> new IllegalArgumentException(type + ": \"" + key + "\": " + m)));
    }
}
