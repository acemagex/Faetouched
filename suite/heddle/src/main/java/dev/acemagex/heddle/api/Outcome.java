package dev.acemagex.heddle.api;

import com.google.gson.JsonElement;
import net.minecraft.world.level.Level;

/**
 * A rule that does something. Made by an {@link OutcomeType}; read through {@link RuleReader}.
 *
 * <p>Outcomes run only on the logical server: a rule read through Heddle skips itself, with one log line, when
 * {@code ctx.level().isClientSide()}. An outcome may act on the world through the context (its level, position,
 * part, actor) and on the stacks about to be given through {@code outputs}, which it may change but not add to
 * or take from (see {@link Outputs}).
 *
 * <p>Implemented by mods: it may only gain {@code default} methods.
 */
public interface Outcome {

    void apply(RuleContext ctx, Outputs outputs);

    /** The JSON this rule was read from. */
    JsonElement source();

    /** Since 0.6.0: whether this rule can answer on a client. Default {@code false}; every outcome read through Heddle answers {@code false}. */
    default boolean answersOnClient() {
        return false;
    }

    /** Since 0.6.0: whether it can answer on this level: always on a server level, on a client one only if {@link #answersOnClient()}. */
    default boolean answersOn(final Level level) {
        return !level.isClientSide() || answersOnClient();
    }
}
