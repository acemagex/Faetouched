package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.way.Area;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The sphere a creature keeps to, on the example lands of the design's trial (prototypes/way-finding/area.js). */
class AreaTest {
    private static final Area SURFACE = Area.of(Map.of("radius", 48.0, "under", 15.0), 0, 64, 0);
    private static final Area BELOW = Area.of(Map.of("radius", 40.0, "free", 5.0), 0, 30, 0);

    private static void holds(final Area area, final double x, final double y, final double z, final double surface, final boolean want, final String what) {
        assertEquals(want, area.holds(x, y, z, () -> surface), what);
    }

    @Test
    void oneOnTheSurfaceHasItSoDeep() {
        holds(SURFACE, 5, 64, 5, 64, true, "level ground");
        holds(SURFACE, 5, 49, 5, 64, true, "15 under it");
        holds(SURFACE, 5, 48, 5, 64, false, "a mine 16 under it");
        holds(SURFACE, 11, 84, 0, 64, true, "the middle of a cliff's face, over the low ground beside it");
        holds(SURFACE, 36, 84, 0, 104, false, "deep in that cliff, 20 under its top");
    }

    @Test
    void oneBelowLeavesTheTopAlone() {
        holds(BELOW, 0, 60, 0, 64, false, "the 4th block from the top");
        holds(BELOW, 0, 59, 0, 64, false, "the 5th");
        holds(BELOW, 0, 58, 0, 64, true, "the 6th is its own");
    }

    @Test
    void itEndsAsFarToEverySide() {
        holds(SURFACE, 48, 64, 0, 64, true, "at the edge");
        holds(SURFACE, 49, 64, 0, 64, false, "beyond it to one side");
        holds(SURFACE, 0, 112, 0, 64, true, "at the top");
        holds(SURFACE, 0, 113, 0, 64, false, "above it");
        holds(SURFACE, 30, 104, 0, 64, false, "to a side and up, though less than its radius each way");
        holds(BELOW, 0, -11, 0, 64, false, "below it");
    }

    /** Under a roof of rock, or where nothing is known of it. */
    @Test
    void withNoSurfaceNothingIsCutOff() {
        holds(SURFACE, 5, 20, 5, Double.NaN, true, "44 under its home");
        holds(SURFACE, 5, 10, 5, Double.NaN, false, "54 under it");
        holds(BELOW, 0, 69, 0, Double.NaN, true, "39 above its home");
    }

    /** The land over a place far away may not be there to be asked. */
    @Test
    void theSurfaceIsAskedOnlyWithinIt() {
        assertFalse(SURFACE.holds(400, 64, 0, () -> {
            throw new AssertionError("asked");
        }));
    }

    private static int leaves(final double... x) {
        return Area.leaves(x.length, i -> SURFACE.near(x[i], 64, 0));
    }

    @Test
    void aWayLeadsOutByTheLastPointThatDoes() {
        assertEquals(-1, leaves(0, 20, 47), "inside");
        assertEquals(2, leaves(20, 47, 49, 50, 47, 20), "round outside, and in again");
        assertEquals(4, leaves(47, 49, 47, 20, 49, 47), "out twice");
        assertEquals(2, leaves(20, 47, 49), "to a place outside");
        assertEquals(0, leaves(60), "straight to one");
        assertEquals(-1, leaves(60, 50, 47, 20), "home from outside");
        assertEquals(-1, leaves(), "no way at all");
    }

    @Test
    void aWayKeepsInsideItsEdge() {
        assertEquals(new Area(0, 64, 0, 46, 13, Double.NaN, null, 6), SURFACE.inside(2), "two blocks inside, and as many from its floor");
        assertEquals(new Area(0, 30, 0, 38, Double.NaN, 7, null, 10), BELOW.inside(2), "and from its top");
        final Area small = Area.of(Map.of("radius", 3.0, "under", 3.0), 0, 64, 0).inside(2);
        assertTrue(small.radius() == 1.5 && small.under() == 1.5, "half of a small one");
    }

    @Test
    void aStepOverTheEdgeIsOneToASide() {
        assertTrue(SURFACE.over(47.9, 64, 0, 48.2, 64, 0), "out");
        assertTrue(SURFACE.over(47.9, 64, 0, 48.2, 64.4, 0), "out, thrown up a little");
        assertFalse(SURFACE.over(47.5, 64, 0, 47.9, 64, 0), "up to it");
        assertFalse(SURFACE.over(48.5, 64, 0, 49, 64, 0), "from outside further off: it goes home by itself");
        assertFalse(SURFACE.over(48.2, 64, 0, 47.9, 64, 0), "back in");
        assertFalse(SURFACE.over(20, 20.4, 0, 20, 19.6, 0), "falling out below: nothing could hold it there");
        assertFalse(SURFACE.over(20, 20.4, 0, 19.9, 19.6, 0), "falling, and toward its home");
    }
}
