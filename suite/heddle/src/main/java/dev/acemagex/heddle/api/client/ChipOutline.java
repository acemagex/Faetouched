package dev.acemagex.heddle.api.client;

import it.unimi.dsi.fastutil.ints.IntList;
import java.util.Objects;
import net.minecraft.world.phys.AABB;

/**
 * What a chip would take, outlined on a body through wood and blocks (suite/heddle/docs/client-outlines.md; the author's answer
 * 92): the cells it takes (indices in the body's grid) and the box round its whole cube, in cell units of the grid's own
 * frame (an {@link AABB}: min and max both edges, so a single cell at (x, y, z) is x to x+1); the box may reach outside the
 * grid and hold empty cells. Heddle draws it as the player's {@code chip_outline} says: one box round the cube, a box
 * round every cell, or both. It carries no colour and no kind of cell, so no cell is ever drawn red.
 *
 * <p>An outline with no cells is drawn as its box alone, whatever the setting says (since 0.14.0): what a plane would
 * take (the author's planing, B-183), a whole layer that may hold more cells than {@link #MAX_CELLS}, is outlined as the
 * one box round the layer's wood.
 *
 * <p>Since 0.13.0.
 */
public record ChipOutline(IntList cells, AABB cube) {

    /** Cells at most: a 9 x 9 x 9 cube. */
    public static final int MAX_CELLS = 729;

    public ChipOutline {
        cells = IntList.of(Objects.requireNonNull(cells, "cells").toIntArray());
        Objects.requireNonNull(cube, "cube");
        if (cells.size() > MAX_CELLS) throw new IllegalArgumentException("a chip's outline holds at most " + MAX_CELLS + " cells, not " + cells.size());
        for (int i = 0; i < cells.size(); i++) if (cells.getInt(i) < 0) throw new IllegalArgumentException("a cell's index is 0 or more");
    }
}
