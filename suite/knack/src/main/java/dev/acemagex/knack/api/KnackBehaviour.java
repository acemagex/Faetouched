package dev.acemagex.knack.api;

import com.mojang.serialization.DataResult;

/**
 * Implemented by mods: one way a knack can act, registered in {@link RegisterKnackEvent}. Every method takes one
 * record; only {@code default} methods are ever added. {@code S}: the behaviour's own settings, immutable, read from
 * the knack file on both sides. Since 0.1.0. Documentation: suite/knack/docs/behaviours.md.
 */
public interface KnackBehaviour<S> {

    /** Fixed at registration. */
    BehaviourSpec spec();

    /**
     * Either side: reads the knack file's {@code "settings"} (an empty object when the file has none). Must answer the
     * same on both sides and act on nothing: the client reads the same JSON the server accepted. A refusal's message
     * names the setting; Knack adds the file.
     */
    DataResult<S> settings(SettingsRead read);

    /**
     * Server: a real survival player activated this knack and Knack's checks passed. The behaviour decides what
     * activation does, through {@code request.runs()}. Default: {@link ActivationResult.Ignored}, so a behaviour with
     * {@link ActivationKind#NONE} need not implement it.
     */
    default ActivationResult activated(final ActivationRequest<S> request) {
        return new ActivationResult.Ignored();
    }

    /**
     * Both sides: the break speed while a stack that carries this knack is held, by a real survival player. Return the
     * new speed ({@code query.speed()} to leave it); called in slot order, each knack given the speed the one before it
     * returned. Multiply, never return 0.
     *
     * <p><b>THE CLIENT IS NEVER THE FASTER SIDE:</b> a speed rises on the server first and falls on the client first.
     * Read a run through {@code query.view().speeding()}, which Knack answers asymmetrically (on the server a run's
     * speed lasts a margin past every end and pause; on a client it stops at the stated end by the client's clock),
     * and a level of speed through {@code query.view().data()}, which a fall reaches on the client at once and on the
     * server a margin later ({@link KnackRunning#fallData}). Never let the client's own clock start or raise a speed.
     * A {@link RunningKind#MODE} behaviour sets no speed in 0.1.0.
     */
    default float breakSpeed(final BreakSpeedQuery<S> query) {
        return query.speed();
    }

    /** Server: a number for scripts and rules (the quantity {@code knack:charge}). Default 0. */
    default double charge(final ChargeQuery<S> query) {
        return 0;
    }

    /** Server: a run of this knack ended, for a reason from the fixed list. */
    default void ended(final KnackEnd<S> end) {
    }

    /** Server: a run was paused by an outranking activity (a stint's session). */
    default void paused(final KnackChange<S> change) {
    }

    /** Server: a paused run resumed. */
    default void resumed(final KnackChange<S> change) {
    }

    /** Server: at login, a run kept through logout came back (with a new handle). */
    default void restored(final KnackChange<S> change) {
    }

    /** Server: Knack did not take a cost because it would break the tool (a per-block cost or any other), and told the player. */
    default void costRefused(final KnackCostRefused<S> refused) {
    }
}
