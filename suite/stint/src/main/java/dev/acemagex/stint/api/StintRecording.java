package dev.acemagex.stint.api;

import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/** A finished stint as its player worked it (0.25.0), to be played again by {@link Recordings}. Only Stint implements it. It is the server's own: none is ever taken from a client. */
public interface StintRecording {

    /** An item the stint used up or held, and how many. */
    record Used(ResourceLocation item, int count) { }

    /** The target file it was begun under, which says what it can be played on. */
    ResourceLocation file();

    ResourceLocation sequence();

    /** The ticks the player took from its beginning to its last act. Nothing that plays it goes by them (0.32.0). */
    int ticks();

    /** How many acts it holds. */
    int size();

    /** What its steps drew from the player's inventory, and draw from a worker's: the same items again. */
    List<Used> used();

    /** The score of each step that had one: what a replay's steps come out with. */
    Map<String, Double> scores();
}
