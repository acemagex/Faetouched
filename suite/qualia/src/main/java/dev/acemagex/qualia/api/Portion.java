package dev.acemagex.qualia.api;

/**
 * One input to a combine: a stored value and the amount it sits on (items, millibuckets, a gas amount; 1 for one unit).
 */
public record Portion(int value, long amount) {

    public Portion {
        if (amount < 0) throw new IllegalArgumentException("an amount is 0 or more, not " + amount);
    }
}
