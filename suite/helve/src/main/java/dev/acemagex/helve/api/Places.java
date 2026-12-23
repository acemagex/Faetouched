package dev.acemagex.helve.api;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.chat.Component;

/**
 * Where on a surface a thing could go.
 *
 * @param places the best first; Helve keeps this order among places that are otherwise alike
 * @param why    why there is none, shown when nothing near takes the thing; empty when the surface never takes such things
 */
public record Places(List<Place> places, Optional<Component> why) {

    public static final Places NONE = new Places(List.of(), Optional.empty());

    public Places {
        places = List.copyOf(places);
        Objects.requireNonNull(why, "why");
    }

    public static Places of(final List<Place> places) {
        return new Places(places, Optional.empty());
    }

    public static Places none(final Component why) {
        return new Places(List.of(), Optional.of(why));
    }
}
