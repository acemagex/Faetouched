package dev.acemagex.helve.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The sheet looks as large as words on the screen from where it was opened, whichever way the player looks. */
class PageStandTest {

    private static final Vec3 EYE = new Vec3(10.3, 65.6, -4.2);
    private static final int WIDE = 480;
    private static final int HIGH = 270;
    private static final Vec3[] VIEWS = {new Vec3(0, 0, 1), new Vec3(1, 0, 0), new Vec3(-0.6, -0.7, 0.4).normalize(), new Vec3(0, -1, 0), new Vec3(0, 1, 0)};

    private static PageStand before(final Vec3 view, final double fov) {
        return PageStand.before(EYE, view, 40, 1.7, fov, HIGH);
    }

    private static Vec3 to(final PageStand s, final double right, final double up) {
        return s.at(right, up).subtract(EYE).normalize();
    }

    /** Who walks and keeps looking at the same part. */
    private static Vec3 towards(final PageStand s, final Vec3 from) {
        return s.at(0, 0).subtract(from).normalize();
    }

    @Test
    void aPixelIsAPixel() {
        for (final Vec3 view : VIEWS) for (final double fov : new double[] {31, 70, 110}) {
            final Vec3 top = to(before(view, fov), 0, HIGH / 2.0);
            assertEquals(fov / 2, Math.toDegrees(Math.acos(top.dot(view))), 1e-6, "half the screen's height is half the field of view");
        }
    }

    @Test
    void whatIsPlacedThereIsSeenThere() {
        for (final Vec3 view : VIEWS) {
            final PageStand s = before(view, 31);
            final PageStand.Spot at = s.seen(EYE, to(s, -80, 25));
            assertEquals(-80, at.right(), 1e-6);
            assertEquals(25, at.up(), 1e-6);
            assertNull(s.seen(EYE, view.reverse()), "behind the player");
        }
    }

    @Test
    void theRightIsTheReadersRight() {
        final PageStand south = before(new Vec3(0, 0, 1), 70);   // who looks south has the west on their right
        assertTrue(south.at(50, 0).x < south.at(0, 0).x);
        assertTrue(south.at(0, 50).y > south.at(0, 0).y);
    }

    @Test
    void itStaysWhileThePlayerLooksAboutBesideIt() {
        final PageStand s = before(VIEWS[2], 31);
        assertTrue(s.keeps(EYE, VIEWS[2], WIDE, HIGH));
        assertTrue(s.keeps(EYE.add(0.2, 0, 0.1), towards(s, EYE.add(0.2, 0, 0.1)), WIDE, HIGH), "a small step");
        assertTrue(s.keeps(EYE, to(s, 40, -30), WIDE, HIGH), "the part beside it");
        assertTrue(s.keeps(EYE, to(s, -60, 0), WIDE, HIGH), "the left end of a wide part");
        assertFalse(s.keeps(EYE, to(s, 200, 0), WIDE, HIGH), "a part far off");
        assertFalse(s.keeps(EYE.add(0, 0, 0.8), towards(s, EYE.add(0, 0, 0.8)), WIDE, HIGH), "who has walked on");
    }

    @Test
    void whoReadsItLooksAtIt() {
        final PageStand s = before(VIEWS[0], 31);
        assertTrue(s.on(EYE, to(s, -100, 40), 30, 150, 100));
        assertFalse(s.on(EYE, to(s, 5, 0), 30, 150, 100), "the part itself");
        assertFalse(s.on(EYE, to(s, -210, 0), 30, 150, 100), "past its left edge");
        assertFalse(s.on(EYE, to(s, -100, 80), 30, 150, 100), "over it");
    }

    @Test
    void itBeginsWhereThePartEnds() {
        for (final Vec3 view : VIEWS) {
            final PageStand s = before(view, 31);
            final Vec3 at = s.at(0, 0);
            final double left = s.left(EYE, AABB.ofSize(at, 0.26, 0.26, 0.26));
            assertTrue(left > 0.13 / s.pixel() - 1e-6, "no part of it lies further left: " + left);
            assertTrue(left < 0.26 / s.pixel(), "and not by much: " + left);
            assertEquals(0, s.left(EYE, AABB.ofSize(s.at(300, 0), 0.05, 0.05, 0.05)), "one far to the right");
        }
        assertEquals(46, PageBox.beside(40, 150, WIDE), "just past the part");
        assertEquals(PageBox.BESIDE, PageBox.beside(0, 150, WIDE), "never on the crosshair");
        assertEquals(WIDE / 2.0 - PageBox.EDGE - 190, PageBox.beside(100, 190, WIDE), "over a wide part's end rather than off the screen");
    }
}
