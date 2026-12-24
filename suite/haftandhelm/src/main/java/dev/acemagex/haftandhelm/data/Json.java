package dev.acemagex.haftandhelm.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.DataFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.resources.ResourceLocation;

/** The small readers every file of ours shares. Each refuses with a {@link Refusal} that says where and what was wanted. */
final class Json {

    /** The name of a place on a tool, or of a state. */
    private static final Pattern NAME = Pattern.compile("[a-z0-9_]{1,32}");

    /** A file that cannot be used, and why. */
    static final class Refusal extends RuntimeException {
        Refusal(final String why) {
            super(why, null, false, false);
        }
    }

    private Json() {
    }

    /** The file as an object of this format, holding no key but these. */
    static JsonObject file(final JsonElement element, final ResourceLocation id, final DataFormat format, final List<String> keys) {
        final JsonObject o = object(element, "the file");
        ok(format.check(o, id), "");
        onlyKeys(o, "the file", keys);
        return o;
    }

    static JsonObject object(final JsonElement e, final String where) {
        if (e == null || !e.isJsonObject()) throw new Refusal(where + ": an object, not " + e);
        return e.getAsJsonObject();
    }

    /** An object that says something: an empty one is a slip of the pen. */
    static JsonObject some(final JsonElement e, final String where) {
        final JsonObject o = object(e, where);
        if (o.isEmpty()) throw new Refusal(where + ": at least one entry, or leave it out");
        return o;
    }

    static void onlyKeys(final JsonObject o, final String where, final List<String> keys) {
        for (final String key : o.keySet()) {
            if (!keys.contains(key)) throw new Refusal(where + ": unknown key \"" + key + "\"; it holds " + String.join(", ", keys));
        }
    }

    static String text(final JsonElement e, final String where) {
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isString() || e.getAsString().isBlank()) {
            throw new Refusal(where + ": some text, not " + e);
        }
        return e.getAsString();
    }

    static String name(final String text, final String where) {
        if (!NAME.matcher(text).matches()) throw new Refusal(where + ": \"" + text + "\" is no name: 1 to 32 of a-z, 0-9 and _");
        return text;
    }

    static double number(final JsonElement e, final String where) {
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber() || !Double.isFinite(e.getAsDouble())) {
            throw new Refusal(where + ": a number, not " + e);
        }
        return e.getAsDouble();
    }

    static boolean yes(final JsonElement e, final String where, final boolean without) {
        if (e == null) return without;
        if (!e.isJsonPrimitive() || !e.getAsJsonPrimitive().isBoolean()) throw new Refusal(where + ": true or false, not " + e);
        return e.getAsBoolean();
    }

    static double within(final JsonElement e, final String where, final double least, final double most) {
        final double n = number(e, where);
        if (n < least || n > most) throw new Refusal(where + ": " + n + " is not from " + least + " to " + most);
        return n;
    }

    static int whole(final JsonElement e, final String where, final int least, final int most) {
        final double n = within(e, where, least, most);
        if (n != Math.rint(n)) throw new Refusal(where + ": " + n + " is not a whole number");
        return (int) n;
    }

    static ResourceLocation id(final JsonElement e, final String where) {
        final ResourceLocation id = ResourceLocation.tryParse(text(e, where));
        if (id == null) throw new Refusal(where + ": " + e + " is not an ID");
        return id;
    }

    /** One text or a list of them; none when the key is absent. */
    static List<JsonElement> several(final JsonElement e) {
        if (e == null) return List.of();
        if (!e.isJsonArray()) return List.of(e);
        final List<JsonElement> out = new ArrayList<>();
        e.getAsJsonArray().forEach(out::add);
        return out;
    }

    static <T> T ok(final DataResult<T> r, final String where) {
        if (r.error().isPresent()) throw new Refusal(where + r.error().get().message());
        return r.getOrThrow();
    }

    /** {@code one of a, b, c}. */
    static String among(final Set<String> names) {
        return "one of " + String.join(", ", names.stream().sorted().toList());
    }
}
