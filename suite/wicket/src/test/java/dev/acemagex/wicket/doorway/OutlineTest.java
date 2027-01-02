package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

class OutlineTest {

    /** Three wide and four high, ten blocks before the eye. */
    private static final List<Vector3f> OPENING = flat(-1.5F, -2, 1.5F, 2, -10);

    private static List<Vector3f> flat(final float l, final float d, final float r, final float u, final float z) {
        return List.of(new Vector3f(l, d, z), new Vector3f(r, d, z), new Vector3f(r, u, z), new Vector3f(l, u, z));
    }

    private static double area(final List<Vector3f> p) {
        double twice = 0;
        for (int i = 0; i < p.size(); i++) {
            final Vector3f a = p.get(i), b = p.get((i + 1) % p.size());
            twice += a.x * b.y - b.x * a.y;
        }
        return Math.abs(twice) / 2;
    }

    @Test
    void whatLiesWhollyBeforeItStaysAsItIs() {
        final List<Vector3f> plate = flat(-0.4F, 0, 0.4F, 0.2F, -8);
        assertEquals(plate, Outline.within(plate, OPENING));
    }

    @Test
    void whatStandsOverTheEdgeIsCutThere() {
        // at half the way the opening is half as wide: 0.75 to each side
        final List<Vector3f> left = Outline.within(flat(0, 0, 2, 0.5F, -5), OPENING);
        assertEquals(0.75 * 0.5, area(left), 1e-5);
        left.forEach(p -> assertTrue(p.x <= 0.7501F && p.z == -5, p.toString()));
    }

    @Test
    void whatCoversItAllIsCutToItsShape() {
        assertEquals(1.5 * 2, area(Outline.within(flat(-9, -9, 9, 9, -5), OPENING)), 1e-4);
    }

    @Test
    void whatLiesBesideItIsGone() {
        assertTrue(Outline.within(flat(1, 0, 2, 0.5F, -5), OPENING).isEmpty());
        assertTrue(Outline.within(flat(-0.4F, 0, 0.4F, 0.2F, 8), OPENING).isEmpty(), "behind the eye");
    }

    @Test
    void theWayRoundMakesNoDifference() {
        final List<Vector3f> plate = flat(0, 0, 2, 0.5F, -5);
        assertEquals(area(Outline.within(plate, OPENING)), area(Outline.within(plate.reversed(), OPENING.reversed())), 1e-5);
    }

    @Test
    void whoLooksAlongItSeesNothingOfIt() {
        final List<Vector3f> edge = List.of(new Vector3f(0, -2, -10), new Vector3f(0, -2, -13), new Vector3f(0, 2, -13), new Vector3f(0, 2, -10));
        assertTrue(Outline.within(flat(-1, 0, 1, 1, -5), edge).isEmpty());
    }
}
