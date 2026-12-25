package dev.acemagex.effluvia.engine;

/**
 * The qualities of gas, as the engine sees them: each cell's gas may carry one object, its grade, of which the engine knows
 * only how two become one. Null is plain gas. A grade never changes, so gas that moves or splits hands on the same one.
 */
@FunctionalInterface
public interface Grading {

    /** Nobody knows the grades: gas of one grade keeps it, and gas of two is plain. */
    Grading UNKNOWN = (there, layers, comes, more) -> there == comes ? there : null;

    /**
     * The grade of a cell's gas once more has come in.
     *
     * @param there  what the cell held, {@code layers} of it
     * @param comes  what comes in, {@code more} layers
     */
    Object merge(Object there, int layers, Object comes, int more);
}
