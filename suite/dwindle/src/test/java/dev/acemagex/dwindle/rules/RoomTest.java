package dev.acemagex.dwindle.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The order of the search, on lands made up here: walls are boxes, and the floor is everywhere at 0. */
class RoomTest {

    /** A box that nothing goes through: from x, y, z to x, y, z. */
    private record Wall(double x0, double y0, double z0, double x1, double y1, double z1) {
        boolean meets(final double ax, final double ay, final double az, final double bx, final double by, final double bz) {
            return bx > x0 + 1e-7 && ax < x1 - 1e-7 && by > y0 + 1e-7 && ay < y1 - 1e-7 && bz > z0 + 1e-7 && az < z1 - 1e-7;
        }
    }

    /** A body of 0.6 by 1.8, seen from a point by lines that are tried in short steps. */
    private record Land(double ex, double ey, double ez, Wall... walls) implements Room.Ground {
        @Override
        public boolean fits(final double x, final double y, final double z) {
            if (y < 0) return false;
            for (final Wall w : walls) if (w.meets(x - 0.3, y, z - 0.3, x + 0.3, y + 1.8, z + 0.3)) return false;
            return true;
        }

        @Override
        public boolean sees(final double x, final double y, final double z) {
            return Room.SEEN_AT.stream().anyMatch(part -> reaches(x, y + 1.8 * part, z));
        }

        private boolean reaches(final double x, final double y, final double z) {
            for (int i = 0; i <= 400; i++) {
                final double t = i / 400.0;
                final double px = ex + (x - ex) * t;
                final double py = ey + (y - ey) * t;
                final double pz = ez + (z - ez) * t;
                for (final Wall w : walls) if (w.meets(px, py, pz, px, py, pz)) return false;
            }
            return true;
        }
    }

    private static final double HALF = 0.3;
    private static final double EYE = 1.62 / 16;

    /** A body of a sixteenth, which must have a floor or a block under it. */
    private static Room.Ground small(final Wall... walls) {
        final Land land = new Land(0, 0, 0, walls);
        return new Room.Ground() {
            @Override
            public boolean fits(final double x, final double y, final double z) {
                if (y < 0) return false;
                for (final Wall w : land.walls()) if (w.meets(x - 0.3 / 16, y, z - 0.3 / 16, x + 0.3 / 16, y + 1.8 / 16, z + 0.3 / 16)) return false;
                return true;
            }

            @Override
            public boolean sees(final double x, final double y, final double z) {
                throw new AssertionError("a body in a block sees nothing");
            }
        };
    }

    @Test
    void aBlockSetDownOnItLeavesItBesideOrOnTop() {
        final Wall sand = new Wall(0, 0, 0, 1, 1, 1);
        final Room.Spot beside = Room.out(small(sand), 0.5, 0, 0.5).orElseThrow();
        assertEquals(0, beside.y());
        assertTrue(Math.hypot(beside.x() - 0.5, beside.z() - 0.5) < 0.7, "close by: " + beside);
        // walls of a block about it: up, and not through one
        final Room.Spot top = Room.out(small(sand, new Wall(-1, 0, -1, 0, 9, 2), new Wall(1, 0, -1, 2, 9, 2), new Wall(0, 0, -1, 1, 9, 0), new Wall(0, 0, 1, 1, 9, 2)), 0.1, 0, 0.5).orElseThrow();
        assertEquals(1, top.y());
        assertTrue(top.x() > 0 && top.x() < 1 && top.z() > 0 && top.z() < 1, "on the sand: " + top);
        assertEquals(Optional.empty(), Room.out(small(new Wall(-9, -9, -9, 9, 9, 9)), 0.5, 0, 0.5));
    }

    @Test
    void inTheOpenItGrowsWhereItStands() {
        assertEquals(Optional.of(new Room.Spot(3.2, 0, 4.7)), Room.aside(new Land(3.2, EYE, 4.7), 3.2, 0, 4.7, HALF, Room.FINE));
    }

    @Test
    void besideAWallItMovesAsideAsLittleAsWillDo() {
        // the wall's face is at x 1, the small body touches it
        final double x = 1 + 0.6 / 32;
        final Land land = new Land(x, EYE, 0.5, new Wall(0, 0, -9, 1, 9, 9));
        final Room.Spot at = Room.aside(land, x, 0, 0.5, HALF, Room.FINE).orElseThrow();
        assertEquals(0.5, at.z());
        assertTrue(at.x() >= 1.3 - 1e-6 && at.x() < 1.33, "just clear of the wall: " + at);
        // in a corner of two walls, and in a passage one block wide
        assertTrue(Room.aside(new Land(x, EYE, x, new Wall(0, 0, -9, 1, 9, 9), new Wall(-9, 0, 0, 9, 9, 1)), x, 0, x, HALF, Room.COARSE).isPresent());
        assertTrue(Room.aside(new Land(x, EYE, 0.5, new Wall(0, 0, -9, 1, 9, 9), new Wall(2, 0, -9, 3, 9, 9)), x, 0, 0.5, HALF, Room.COARSE).isPresent());
    }

    /** The spot it grew from stays inside the grown body, so a thin wall between is always in its way. */
    @Test
    void movingAsideNeverLeadsThroughAThinWall() {
        // a pane an eighth thick, right beside the body; on its own side there is no room at all
        final double x = 0.5 - 0.6 / 32;
        final Land land = new Land(x, EYE, 0.5, new Wall(0.5, 0, -9, 0.625, 9, 9), new Wall(-9, 0, -9, 0.4, 9, 9));
        assertEquals(Optional.empty(), Room.aside(land, x, 0, 0.5, HALF, Room.FINE));
        assertEquals(Optional.empty(), Room.seen(land, x, 0, 0.5));
    }

    @Test
    void fromAMouseHoleItGrowsInTheRoomItSees() {
        // a hole of a quarter by a quarter, one block deep, in a wall from x 0 to 1; the room is beyond x 1
        final Land land = new Land(0.5, EYE, 0.5, new Wall(0, 0, -9, 1, 9, 0.375), new Wall(0, 0, 0.625, 1, 9, 9), new Wall(0, 0.25, -9, 1, 9, 9), new Wall(-9, 0, -9, 0, 9, 9));
        assertEquals(Optional.empty(), Room.aside(land, 0.5, 0, 0.5, HALF, Room.FINE));
        assertEquals(Optional.of(new Room.Spot(1.5, 0, 0.5)), Room.seen(land, 0.5, 0, 0.5));
    }

    @Test
    void aRoomBehindAWallIsNotTaken() {
        // shut in a hole: the nearest free spot is behind a wall of a quarter block
        final Land land = new Land(0.5, EYE, 0.5, new Wall(-9, 0.3, -9, 9, 9, 0.75), new Wall(-9, 0, 0.75, 9, 9, 1), new Wall(-9, 0, -9, 9, 9, 0.25), new Wall(-9, 0, -9, 0.25, 9, 9),
                new Wall(0.75, 0, -9, 9, 9, 1));
        assertTrue(land.fits(0.7, 0, 1.5), "there is a free spot behind it");
        assertEquals(Optional.empty(), Room.seen(land, 0.5, 0, 0.5));
    }

    @Test
    void ofTwoSpotsItTakesTheNearer() {
        final Room.Spot near = new Room.Spot(1.5, 0, 0.5);
        final Room.Spot far = new Room.Spot(0.5, 0, 2.5);
        for (final boolean hidden : new boolean[] {false, true}) {
            final Optional<Room.Spot> at = Room.seen(new Room.Ground() {
                @Override
                public boolean fits(final double x, final double y, final double z) {
                    return near.equals(new Room.Spot(x, y, z)) || far.equals(new Room.Spot(x, y, z));
                }

                @Override
                public boolean sees(final double x, final double y, final double z) {
                    return !hidden || far.equals(new Room.Spot(x, y, z));
                }
            }, 0.5, 0, 0.5);
            assertEquals(Optional.of(hidden ? far : near), at);
        }
    }
}
