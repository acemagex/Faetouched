package dev.acemagex.heddle.api;

/**
 * What a pick in a mod's scenes means (H5): registered with {@code RegisterHeddleEvent.pickHandler} under the ID the
 * mod's client puts its scenes under. Heddle calls it on the server thread after checking the report (the handler is
 * registered; the player alive and not a spectator; the target in the player's level; the stroke's order; the rate;
 * each sample within the reach this handler gives, plus a slack), so the handler decides only what the pick means,
 * against its own record. Implemented by a mod; only default methods are ever added.
 *
 * <p>A {@code CANCEL} that Heddle makes itself ({@link PickPhase}) comes without those checks: its player may be dead, a
 * spectator, far away or in another level, and its target may be gone. Look before you use either.
 *
 * <p>Since 0.10.0.
 */
public interface PickHandler {

    /** A pick that passed Heddle's checks, or the {@code CANCEL} Heddle makes for a stroke that ended without one that did. */
    void picked(PickEvent event);

    /**
     * How far this player may pick in this scene, in blocks from the eye: the game's block interaction range unless the
     * mod says more (a scene's {@link Reach} must give the client the same figure).
     */
    default double reach(final ReachQuery query) {
        return query.player().blockInteractionRange();
    }
}
