package dev.acemagex.cantrip.api;

/**
 * A delivery reaches things (a bolt, a line, a burst, a zone, a pool, a summon, a blink); an effect acts on what a delivery
 * reached (damage, a status, a ward). May gain values: a switch over it needs a default branch.
 */
public enum PieceKind {
    DELIVERY,
    EFFECT
}
