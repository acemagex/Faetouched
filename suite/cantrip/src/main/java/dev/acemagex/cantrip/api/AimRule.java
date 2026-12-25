package dev.acemagex.cantrip.api;

/**
 * How a free cast picks its target: the nearest enemy within its range, the farthest, a random one, or the one the piece
 * already acts on ({@code AT_TARGET}: whoever that is and however far, but never the caster). The first three look for
 * somebody else than that one. May gain values: a switch over it needs a default branch.
 */
public enum AimRule {
    NEAREST_ENEMY,
    AWAY,
    RANDOM,
    AT_TARGET
}
