package dev.acemagex.heddle.rule;

/**
 * The three registries: conditions, quantities (the author's name for the second, 2026-12-01) and outcomes.
 * {@link #word} is the name used in commands, logs and messages.
 */
public enum RuleKind {
    CONDITION("condition"),
    QUANTITY("quantity"),
    OUTCOME("outcome");

    public final String word;

    RuleKind(final String word) {
        this.word = word;
    }
}
