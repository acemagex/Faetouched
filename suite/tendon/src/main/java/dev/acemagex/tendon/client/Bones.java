package dev.acemagex.tendon.client;

import dev.acemagex.tendon.core.Pose;
import dev.acemagex.tendon.core.Rig;
import java.util.List;
import java.util.Set;

/**
 * One drawing library's bones, as a hook hands them over: the animation has set them for this moment, and nothing under the
 * top bone is drawn yet. Internal.
 */
public interface Bones {

    /** The model itself, the same object as long as the same model is loaded. */
    Object model();

    Rig.Skeleton skeleton();

    /** Finds bones by name, in their order: once for each creature and model, since a drawing library may look through all of them for each. */
    Object[] find(List<String> bones);

    /** Copies the pose of the bones {@link #find} gave, as the animation left it. */
    void read(Object[] bones, Pose to);

    /** Sets the bones' turns and shifts for this drawing, leaving nothing behind for the next moment. */
    void write(Object[] bones, Pose from);

    /** The names of the animations playing now. */
    Set<String> playing();
}
