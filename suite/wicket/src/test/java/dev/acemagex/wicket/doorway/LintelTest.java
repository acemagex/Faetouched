package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class LintelTest {

    private static final Doorway DOOR = Doorway.CASTLE;
    private static final double LINE = 10;

    /** The words with so many lines under the name, and the bar between them. */
    private static double high(final int lines) {
        return lines * LINE * Feel.OVER_DOOR_WORDS + Feel.OVER_DOOR_FREE + Feel.BAR_HIGH + Feel.OVER_DOOR_FREE + LINE * Feel.OVER_DOOR_NAME;
    }

    private static double inView(final double ahead, final double half) {
        return 1.62 + (-ahead - Feel.BEFORE_DOOR) * Math.tan(Math.toRadians(half));
    }

    @Test
    void allOfThemAreInViewFromWhereOneArrives() {
        // the eye of whoever has just come in and looks straight ahead, in the game's own field of view of 70 degrees
        final double ahead = DOOR.place(new Vec3(0.5, 102.62, 4.5)).ahead();
        // two lines under the name, as many as a reason for a failure needs
        for (int lines = 1; lines < 3; lines++) {
            final double up = Lintel.up(DOOR, ahead, 35, high(lines)), top = DOOR.high() + up + high(lines);
            assertTrue(top < inView(ahead, 35), top + " is over " + inView(ahead, 35));
            assertTrue(up >= Feel.OVER_DOOR, "and none hangs in the way through");
        }
        assertTrue(Feel.BEFORE_DOOR > Feel.STONES, "and they hang before its stones");
    }

    @Test
    void fromFartherAwayTheyHangOverTheFrame() {
        final double up = Lintel.up(DOOR, -6.5, 35, high(1));
        assertEquals(Feel.OVER_FRAME, up);
        assertTrue(DOOR.high() + up + high(1) < inView(-6.5, 35), "and are in view there too");
        assertTrue(up > 1, "the frame is a block high");
    }

    @Test
    void theyGoThereWithoutALeap() {
        double before = Lintel.up(DOOR, 0, 35, high(1));
        assertEquals(Feel.OVER_DOOR, before, "right before the door they are as low as they get");
        for (double ahead = 0; ahead > -12; ahead -= 0.01) {
            final double up = Lintel.up(DOOR, ahead, 35, high(1));
            assertTrue(up >= before && up - before < 0.02, "from " + before + " to " + up);
            before = up;
        }
    }
}
