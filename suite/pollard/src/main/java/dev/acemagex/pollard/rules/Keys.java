package dev.acemagex.pollard.rules;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import java.util.Set;
import java.util.TreeSet;

/** How each of Pollard's settings in a data file is read: a key nobody reads is a slip, and refused. */
public final class Keys {

    private Keys() {
    }

    public static <T> DataResult<T> read(final JsonObject json, final Set<String> keys, final Codec<T> codec) {
        for (final String key : json.keySet()) {
            if (!keys.contains(key)) return DataResult.error(() -> "unknown key \"" + key + "\" (this kind reads " + new TreeSet<>(keys) + ")");
        }
        return codec.parse(JsonOps.INSTANCE, json);
    }
}
