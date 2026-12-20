package dev.acemagex.stint.api;

/** Where an act came from. Open: a constant may be added in a minor release, so a switch over it needs a default branch. */
public enum ActSource {
    /** Stint's {@code stint:act} payload, from a step's client half. */
    CLIENT,
    /** A server-side caller ({@link Stints#act}): a step type's own timed-input handler, a system mod's entity hit. */
    SERVER,
    /** An operator's command. */
    COMMAND,
    /** A live mechanic's own world side, with no player ({@link Stints#worldAct}; Stint 0.9.0). */
    WORLD
}
