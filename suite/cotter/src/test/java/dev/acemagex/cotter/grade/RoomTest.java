package dev.acemagex.cotter.grade;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Whether several results fit together, on stand-ins: "brass/40" is brass of the grade 40, of which one place holds 64. */
class RoomTest {

    private record Thing(String what, int count) { }

    private static final Thing NONE = new Thing("", 0);

    private static final Room.Kind<Thing> KIND = new Room.Kind<>() {
        @Override
        public boolean same(final Thing one, final Thing other) {
            return one.what.equals(other.what);
        }

        @Override
        public boolean alike(final Thing one, final Thing other) {
            return one.what.split("/")[0].equals(other.what.split("/")[0]);
        }

        @Override
        public int count(final Thing thing) {
            return thing.count;
        }

        @Override
        public int most(final Thing thing) {
            return 64;
        }
    };

    private static Thing of(final String what, final int count) {
        return new Thing(what, count);
    }

    private static boolean slots(final List<Thing> there, final Thing... coming) {
        return Room.forAll(there, List.of(coming), KIND, false);
    }

    private static boolean tanks(final List<Thing> there, final Thing... coming) {
        return Room.forAll(there, List.of(coming), KIND, true);
    }

    @Test
    void twoThatNeedTheSameFreePlaceDoNotFit() {
        assertTrue(slots(List.of(NONE, of("mud", 1)), of("brass/40", 1)));
        assertFalse(slots(List.of(NONE, of("mud", 1)), of("brass/40", 1), of("brass/41", 1)));
        assertTrue(slots(List.of(NONE, of("mud", 1)), of("brass/40", 1), of("brass/40", 1)), "the second lies on the first");
        assertTrue(slots(List.of(NONE, NONE), of("brass/40", 1), of("brass/41", 1)));
    }

    @Test
    void whatLiesThereCounts() {
        assertTrue(slots(List.of(of("brass/40", 60)), of("brass/40", 4)));
        assertFalse(slots(List.of(of("brass/40", 60)), of("brass/40", 5)));
        assertFalse(slots(List.of(of("brass/40", 60)), of("brass/40", 4), of("brass/40", 1)));
        // Create never lays the rest of a stack into another slot while the same lies in one
        assertFalse(slots(List.of(of("brass/40", 60), NONE), of("brass/40", 5)));
        assertTrue(slots(List.of(of("mud", 64)), of("brass/40", 0)), "nothing needs no place");
    }

    @Test
    void aFluidGoesOnIntoTheNextTank() {
        assertTrue(tanks(List.of(NONE, NONE), of("dye", 100)));
        assertFalse(slots(List.of(NONE, NONE), of("dye", 100)));
        assertFalse(tanks(List.of(NONE, of("mud", 1)), of("dye", 100)));
        assertFalse(tanks(List.of(NONE, NONE), of("dye", 100), of("mud", 1)), "both are taken by then");
    }

    @Test
    void anotherGradeMightFitWhereThisDoesNot() {
        final List<Thing> full = List.of(of("brass/40", 10), of("mud", 1));
        assertFalse(slots(full, of("brass/41", 1)));
        assertTrue(Room.maybe(full, List.of(of("brass/41", 1)), KIND));
        assertFalse(Room.maybe(full, List.of(of("iron/40", 1)), KIND));
        assertFalse(Room.maybe(List.of(of("brass/40", 64), of("mud", 1)), List.of(of("brass/41", 1)), KIND), "not with any grade");
        assertTrue(Room.maybe(List.of(NONE), List.of(of("iron/40", 1), of("brass/41", 1)), KIND), "each by itself");
        assertTrue(Room.maybe(full, List.of(of("iron/40", 0)), KIND));
    }
}
