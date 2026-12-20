package dev.acemagex.heddle.api;

/**
 * Why a watched position changed, as far as Heddle can tell. <b>Not frozen:</b> a switch over it needs a default branch.
 * {@link #UNKNOWN} covers what no event names: grass spreading, snow forming, a mod's own block change it noted no cause
 * for (since 0.11.0 a mod may note one: {@link #OTHER}).
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 7, "A held zone's watch"). Documentation: suite/heddle/docs/actions.md.
 */
public enum DisturbanceCause {
    /** A player broke or placed a block (a machine's stand-in player included). */
    PLAYER,
    /** An explosion took it. */
    EXPLOSION,
    /** A fluid flowed in, or made a block there. */
    FLUID,
    /** A piston moved or destroyed it. */
    PISTON,
    /**
     * A mob changed it (a sheep grazing, an enderman placing, any mob griefing nearby). Since 0.11.0, with the server
     * setting {@code mob_guess_yields} on (off by default), a griefing check is a guess: it never replaces another cause
     * noted at the position, and a plant growing there that tick is not put on it.
     */
    MOB,
    /** Nothing Heddle saw names a cause. */
    UNKNOWN,
    /**
     * A cause a mod noted at the position under a key of its own ({@code ZoneWatches.noteCause}; a gas mod's "gas"), read
     * from {@code ZoneDisturbance.key()}. Since 0.11.0.
     */
    OTHER
}
