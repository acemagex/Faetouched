package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.wicket.doorway.Wall.Kind;
import dev.acemagex.wicket.doorway.Wall.Spot;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class WallTest {

    /** Where the player stands when they come. */
    private static final Vec3 EYE = new Vec3(0.5, 102.62, 4.5);

    private static Spot at(final Wall w, final Vec3 p) {
        return w.spot(EYE, p.subtract(EYE).normalize(), 8);
    }

    @Test
    void everyPictureIsWithinReachFromTheFirstStep() {
        for (final Wall w : new Wall[] {Wall.WORLDS, Wall.SERVERS}) {
            for (int i = 0; i <= w.empty(); i++) {
                final Spot s = at(w, w.picture(i));
                assertNotNull(s, w + " " + i);
                assertEquals(Kind.PICTURE, s.kind());
                assertEquals(i, s.slot());
                assertEquals(w.picture(i).distanceTo(EYE), s.far(), 1e-6);
            }
            assertEquals(Kind.BACK, at(w, w.arrow(false)).kind());
            assertEquals(Kind.ON, at(w, w.arrow(true)).kind());
            assertEquals(Kind.WALL, at(w, w.heading()).kind());
        }
    }

    @Test
    void theFirstOneHangsBesideTheDoor() {
        final double door = Doorway.CASTLE.sill().x;
        for (final Wall w : new Wall[] {Wall.WORLDS, Wall.SERVERS}) {
            for (int i = 1; i <= w.empty(); i++) assertTrue(Math.abs(w.picture(0).x - door) <= Math.abs(w.picture(i).x - door) + 1e-9);
            assertTrue(w.picture(0).y > w.picture(w.empty()).y);
        }
    }

    @Test
    void nothingHangsBeforeTheDoorOrInTheSideWalls() {
        final double half = Wall.SIDE / 2 + Wall.FRAME;
        for (final Wall w : new Wall[] {Wall.WORLDS, Wall.SERVERS}) {
            for (int i = 0; i <= w.empty(); i++) {
                final Vec3 p = w.picture(i);
                // the door's own stones end at -2 and 3, the room at -4 and 5
                assertTrue(p.x + half <= -2 && p.x - half >= -4 || p.x - half >= 3 && p.x + half <= 5, w + " " + i + " at " + p.x);
                assertTrue(p.y - half > 101 && p.y + half < 106);
            }
        }
    }

    @Test
    void whatIsNotLookedAtIsNotHit() {
        final Vec3 p = Wall.WORLDS.picture(0);
        assertNull(Wall.WORLDS.spot(EYE, p.subtract(EYE).normalize().scale(-1), 8), "behind the back");
        assertNull(Wall.WORLDS.spot(EYE, p.subtract(EYE).normalize(), 2), "too far");
        assertNull(Wall.WORLDS.spot(p.add(0, 0, -3), new Vec3(0, 0, -1), 8), "from behind the wall");
        assertNull(at(Wall.WORLDS, Doorway.CASTLE.point(0, 1.6, 0)), "the door");
        assertNull(at(Wall.WORLDS, Wall.SERVERS.picture(0)), "the other side");
    }

    @Test
    void pages() {
        assertEquals(5, Wall.WORLDS.room());
        assertEquals(1, Wall.WORLDS.pages(0));
        assertEquals(1, Wall.WORLDS.pages(5));
        assertEquals(2, Wall.WORLDS.pages(6));
        assertEquals(20, Wall.WORLDS.pages(100));
    }
}
