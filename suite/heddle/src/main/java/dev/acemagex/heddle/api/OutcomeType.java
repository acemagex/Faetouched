package dev.acemagex.heddle.api;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;

/**
 * A kind of outcome, registered under an ID in {@link RegisterHeddleEvent}. See {@link ConditionType}, whose rules on
 * threads (any thread may call {@code parse}, several at once; rules are evaluated on the level's thread) hold here too.
 * Implemented by mods: it may only gain {@code default} methods.
 */
@FunctionalInterface
public interface OutcomeType {

    DataResult<Outcome> parse(JsonObject settings, RuleReader reader);

    /**
     * Since 0.6.0: whether a rule of this type, with these settings, can answer on a client. Default {@code false}: a
     * type is server-only unless its author says otherwise. The declaration is the author's promise for everything the
     * rule evaluates: a type that evaluates a rule it did not read through the reader it was handed (JSON kept and
     * read later, a rule built in code, a rule looked up by ID) folds that rule's answer into its own, or declares
     * {@code false}.
     *
     * <p>An outcome type's answer is ignored: outcomes never run on a client (since 0.2.0). The method is here for
     * symmetry with {@link ConditionType} and {@link QuantityType}.
     */
    default boolean answersOnClient(final JsonObject settings) {
        return false;
    }
}
