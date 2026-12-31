package dev.acemagex.heddle.api;

import com.google.gson.JsonElement;
import net.minecraft.network.chat.Component;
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

    /**
     * Since 0.36.0: what this quantity is, in plain words that can stand in a sentence ("the light"). Built when asked,
     * never while the rule is evaluated, on either side. The default names the type ({@link RuleWords}).
     */
    default Component says() {
        return RuleWords.ofSource("quantity", source());
    }

    /** Since 0.36.0: how a player reads one value of this quantity, which a comparison with a number says: {@code 13000} of {@code time_of_day} as "19:00". */
    default Component saysValue(final double value) {
        return RuleWords.number(value);
    }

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
