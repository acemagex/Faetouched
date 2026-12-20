package dev.acemagex.heddle.target;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * The entity frame's signs (Heddle 0.9.0, H1; api-sketch-0.9.md, "Anchors, stored and sent"): local +z is the entity's
 * forward, as vanilla's view vector (Entity.calculateViewVector: x = -sin yaw cos pitch, y = -sin pitch, z = cos yaw cos pitch).
 */
class FrameAndDistanceTest {

    private static void near(final Vec3 expected, final Vec3 got, final String what) {
        assertTrue(expected.distanceTo(got) < 1e-5, what + ": expected " + expected + ", got " + got);
    }

    private static Vec3 view(final float yaw, final float pitch) {
        final double y = Math.toRadians(yaw);
        final double p = Math.toRadians(pitch);
        return new Vec3(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
    }

    @Test
    void forwardIsVanillasViewVector() {
        final Vec3 forward = new Vec3(0, 0, 1);
        near(new Vec3(0, 0, 1), TargetsImpl.rotate(TargetsImpl.vanillaFrame(0, 0), forward), "yaw 0 faces +z");
        near(new Vec3(-1, 0, 0), TargetsImpl.rotate(TargetsImpl.vanillaFrame(90, 0), forward), "yaw 90 faces -x (west)");
        near(new Vec3(0, -1, 0), TargetsImpl.rotate(TargetsImpl.vanillaFrame(0, 90), forward), "pitch 90 looks down");
        for (final float[] yp : new float[][] { { 37, 12 }, { -150, -40 }, { 200, 85 } }) {
            near(view(yp[0], yp[1]), TargetsImpl.rotate(TargetsImpl.vanillaFrame(yp[0], yp[1]), forward), "yaw " + yp[0] + ", pitch " + yp[1]);
        }
    }

    @Test
    void upStaysUpWithYawAlone() {
        near(new Vec3(0, 1, 0), TargetsImpl.rotate(TargetsImpl.vanillaFrame(123, 0), new Vec3(0, 1, 0)), "a log's top stays up when it only turns");
        assertEquals(2.5, TargetsImpl.rotate(TargetsImpl.vanillaFrame(64, 30), new Vec3(1.5, -2, 0)).length(), 1e-5, "rotation keeps lengths");
    }
}
