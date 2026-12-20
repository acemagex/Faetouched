package dev.acemagex.tendon.core;

/** What a foot can stand on. Internal. */
@FunctionalInterface
public interface Ground {

    /**
     * The highest top of anything solid at ({@code x}, {@code z}) that is no higher than {@code highest} and no lower than
     * {@code lowest}, in world blocks; NaN when there is none.
     */
    double top(double x, double z, double highest, double lowest);
}
