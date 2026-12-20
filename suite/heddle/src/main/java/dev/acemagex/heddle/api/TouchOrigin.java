package dev.acemagex.heddle.api;

/**
 * Where a "may this action touch this block?" question comes from: {@link #SUITE}, the suite's own actions
 * ({@link PlayerActions#breakBlock}) and questions a mod asks ({@link PlayerActions#mayTouch}); {@link #GAME} (asked since
 * 0.9.0), the game's own events: a player's break, an explosion, a placement, a fluid ({@link GameCauses} names each
 * asker). The cases are frozen.
 *
 * <p>Since 0.7.0 (api-sketch-0.7.md, section 3).
 */
public enum TouchOrigin {
    SUITE,
    GAME
}
