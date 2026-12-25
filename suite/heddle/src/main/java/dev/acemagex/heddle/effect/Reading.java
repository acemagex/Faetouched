package dev.acemagex.heddle.effect;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Spelling;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.resources.ResourceLocation;

/** Reads the values of a layered effect file, each refusal in words the file's author can act on. Internal. */
final class Reading {

    /** A value that is not taken; its message is what the author reads. Never leaves this package. */
    static final class Refused extends RuntimeException {
        Refused(final String message) {
            super(message, null, false, false);
        }
    }

    private Reading() {
    }

    /** The object with its keys in Heddle's own spelling, and no key but the known ones. */
    static JsonObject object(final JsonElement json, final String what, final Collection<String> known) {
        if (!(json instanceof JsonObject o)) throw new Refused(what + " is an object, { ... }");
        final DataResult<JsonObject> settled = Spelling.settle(o, known);
        final JsonObject out = settled.result().orElseThrow(() -> new Refused(what + ": " + settled.error().map(DataResult.Error::message).orElse("")));
        for (final String k : out.keySet()) {
            if (!known.contains(k)) throw new Refused(what + " has no key \"" + k + "\"; it takes " + String.join(", ", new TreeSet<>(known)));
        }
        return out;
    }

    static float number(final JsonElement json, final String what, final float min, final float max) {
        if (!(json instanceof JsonPrimitive p) || !p.isNumber()) throw new Refused(what + " is a number, not " + json);
        final float v = p.getAsFloat();
        if (!(v >= min && v <= max)) throw new Refused(what + " is " + plain(min) + " to " + plain(max) + ", not " + json);
        return v;
    }

    static float number(final JsonObject o, final String key, final float usual, final float min, final float max) {
        return o.has(key) ? number(o.get(key), key, min, max) : usual;
    }

    static int whole(final JsonObject o, final String key, final int usual, final int min, final int max) {
        if (!o.has(key)) return usual;
        final float v = number(o.get(key), key, min, max);
        if (v != Math.rint(v)) throw new Refused(key + " is a whole number, not " + o.get(key));
        return (int) v;
    }

    static boolean flag(final JsonObject o, final String key, final boolean usual) {
        if (!o.has(key)) return usual;
        if (!(o.get(key) instanceof JsonPrimitive p) || !p.isBoolean()) throw new Refused(key + " is true or false, not " + o.get(key));
        return p.getAsBoolean();
    }

    static String text(final JsonElement json, final String what) {
        if (!(json instanceof JsonPrimitive p) || !p.isString()) throw new Refused(what + " is text, not " + json);
        return p.getAsString();
    }

    static ResourceLocation id(final JsonElement json, final String what) {
        final String s = text(json, what);
        final ResourceLocation id = ResourceLocation.tryParse(s);
        if (id == null) throw new Refused(what + " is not an ID: " + s);
        return id;
    }

    static <E extends Enum<E>> E word(final JsonObject o, final String key, final E usual, final E[] all) {
        if (!o.has(key)) return usual;
        final String s = text(o.get(key), key);
        for (final E e : all) if (e.name().equalsIgnoreCase(s)) return e;
        throw new Refused(key + " is one of " + String.join(", ", List.of(all).stream().map(e -> e.name().toLowerCase(java.util.Locale.ROOT)).toList()) + ", not " + s);
    }

    /** One number, or two: the least and the most, each sprite taking its own between them. */
    static Span span(final JsonObject o, final String key, final Span usual, final float min, final float max) {
        if (!o.has(key)) return usual;
        if (!(o.get(key) instanceof JsonArray a)) {
            final float v = number(o.get(key), key, min, max);
            return new Span(v, v);
        }
        if (a.size() != 2) throw new Refused(key + " is one number, or the least and the most: [2, 5]");
        final float lo = number(a.get(0), key, min, max);
        final float hi = number(a.get(1), key, min, max);
        if (lo > hi) throw new Refused(key + "'s least is above its most: " + a);
        return new Span(lo, hi);
    }

    /** The least and the most of a value each sprite draws for itself. */
    record Span(float least, float most) {
        float at(final float share) {
            return least + (most - least) * share;
        }
    }

    static String plain(final float v) {
        return v == Math.rint(v) ? Long.toString((long) v) : Float.toString(v);
    }
}
