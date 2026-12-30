package net.faetouched.fixes.fix.iris;

import java.util.function.DoubleSupplier;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

/**
 * Fix {@code iris_near_distance}: how far from the eyes the picture of the world begins, as the frame being drawn has it.
 *
 * <p>Iris tells every shader the game's own 0.05 blocks, once, when the shader is made. A mod that brings the distance
 * nearer (for a player a sixteenth as large, say) then has shaders that work out every depth wrongly. The value is read
 * back from the matrix the game made for the world, so it is right whoever changed it, and this fix knows no such mod.
 *
 * <p>Used on the drawing thread alone.
 */
public final class NearDistance {

    /** The name shaders know it by. */
    public static final String UNIFORM = "near";

    /** What the game and Iris say. */
    static final double GAME = 0.05;

    /** Reading it back from floats is off by less than this. */
    private static final double ROUNDING = 1e-5;

    private static double world = GAME;

    /** The distance in the frame being drawn, for whoever asks each frame. */
    public static final DoubleSupplier NOW = NearDistance::now;

    private NearDistance() {
    }

    /** Takes note of the world's matrix for this frame, and gives it back as it is. The hand has a matrix of its own. */
    public static Matrix4f world(Matrix4f projection) {
        world = of(projection);
        return projection;
    }

    static double now() {
        return world;
    }

    /**
     * The nearest distance a perspective matrix was made with. Exactly the game's own where it is that, so that nothing
     * changes for anybody else, and also for a matrix without perspective.
     */
    static double of(Matrix4fc projection) {
        if (projection.m23() != -1) {
            return GAME;
        }
        // m22 = (far + near) / (near - far) and m32 = 2 * far * near / (near - far)
        final double near = projection.m32() / (projection.m22() - 1.0);
        return near > 0 && Math.abs(near - GAME) > ROUNDING ? near : GAME;
    }
}
