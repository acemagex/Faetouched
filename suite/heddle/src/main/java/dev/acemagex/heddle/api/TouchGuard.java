package dev.acemagex.heddle.api;

/**
 * Answers "may this action touch this block?". Implemented by mods; registered in {@link RegisterHeddleEvent#touchGuard}.
 * Called on the server thread only. It is asked for the suite's own actions (every {@link PlayerActions#breakBlock} and
 * every {@link PlayerActions#mayTouch}, origin {@link TouchOrigin#SUITE}) and, since 0.9.0, from the game's own events
 * (origin {@link TouchOrigin#GAME}, the asker one of {@link GameCauses}): a player's break, the blocks an explosion would
 * take, a block placed and a block a fluid makes (a fluid spreading is not asked: no event exists for it, and a held
 * zone that is disturbed fails its stint instead, the author's rule of 2026-12-11). So a guard that meant only suite
 * actions checks {@link TouchQuery#origin()}. Must be cheap (a map lookup, no allocation in the common case: an
 * explosion asks once per block it would take) and must not act. A refusal's
 * reason is shown to the player. A guard that throws refuses, and the failure is logged once.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/actions-and-guards.md).
 */
@FunctionalInterface
public interface TouchGuard {

    Verdict mayTouch(TouchQuery query);
}
