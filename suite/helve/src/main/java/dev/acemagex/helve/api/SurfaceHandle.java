package dev.acemagex.helve.api;

/** A surface in the world. Every change is sent to the players near it at the end of the tick. */
public interface SurfaceHandle {

    SurfaceId id();

    /** False once removed, or once its level closed. */
    boolean live();

    /**
     * Puts a part there, or draws it anew. What it holds is the same as before: a player's click on what they saw still counts.
     */
    void draw(Part part);

    /**
     * What the part holds has changed: a click by a player who saw it as it was is refused. Not for words, warmth or anything else
     * that changes by itself, or clicks would be refused all the time.
     */
    void changed(Part part);

    /** Takes a part away. A press on it ends. */
    void drop(String part);

    void remove();
}
