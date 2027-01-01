package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.wicket.doorway.Doorway.Arrival;
import net.minecraft.world.phys.AABB;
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
    void whoeverComesBackStandsInTheOpeningAndOnTheFloor() {
        // as wide and high as a player
        final double w = 0.6, h = 1.8;
        same(new Vec3(0.9, 101, -0.4), DOOR.standing(new Vec3(0.9, 101, -0.4), w, h));
        same(new Vec3(1.69, 101, -0.5), DOOR.standing(new Vec3(2.1, 100.2, -0.7), w, h));
        final Vec3 high = DOOR.standing(new Vec3(-3, 109, 0.2), w, h);
        assertTrue(high.y + h <= DOOR.sill().y + DOOR.high() - 1 + 1e-6, "under the stones in the corners: " + high);
        assertTrue(high.x - w / 2 > DOOR.sill().x - DOOR.wide() / 2, "and beside those at the side: " + high);
    }

    @Test
    void theWayBackIsTheWayOutTurnedRound() {
        final Arrival out = new Arrival(new Vec3(-200.25, 71, 33.5), 37);
        final Doorway there = new Doorway(out.at(), out.yaw() + 180, DOOR.wide(), DOOR.high(), DOOR.deep());
        final Arrival hall = new Arrival(DOOR.sill(), DOOR.yaw() + 180);
        final Vec3 p = new Vec3(0.8, 101.3, -0.6);
        same(p, there.through(DOOR.through(p, out), hall));
        assertEquals(0, Math.IEEEremainder(there.through(DOOR.through(12F, out), hall) - 12, 360), 1e-4, "the look too");
    }

    @Test
    void theWordsOverTheDoorAreInViewFromWhereOneArrives() {
        // the eye of whoever has just come in and looks straight ahead, in the game's own field of view of 70 degrees
        final Doorway.Place eye = DOOR.place(new Vec3(0.5, 102.62, 4.5));
        final double inView = eye.up() + (-eye.ahead() - Feel.BEFORE_DOOR) * Math.tan(Math.toRadians(35)), line = 10;
        // two lines under the name, as many as a reason for a failure needs
        final double top = DOOR.high() + Feel.OVER_DOOR + 2 * line * Feel.OVER_DOOR_WORDS + Feel.OVER_DOOR_FREE + line * Feel.OVER_DOOR_NAME;
        assertTrue(top < inView, top + " is over " + inView);
        assertTrue(Feel.BEFORE_DOOR > DOOR.deep(), "and they hang before its stones");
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
    void whatStandsWhollyBeforeTheDoorOverThereIsTold() {
        // looks along +z
        final Arrival south = new Arrival(new Vec3(10.5, 64, 10.5), 0);
        assertTrue(south.isBefore(new AABB(10, 64, 9, 11, 65, 10)));
        assertTrue(south.isBefore(new AABB(0, 64, 9.5, 21, 65, 10.5)), "up to the plane, however wide");
        assertFalse(south.isBefore(new AABB(10, 64, 10, 11, 65, 11)), "the plane goes through it");
        assertFalse(south.isBefore(new AABB(10, 64, 12, 11, 65, 13)));
        // looks along -x and +z: a corner that reaches over the plane counts
        final Arrival aslant = new Arrival(new Vec3(0, 64, 0), 45);
        assertTrue(aslant.isBefore(new AABB(1, 64, -1, 2, 65, 0)));
        assertFalse(aslant.isBefore(new AABB(0, 64, -1, 1, 65, 0.5)));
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

    @Test
    void howFarOneIsFromTheOpening() {
        assertEquals(0, DOOR.away(DOOR.point(1, 2, 0.2)), 1e-9, "in it");
        assertEquals(2, DOOR.away(DOOR.point(-1, 0, -2)), 1e-9, "before it");
        assertEquals(5, DOOR.away(DOOR.point(DOOR.wide() / 2 + 3, 1, -4)), 1e-9, "before it and beside it");
        assertEquals(1, DOOR.away(DOOR.point(0, DOOR.high() + 1, 0)), 1e-9, "over it");
    }
}
