package dev.acemagex.dwindle.rules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Boxes in a block, looked at as the bag shows a block: from above, the south and the east. */
class SightTest {

    private final List<float[]> faces = new ArrayList<>();
    private final List<Boolean> covers = new ArrayList<>();

    private void face(final boolean covering, final float... corners) {
        faces.add(corners);
        covers.add(covering);
    }

    /** Six faces: east, west, up, down, south, north. */
    private void box(final boolean covering, final float x, final float y, final float z, final float a, final float b, final float c) {
        face(covering, a, y, c, a, y, z, a, b, z, a, b, c);
        face(covering, x, y, z, x, y, c, x, b, c, x, b, z);
        face(covering, x, b, c, a, b, c, a, b, z, x, b, z);
        face(covering, x, y, z, a, y, z, a, y, c, x, y, c);
        face(covering, x, y, c, a, y, c, a, b, c, x, b, c);
        face(covering, a, y, z, x, y, z, x, b, z, a, b, z);
    }

    private void sees(final boolean... expected) {
        final float[] corners = new float[faces.size() * Sight.FACE];
        final boolean[] c = new boolean[faces.size()];
        for (int i = 0; i < c.length; i++) {
            System.arraycopy(faces.get(i), 0, corners, i * Sight.FACE, Sight.FACE);
            c[i] = covers.get(i);
        }
        assertArrayEquals(expected, Sight.seen(corners, c, 1, 0.8f, 1));
    }

    @Test
    void halfOfABoxIsTurnedAway() {
        box(true, 0, 0, 0, 1, 1, 1);
        sees(true, false, true, false, true, false);
    }

    @Test
    void whatIsInAShutBoxIsHidden() {
        box(true, 0, 0, 0, 1, 1, 1);
        box(true, 0.4f, 0.4f, 0.4f, 0.6f, 0.6f, 0.6f);
        sees(true, false, true, false, true, false, false, false, false, false, false, false);
    }

    @Test
    void glassHidesNothing() {
        box(false, 0, 0, 0, 1, 1, 1);
        box(true, 0.4f, 0.4f, 0.4f, 0.6f, 0.6f, 0.6f);
        sees(true, false, true, false, true, false, true, false, true, false, true, false);
    }

    /** A post thinner than a point of the picture, on a floor: seen, and the floor with it. */
    @Test
    void theThinnestIsFound() {
        box(true, 0, 0, 0, 1, 0.1f, 1);
        box(true, 0.5f, 0.1f, 0.5f, 0.503f, 0.2f, 0.503f);
        sees(true, false, true, false, true, false, true, false, true, false, true, false);
    }

    /** In the corner of two higher walls: only its top is seen. Nor does the end of a wall show where it meets the other. */
    @Test
    void aWallHidesWhatIsBehind() {
        box(true, 0, 0, 0.9f, 1, 0.7f, 1);
        box(true, 0.9f, 0, 0, 1, 0.7f, 0.9f);
        box(true, 0.6f, 0, 0.6f, 0.8f, 0.5f, 0.8f);
        sees(true, false, true, false, true, false, true, false, true, false, false, false, false, false, true, false, false, false);
    }

    /** What reaches out of the picture is never left out: here far to the left. */
    @Test
    void theFarOutsideCountsAsSeen() {
        box(true, 0, 0, 0, 1, 1, 1);
        box(true, -3, 0, 3, -2, 1, 4);
        sees(true, false, true, false, true, false, true, false, true, false, true, false);
    }
}
