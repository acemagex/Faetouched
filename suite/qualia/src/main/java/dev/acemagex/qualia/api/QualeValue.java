package dev.acemagex.qualia.api;

import com.google.gson.JsonElement;
import java.util.Objects;
import net.minecraft.network.chat.Component;

/**
 * One quale's value on one carrier.
 *
 * @param quale the quale
 * @param value the stored whole number: the default when the carrier stores none
 * @param isStored whether the carrier stores it (false: it is the default)
 */
public record QualeValue(Quale quale, int value, boolean isStored) {

    public QualeValue {
        Objects.requireNonNull(quale, "quale");
    }

    /** The value as a number, through the shape's reading. */
    public double number() {
        return quale.shape().read(value);
    }

    /** The value as data writes it. */
    public JsonElement written() {
        return quale.shape().written(value);
    }

    /** The value's text, exactly what is stored. */
    public Component display() {
        return quale.shape().display(quale.id(), value);
    }
}
