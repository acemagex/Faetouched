package dev.acemagex.effluvia.data;

import java.util.Locale;

/** A place or a time a reaction or an intake can ask for, read at the reacting cell or at the intake's block. */
public enum Condition {
    /** Always true: the rule's chance is then a decay timer. */
    ALWAYS(0),
    /** The dimension is ultrawarm, as the Nether is. */
    ULTRAWARM(1),
    /** Vanilla's day, which a thunderstorm ends. */
    DAY(1),
    /** It thunders, and rain falls on the cell. */
    STORM(2),
    /** The biome's base temperature is 1.0 or more. */
    WARM(3),
    /** Snow would fall here, for the biome and the height. */
    SNOWY(3),
    /** Open sky, with no stained glass above. */
    SKY(4);

    /** The dearer to read, the higher. Several conditions are read cheapest first. */
    public final int cost;

    Condition(final int cost) {
        this.cost = cost;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
