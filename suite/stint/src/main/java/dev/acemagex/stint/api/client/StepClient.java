package dev.acemagex.stint.api.client;

/**
 * A step type's client half, registered in {@link RegisterStintClientEvent}. A system mod implements it; it only ever
 * gains {@code default} methods. In 0.1.0 it hears records arrive and leave; drawing comes with Heddle 0.10.0 (segment 4).
 */
public interface StepClient<A> {

    /** A record holding this step type arrived or changed. */
    default void shown(final ClientStepQuery q) {
    }

    /** A record holding this step type left the client; since 0.11.0 also one that stays and no longer has the step (a reset). */
    default void forgotten(final ClientStepQuery q) {
    }

    /** A choreography started on a record holding this step type, told to the client halves of its begun, pending steps (Stint 0.2.0). */
    default void choreography(final ClientChoreography c) {
    }
}
