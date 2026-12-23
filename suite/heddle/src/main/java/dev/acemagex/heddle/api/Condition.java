package dev.acemagex.heddle.api;

import com.google.gson.JsonElement;
import net.minecraft.world.level.Level;

/**
 * A rule that answers yes or no. Made by a {@link ConditionType} from a rule's settings; read through
 * {@link RuleReader}, which hands back a rule that binds late (it follows the registered types as they change).
 *
 * <p>Implemented by mods: it may only gain {@code default} methods.
 */
public interface Condition {

    /** Answers for this context. Never throws for a missing context field: answers no, with a reason. */
    Verdict test(RuleContext ctx);

    /** The JSON this rule was read from (for commands, logs and encoding). */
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
