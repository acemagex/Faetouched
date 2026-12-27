package dev.acemagex.instinct.way;

import java.util.List;

/**
 * A way as found. One that leads all the way has no {@code why}; else its legs lead to the nearest place that can be got to.
 *
 * @param ticks  what it takes in all
 * @param looked how many places were looked at for it
 * @param adrift whether it begins in water deeper than the body wades, or on a shoal amid that, and may lead through it: one that does
 *               not lead all the way leads out of that water, and no farther
 */
public record Route(List<Leg> legs, Why why, double ticks, int looked, boolean adrift) {
    /** Why no way leads there. */
    public enum Why {
        /** One does. */
        NONE,
        /** It is still being looked for. */
        LOOKING,
        /** It stands nowhere itself: in the air, or in something; or in deep water that it finds no way out of. */
        ADRIFT,
        /** The nearest place is right under or over it. */
        TOO_HIGH,
        /** Every way out ends at something it cannot pass. */
        WALLED_IN,
        /** It lies outside the land it keeps to, or every way there leads out of that. */
        KEPT_IN,
        /** It ran out of places it may look at, or came to the end of its map. */
        TOO_FAR,
        /** It came to land that is not loaded. */
        NOT_LOADED,
        /** The land changed while it was looked for: ask again. */
        CHANGED
    }

    public Route {
        legs = List.copyOf(legs);
    }

    public boolean found() {
        return why == Why.NONE;
    }
}
