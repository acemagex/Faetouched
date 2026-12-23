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
 * @param canLose the largest share of its metal that mending may grind away, 0 to 0.9
 */
public record Part(ResourceLocation id, String name, List<State> states, double most, double canLose, JsonObject source) {

    /**
     * @param from the wear it begins at
     * @param fault whether a player should want it mended
     * @param symptoms what it does to the tool
     */
    public record State(String id, String name, double from, boolean fault, Symptoms symptoms) { }

    public Part {
        states = List.copyOf(states);
    }

    public OptionalInt indexOf(final String state) {
        for (int i = 0; i < states.size(); i++) if (states.get(i).id().equals(state)) return OptionalInt.of(i);
        return OptionalInt.empty();
    }

    /** The wear that state begins at; a state the readers have found here. */
    public double from(final String state) {
        return states.get(indexOf(state).orElseThrow()).from();
    }
}
