package dev.acemagex.trellis.core.world;

import java.util.Collection;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;

/**
 * What a species, a weed or a pest is called. Each is data, so its name is a language key made from its ID
 * ({@code trellis.species.<namespace>.<path>}); one with no line in a language file is called by its path, spelled out.
 */
public final class Names {

    private Names() {
    }

    public static MutableComponent species(final String id) {
        return named("species", id);
    }

    /** Several, one after another with commas. */
    public static Component allSpecies(final Collection<String> ids) {
        return ComponentUtils.formatList(ids, Component.literal(", "), Names::species);
    }

    static MutableComponent named(final String kind, final String id) {
        return Component.translatableWithFallback(key(kind, id), spelled(id));
    }

    static String key(final String kind, final String id) {
        return "trellis." + kind + "." + id.replace(':', '.').replace('/', '.');
    }

    /** {@code mypack:herbs/dew_cap} as "Dew Cap". */
    static String spelled(final String id) {
        final String path = id.substring(Math.max(id.lastIndexOf('/'), id.indexOf(':')) + 1);
        final StringBuilder out = new StringBuilder();
        for (final String word : path.split("[_.-]+")) {
            if (word.isEmpty()) continue;
            if (!out.isEmpty()) out.append(' ');
            out.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
        }
        return out.isEmpty() ? id : out.toString();
    }
}
