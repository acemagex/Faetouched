package dev.acemagex.handandhearth.surface;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Where the places of a block are and the arrow that sends on, from the middle of the block's floor along the world's axes. */
public interface Spots {

    /** How many places there are; each is a slot. */
    int count();

    /** The middle of what a thing stands on at a place. */
    Vec3 at(int slot, Direction front);

    /** What the crosshair must meet to be at a place. */
    AABB box(int slot, Direction front);

    /** How wide a thing may be there. */
    double size(int slot);

    /** The middle of what the arrow lies on. */
    Vec3 arrow(Direction front);

    AABB arrowBox(Direction front);
}
