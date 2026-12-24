package dev.acemagex.effluvia.engine;

import dev.acemagex.effluvia.data.Condition;
import dev.acemagex.effluvia.data.Reaction;

/** What reactions read and do in the world beside gas. {@link CellAccess} is the gas itself. */
public interface Surroundings {

    /** Whether the block or fluid here is this partner. Never asked about a partner gas. */
    boolean matches(int x, int y, int z, Reaction.Partner partner);

    boolean holds(int x, int y, int z, Condition condition);

    /** Whether {@link #put} can do this here. Asked before any gas is used up for it. */
    boolean canPut(int x, int y, int z, Reaction.Result result);

    /**
     * Changes the block here as a result that changes blocks says.
     *
     * @return whether the world took it
     */
    boolean put(int x, int y, int z, Reaction.Result result);

    /** Sets off an explosion in the middle of a cell. What it reaches must come back through {@link GasLevel#exploded}. */
    void explode(int x, int y, int z, double power, boolean fire, boolean breaksBlocks);

    void particles(int x, int y, int z, String particle, int count);

    /** Gives a game event, by id, for sculk to hear. */
    void vibrate(int x, int y, int z, String event);

    /** Bleaches the blocks in a sphere. */
    void bleach(int x, int y, int z, int radius);
}
