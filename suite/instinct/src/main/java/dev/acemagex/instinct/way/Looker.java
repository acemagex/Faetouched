package dev.acemagex.instinct.way;

/** Whoever has {@link Here} look about from one place after another: a search on its way to a goal, or a flood that goes everywhere. */
abstract class Looker {
    /** A place that some way leads to from another, and the ticks it takes; {@code more} is added to its price beside them. */
    abstract void offer(int from, Way way, int px, int py, int pz, double ticks, double more);

    /** Whether it is worth finding out if a way that takes so many ticks leads there from another place. */
    abstract boolean sooner(int from, int px, int py, int pz, double ticks);

    /** The number of a place that was looked at already, or less than 0. */
    abstract int cameBy(int px, int py, int pz);

    /** Blocks over the ground from a place to where it is going. */
    abstract double off(int px, int pz);

    /** Whether where it is going lies under water, so that one that swims is to go down there. */
    boolean sunken() {
        return false;
    }

    /** How long it has been under water as it comes to a place, as that counts. */
    double spent(final int at) {
        return 0;
    }

    /** The map ends there, or the land that is loaded does. */
    abstract void ends(boolean notLoaded);
}
