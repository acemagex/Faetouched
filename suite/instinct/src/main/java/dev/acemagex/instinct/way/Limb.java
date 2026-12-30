package dev.acemagex.instinct.way;

/**
 * A leg or an arm it walks on, by the place where it hangs: so many blocks ahead of its middle and to its left. Its foot must find
 * ground within {@code reach} of the spot below that, no more than {@code up} above the ground it stands on and {@code down} below.
 */
public record Limb(double ahead, double left, double reach, double up, double down) {
    public Limb {
        if (reach <= 0 || up < 0 || down < 0) throw new IllegalArgumentException("a limb that reaches nothing");
    }
}
