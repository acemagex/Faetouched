package dev.acemagex.qualia.api;

import com.google.gson.JsonElement;
import java.util.Objects;
import java.util.Optional;

/**
 * What a player's death does to one quale's value, as the quale file's {@code on_death} says: {@code "clear"} (the
 * default), {@code "keep"}, or {@code {"keep": true|false, "then": <outcome>}}, where the Heddle outcome runs once on the
 * new player after it respawns from a death (never on leaving the End). Only players respawn; on any other entity, death
 * is the end and this means nothing. Since 0.4.0.
 */
public final class DeathRule {

    /** The value is gone at respawn: the default. */
    public static final DeathRule CLEAR = new DeathRule(false, Optional.empty());
    /** The value is copied onto the new player. */
    public static final DeathRule KEEP = new DeathRule(true, Optional.empty());

    private final boolean keep;
    private final Optional<JsonElement> then;

    /**
     * @param keep whether the value is copied onto the new player
     * @param then a Heddle outcome as data writes it, run on the new player after the copy; empty for none
     */
    public DeathRule(final boolean keep, final Optional<JsonElement> then) {
        this.keep = keep;
        this.then = Objects.requireNonNull(then, "then").map(JsonElement::deepCopy);
    }

    /** Whether the value is copied onto the new player. */
    public boolean keep() {
        return keep;
    }

    /** The outcome run on the new player after a death, as written (a copy); empty for none. */
    public Optional<JsonElement> then() {
        return then.map(JsonElement::deepCopy);
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof DeathRule d && d.keep == keep && d.then.equals(then);
    }

    @Override
    public int hashCode() {
        return Objects.hash(keep, then);
    }

    @Override
    public String toString() {
        return then.isEmpty() ? (keep ? "keep" : "clear") : "{keep: " + keep + ", then: " + then.get() + "}";
    }
}
