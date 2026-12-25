package dev.acemagex.stint.api;

/**
 * What came of placing a workpiece from an item or taking one back ({@link Workpieces#placeFrom}, {@link Workpieces#take}).
 * Only {@link #DONE} changed anything. Since 0.14.0; may gain values.
 */
public enum WorkpieceResult {
    /** It was placed and the item spent, or taken and the item given back. */
    DONE,
    /** A place it needs is not loaded. */
    NOT_LOADED,
    /** Placing: the stack is empty. Taking: the piece was placed by code, from no item. */
    NO_ITEM,
    /** Placing: a block that does not give way stands there, or the world ends there. */
    NO_ROOM,
    /** Placing: a player, a mob or another entity that blocks building stands there. */
    IN_THE_WAY,
    /** Taking: there is no workpiece there. */
    NOT_THERE,
    /** Taking: the piece is used up: a stint on it completed or failed. */
    USED,
    /** The player may not build or break there, a mod refused it, or (taking) somebody else is working on the piece, or its stint cannot leave its place. */
    REFUSED
}
