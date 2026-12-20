package dev.acemagex.heddle.api;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;

/**
 * A kind of quantity, registered under an ID in {@link RegisterHeddleEvent}. See {@link ConditionType}, whose rules on
 * threads (any thread may call {@code parse}, several at once; rules are evaluated on the level's thread) hold here too.
 * Implemented by mods: it may only gain {@code default} methods.
 */
@FunctionalInterface
public interface QuantityType {

    DataResult<Quantity> parse(JsonObject settings, RuleReader reader);

    /**
     * Since 0.6.0: whether a rule of this type, with these settings, can answer on a client: it reads only what a
     * client holds (the context's level, position, entity, stacks, synced data), draws no random number and needs no
     * server state. Called by Heddle after a successful {@link #parse}, with the same settings. Default {@code false}:
     * a type is server-only unless its author says otherwise. The declaration is the author's promise for everything
     * the rule evaluates. A rule {@code parse} reads through the handed reader is folded in by Heddle. A rule it does not
     * read through that reader (JSON kept and read later, a rule built in code, a rule looked up by ID) is not, and this
     * method is given only the settings: declare {@code false} unless the settings alone show every such rule can
     * answer on a client.
     */
    default boolean answersOnClient(final JsonObject settings) {
        return false;
    }
}
