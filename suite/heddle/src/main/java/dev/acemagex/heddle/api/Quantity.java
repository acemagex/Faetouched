package dev.acemagex.heddle.api;

import com.google.gson.JsonElement;
import net.minecraft.world.level.Level;

/**
 * A rule that answers a quantity: a plain number with no unit, the rule of Heddle's quantities registry. Made by a
 * {@link QuantityType}; read through {@link RuleReader}.
 *
 * <p>Implemented by mods: it may only gain {@code default} methods.
 */
public interface Quantity {

    /** The value for this context. A missing context field gives the type's documented fallback, usually 0. */
    double value(RuleContext ctx);

    /** The JSON this rule was read from. */
    JsonElement source();

    /** Since 0.6.0: whether this rule can answer on a client. Default {@code false}. */
    default boolean answersOnClient() {
        return false;
    }

    /** Since 0.21.0: whether this rule reads the context's item stack and nothing else, so its answer may be kept with the stack. Default {@code false}. */
    default boolean readsStackAlone() {
        return false;
    }

    /** Since 0.6.0: whether it can answer on this level: always on a server level, on a client one only if {@link #answersOnClient()}. */
    default boolean answersOn(final Level level) {
        return !level.isClientSide() || answersOnClient();
    }
}
