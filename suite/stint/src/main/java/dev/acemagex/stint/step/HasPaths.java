package dev.acemagex.stint.step;

import java.util.List;
import net.minecraft.world.phys.Vec3;

/** A step's state that keeps a line (0.11.0): what a sequence's {@code finish} runs its light along. Internal. */
public interface HasPaths {

    /** The paths, each its points in order; empty when the step had none. */
    List<List<Vec3>> paths();
}
