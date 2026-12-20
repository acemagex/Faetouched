package dev.acemagex.knack.api;

/** How a behaviour is activated, read once at registration ({@link BehaviourSpec#activation()}). Not frozen: a switch
 *  over it needs a default branch. Since 0.1.0. */
public enum ActivationKind {
    /** Never activated: a right-click is left to others (the ramp). */
    NONE,
    /** Activation starts a run, which ends by itself or by death or a reload (the burst). */
    START,
    /** Activation switches a run on, and the next one switches it off (a mode). */
    TOGGLE
}
