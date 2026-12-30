package net.faetouched.fixes.fix.iris;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.joml.Matrix4f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class NearDistanceTest {

    private static final float[] VIEWS = {30, 70, 110};
    private static final float[] FAR = {128, 512, 2048, 8192};

    /** As {@code GameRenderer.getProjectionMatrix} makes it. */
    private static Matrix4f made(float view, float near, float far) {
        return new Matrix4f().perspective((float) Math.toRadians(view), 16F / 9F, near, far);
    }

    @AfterEach
    void asEver() {
        NearDistance.world(made(70, 0.05F, 512));
    }

    @Test
    void theGamesOwnDistanceComesOutExactly() {
        for (final float view : VIEWS) {
            for (final float far : FAR) {
                assertEquals(0.05, NearDistance.of(made(view, 0.05F, far)), "view " + view + ", far " + far);
            }
        }
    }

    @Test
    void aNearerOneIsReadBack() {
        for (final float near : new float[] {0.0033F, 0.0058F, 0.025F, 0.1F}) {
            for (final float view : VIEWS) {
                for (final float far : FAR) {
                    assertEquals(near, NearDistance.of(made(view, near, far)), near * 1e-3, "view " + view + ", far " + far);
                }
            }
        }
    }

    /** The game shifts and enlarges the picture for its panorama screenshots. */
    @Test
    void zoomChangesNothing() {
        final Matrix4f zoomed = new Matrix4f().translate(0.3F, -0.2F, 0).scale(4, 4, 1)
                .perspective((float) Math.toRadians(70), 16F / 9F, 0.0058F, 512);
        assertEquals(0.0058, NearDistance.of(zoomed), 1e-5);
    }

    @Test
    void withoutPerspectiveItIsTheGamesOwn() {
        assertEquals(0.05, NearDistance.of(new Matrix4f()));
        assertEquals(0.05, NearDistance.of(new Matrix4f().ortho(-1, 1, -1, 1, 1, 100)));
    }

    @Test
    void theMatrixPassesThroughAsItIs() {
        final Matrix4f small = made(70, 0.0058F, 512);
        final Matrix4f before = new Matrix4f(small);
        assertSame(small, NearDistance.world(small));
        assertEquals(before, small);
        assertEquals(0.0058, NearDistance.now(), 1e-5);
        NearDistance.world(made(70, 0.05F, 512));
        assertEquals(0.05, NearDistance.now());
    }
}
