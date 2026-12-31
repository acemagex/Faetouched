package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.wicket.doorway.Doorway.Arrival;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class DoorwayTest {

    private static final Doorway DOOR = Doorway.CASTLE;

    private static void same(final Vec3 a, final Vec3 b) {
        assertTrue(a.distanceTo(b) < 1e-6, a + " is not " + b);
    }

    @Test
    void theOneBeforeTheCastlesDoorLooksNorth() {
        same(new Vec3(0, 0, -1), Doorway.ahead(DOOR.yaw()));
        same(new Vec3(1, 0, 0), Doorway.right(DOOR.yaw()));
        final Doorway.Place p = DOOR.place(new Vec3(1.5, 102, 2.5));
        assertEquals(1, p.right(), 1e-6);
        assertEquals(1, p.up(), 1e-6);
        assertEquals(-3, p.ahead(), 1e-6);
        same(new Vec3(1.5, 102, 2.5), DOOR.point(p.right(), p.up(), p.ahead()));
    }

    @Test
    void theSillIsWhereTheOtherOneStands() {
        for (final float yaw : new float[] {0, 37, 90, 180, -135, 725}) {
            final Arrival to = new Arrival(new Vec3(-200.25, 64, 900.5), yaw);
            same(to.at(), DOOR.through(DOOR.sill(), to));
            // two steps ahead stay two steps ahead, for whoever stands there
            same(to.at().add(Doorway.ahead(yaw).scale(2)), DOOR.through(DOOR.point(0, 0, 2), to));
            same(to.at().add(Doorway.right(yaw).scale(1.5)).add(0, 1.6, 0), DOOR.through(DOOR.point(1.5, 1.6, 0), to));
            // who looks straight through looks as the other one does
            assertEquals(yaw, DOOR.through(DOOR.yaw(), to), 1e-4);
            assertEquals(yaw + 20, DOOR.through(DOOR.yaw() + 20, to), 1e-4);
            // and a step goes where the look goes
            final Vec3 step = Doorway.ahead(200).scale(0.2).add(0, -0.1, 0);
            same(Doorway.ahead(DOOR.through(200F, to)).scale(0.2).add(0, -0.1, 0), DOOR.throughTurned(step, to));
        }
    }

    @Test
    void onlyTheOpeningLetsThrough() {
        final double eye = 1.62;
        assertTrue(DOOR.within(DOOR.point(0, eye, 0.001)));
        assertTrue(DOOR.within(DOOR.point(1.4, 3.9, 0.45)));
        assertFalse(DOOR.within(DOOR.point(0, eye, -0.001)), "still before it");
        assertFalse(DOOR.within(DOOR.point(1.6, eye, 0.2)), "beside it");
        assertFalse(DOOR.within(DOOR.point(0, 4.1, 0.2)), "above it");
        assertFalse(DOOR.within(DOOR.point(0, eye, 3)), "somewhere behind the wall");
    }

    @Test
    void itsBoxHoldsTheOpening() {
        assertTrue(DOOR.box().inflate(1e-6).contains(DOOR.point(-1.5, 0, 0)));
        assertTrue(DOOR.box().inflate(1e-6).contains(DOOR.point(1.5, 4, 0.45)));
        assertEquals(3 * 4 * 0.45, DOOR.box().getXsize() * DOOR.box().getYsize() * DOOR.box().getZsize(), 1e-6);
    }
}
