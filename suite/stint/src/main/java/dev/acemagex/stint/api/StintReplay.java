package dev.acemagex.stint.api;

import java.util.Optional;

/** A recording being played (0.25.0). Only Stint implements it. Server thread only. How far it is stands in the stint's own record, saved with it. */
public interface StintReplay {

    /**
     * Plays the acts due in this tick of its work: called once in each tick it is to go on, and not in one it is to stand still. Since 0.32.0
     * they are due at the rate of each kind of work, and when the work is ready for them, not when the player did them.
     */
    void tick();

    /** Whether it is over: every act was played, or it stopped. */
    boolean over();

    /** Why it stopped, or what came out otherwise than recorded; empty while it goes on, and for one that came out as it was recorded. */
    Optional<String> stopped();

    /** The acts played so far: a being moves its arm as it grows. */
    int played();

    /** The ticks of its work played so far. */
    int elapsed();

    /** Whether it stands there until the work is ready for the next act (0.32.0). */
    boolean waiting();

    /** The worker lets go of the work, which stays as it is for whoever takes it up. Nothing for one that is over. */
    void leave();
}
