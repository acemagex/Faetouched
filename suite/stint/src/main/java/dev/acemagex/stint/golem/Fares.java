package dev.acemagex.stint.golem;

/**
 * How a golem's work goes. Players read it off its {@link Stance} alone (the author, 2026-12-30); the words are for operators, by
 * {@code /stint golem look}, and never leave the server otherwise.
 */
public enum Fares {
    MAKES(Stance.WORKS),
    OFF(Stance.SLUMPS),
    COLD(Stance.SLUMPS),
    IDLE(Stance.ASKS),
    /** Its recording can't be read: another one helps, as if it had none. */
    LOST(Stance.ASKS),
    LACKS(Stance.SEEKS),
    FULL(Stance.HOLDS),
    NO_CHEST(Stance.SHRUGS),
    TAKEN(Stance.WAITS),
    NO_STATION(Stance.PUZZLES),
    STOPPED(Stance.PUZZLES);

    /** How it stands: one stance for each thing that somebody can do about it. */
    public enum Stance {
        /** At its station, an arm moving at each act. */
        WORKS,
        /** Bent over, arms hanging, eyes dark: it needs fire. */
        SLUMPS,
        /** Turned to whoever is near, one hand held out: it needs a recording. */
        ASKS,
        /** Bent over the chest and looking in, what is missing faintly over it. */
        SEEKS,
        /** Before the full chest with what it made in both hands. */
        HOLDS,
        /** Arms spread, looking about: it has no chest. */
        SHRUGS,
        /** Arms crossed before its station: somebody's piece lies there. */
        WAITS,
        /** A hand at its head: there is no station, or the work goes wrong at it. */
        PUZZLES
    }

    private final Stance stance;

    Fares(final Stance stance) {
        this.stance = stance;
    }

    public Stance stance() {
        return stance;
    }

    /** Its words' key. */
    public String key() {
        return "stint.golem." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
