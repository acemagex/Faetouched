package dev.acemagex.instinct.way;

/**
 * A way of going: what a kind of leg needs, and its ticks. A body lists those it has, and a search weighs them all together, so a
 * new kind is one more of these and nothing else ({@link Ways} holds the common ones).
 */
public abstract class Way {
    /** As a state's {@code ways} name it. */
    public final String name;
    /** It goes over the ground step by step: its legs are pulled straight, and followed. Any other is a crossing, played as one move. */
    public final boolean foot;
    /** Dear to look for: only once every other way is half as long again as the straight line. */
    public final boolean dear;

    protected Way(final String name, final boolean foot, final boolean dear) {
        this.name = name;
        this.foot = foot;
        this.dear = dear;
    }

    /** How many blocks before the place it leads from the body stands as it begins: its run-up. Only for a crossing. */
    double begins() {
        return 0;
    }

    /** Whether it may begin where the body floats: most moves need ground. */
    boolean wet() {
        return false;
    }

    /** Offers every place this way leads to from here ({@link Here#offer}). */
    protected abstract void look(Here here);

    @Override
    public String toString() {
        return name;
    }
}
