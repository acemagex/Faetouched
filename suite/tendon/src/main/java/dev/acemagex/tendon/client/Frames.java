package dev.acemagex.tendon.client;

import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3d;

/** Works out where a model stands from two drawing positions. Internal. */
public final class Frames {

    private Frames() {}

    /**
     * From the model's space (below its top bone) to the world, around the creature's position.
     *
     * <p>{@code before} is the drawing position before the renderer turned the model: some view (the camera's, or the sun's
     * for a shader's shadow: a turn and a shift, no size) and the size set on the model. {@code top} adds the creature's turn
     * and its own size. So the second seen from the first gives the turn and the creature's size, and the lengths of the
     * first's axes give the model's size, which comparing the two alone would lose.
     */
    public static Matrix4d place(final Matrix4f before, final Matrix4f top, final Matrix4d to) {
        final Matrix4d first = new Matrix4d(before);
        final Vector3d size = first.getScale(new Vector3d());
        return to.scaling(size).mul(first.invert()).mul(new Matrix4d(top));
    }

    /** Whether the model's up is (nearly) the world's: a creature falling over dead, or drawn upside down, is not. */
    public static boolean upright(final Matrix4d frame) {
        final Vector3d up = frame.transformDirection(new Vector3d(0, 1, 0));
        return up.lengthSquared() > 1e-8 && up.normalize().y > 0.97;
    }
}
