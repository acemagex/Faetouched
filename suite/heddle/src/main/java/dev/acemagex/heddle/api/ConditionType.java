package dev.acemagex.heddle.api;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;

/**
 * A kind of condition, registered under an ID in {@link RegisterHeddleEvent}. Turns one rule's settings into a
 * {@link Condition}. Implemented by mods: it may only gain {@code default} methods.
 *
 * <p><b>Threads</b> (B-114; the same for {@link QuantityType} and {@link OutcomeType}). {@code parse} may be called on
 * any thread, several at once:
 * <ul>
 * <li>a rule inside a loot table, predicate or item modifier file is read on vanilla's loot-loading worker threads,
 * in parallel, and before that reload's reload listeners have run, so a mod's own data from that reload is not
 * there yet;</li>
 * <li>every rule is read again, on whichever thread next evaluates it, after the registered types change (each
 * script load: twice per {@code /reload}).</li>
 * </ul>
 * So {@code parse} must be safe on any thread, must change nothing outside the rule it returns (nor the settings it is
 * handed), and must not depend on data its mod loads in a reload listener: check such data when the rule answers.
 * Rules are evaluated on the level's own thread (the server thread for a server level), and a type may assume it:
 * the level's random source, for one, may be used only there ({@link RuleContext#random()}).
 */
@FunctionalInterface
public interface ConditionType {

    /**
     * Reads one rule. {@code settings} is a copy of the rule's JSON object with its {@code type} and without the keys
     * Heddle owns ({@code reason}, {@code subject} and every {@code heddle_} key: {@link RuleReader#RESERVED}, since
     * 0.6.0; the same for {@link QuantityType} and {@link OutcomeType}); ignore what you do not read, and never read one
     * of Heddle's names as your own. A missing or malformed setting is an error result naming it. Read nested rules with
     * {@code reader}.
     */
    DataResult<Condition> parse(JsonObject settings, RuleReader reader);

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

    /**
     * Since 0.21.0: whether a rule of this type, with these settings, reads the context's item stack and nothing else (its
     * item and components, and data that is the same for every stack until a reload, such as tags): not the level, the
     * time, the position, the entity, a fluid, another subject or chance. An answer for such a rule can be kept for as long
     * as the stack is the same, and both sides agree on it. Called and folded in as {@link #answersOnClient} is: every rule
     * {@code parse} reads through the handed reader must say so too, and one focused on a named {@code subject} never does.
     * Default {@code false}.
     */
    default boolean readsStackAlone(final JsonObject settings) {
        return false;
    }
}
