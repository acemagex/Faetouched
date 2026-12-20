package dev.acemagex.cantrip.api;

/**
 * How a free cast picks its target: the nearest living thing, one moving away, a random one in range, or the event's
 * own target. May gain values: a switch over it needs a default branch.
 */
public enum AimRule {
    NEAREST_ENEMY,
    AWAY,
    RANDOM,
    AT_TARGET
}
