package dev.acemagex.haftandhelm.data;

import com.google.gson.JsonObject;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.resources.ResourceLocation;

/**
 * A kind of part: the named states it passes through as it wears, from {@code data/<namespace>/haftandhelm/part/<path>.json}.
 *
 * @param name a translation key, or plain words where no translation has it
 * @param states at least one, the first from 0, each from a higher wear than the one before
 * @param most the wear it stops at: past its last state nothing gets worse
 */
public record Part(ResourceLocation id, String name, List<State> states, double most, JsonObject source) {

    /**
     * @param from the wear it begins at
     * @param fault whether a player should want it mended
     */
    public record State(String id, String name, double from, boolean fault) { }

    public Part {
        states = List.copyOf(states);
    }

    /** Which state that much wear is: the last one begun. */
    public int stateAt(final double wear) {
        int i = states.size() - 1;
        while (i > 0 && wear < states.get(i).from()) i--;
        return i;
    }

    public OptionalInt indexOf(final String state) {
        for (int i = 0; i < states.size(); i++) if (states.get(i).id().equals(state)) return OptionalInt.of(i);
        return OptionalInt.empty();
    }
}
