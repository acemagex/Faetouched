package dev.acemagex.heddle.api;

import net.minecraft.world.phys.Vec3;

/**
 * Where a grid of cells sits in the world on the server, this tick (suite/heddle/docs/scenes-picking-and-effects.md): a point in the
 * grid's cell units turned into the world, and the slack a reach check should allow (an entity's movement in its last
 * tick; 0 at a block). Reached through {@link Targets#cellWorld}. Implemented by Heddle only.
 *
 * <p>Since 0.13.0.
 */
public interface CellWorld {

    /** A point in the grid's cell units (cell (x, y, z) spans x to x+1 and so on), in the world. */
    Vec3 toWorld(Vec3 cellPoint);

    /** How far, in blocks, the grid may have moved since the client saw it: an entity's movement in its last tick, else 0. */
    double slack();
}
