package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/**
 * Implemented by an entity class that gives its own frame for entity anchors ({@link Anchor.EntityPoint}): an origin and
 * a rotation, exact where vanilla's synced rotations are not (vanilla sends yaw and pitch in 1/256 of a turn, about a
 * quarter of a block off at the end of a 10-block log, and clamps pitch to plus or minus 90). Optional: without it an
 * entity's frame is its yaw (a living entity's body yaw) about y, then its pitch about the turned x, yaw 0 facing +z.
 * Either side. May only gain default methods.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 3).
 */
public interface AnchorFrame {
    Frame anchorFrame(FrameQuery query);

    /** What a frame is asked for: the partial tick on a client (1 on the server). */
    record FrameQuery(float partialTick) { }

    /** The frame: its origin in the world, and the rotation from the frame's axes to the world's. */
    record Frame(Vec3 origin, Quaternionf rotation) {
        public Frame {
            Objects.requireNonNull(origin, "origin");
            rotation = new Quaternionf(Objects.requireNonNull(rotation, "rotation"));
        }

        @Override
        public Quaternionf rotation() {
            return new Quaternionf(rotation);
        }
    }
}
