package dev.acemagex.heddle.api.client;

import java.util.Objects;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Where the crosshair is on a body of cells (suite/heddle/docs/scenes-cell-bodies.md): the cell's index in the body's grid, the
 * face of that cell the ray entered by, in the grid's own frame (not turned into the world: a body riding a turned entity
 * has its own faces), and the point hit, in cell units of the grid's frame. What a chip is decided from.
 *
 * <p>Since 0.13.0.
 */
public record CellAim(int cell, Direction face, Vec3 point) {
    public CellAim {
        if (cell < 0) throw new IllegalArgumentException("a cell's index is 0 or more, not " + cell);
        Objects.requireNonNull(face, "face");
        Objects.requireNonNull(point, "point");
    }
}
