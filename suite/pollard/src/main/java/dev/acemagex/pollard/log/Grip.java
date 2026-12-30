package dev.acemagex.pollard.log;

/** How a log is held by whoever moves it; the clients draw it by this. */
public enum Grip {
    /** It lies on the ground, and nobody holds it. */
    NONE,
    SHOULDER,
    /** Its butt is held, and its top drags. */
    BUTT,
    /** Its top is held, and its butt drags. */
    TOP
}
