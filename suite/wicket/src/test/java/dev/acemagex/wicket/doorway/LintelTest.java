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
            assertTrue(top + Feel.SHADE_OUT < inView(ahead, 35), top + " with its plate is over " + inView(ahead, 35));
            if (lines == 1) assertTrue(top + 0.1 < inView(ahead, 35), "and the name isn't at the very edge: " + top + " of " + inView(ahead, 35));
            assertTrue(up >= Feel.SHADE_OUT, "and nothing of it hangs in the way through");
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
    void beforeTheGoldTheyHaveADarkPlateBehindThem() {
        final double ahead = DOOR.place(new Vec3(0.5, 102.62, 4.5)).ahead();
        for (int lines = 1; lines <= 2; lines++) assertEquals(1, Lintel.shade(Lintel.up(DOOR, ahead, 35, high(lines))), "from where one arrives");
        assertEquals(1, Lintel.shade(Feel.OVER_DOOR), "right before the door");
        assertEquals(0, Lintel.shade(Feel.OVER_FRAME), "over the frame there is nothing behind them but stone");
        assertTrue(Lintel.shade(Feel.OVER_FRAME - 0.05) < 0.2, "and it comes little by little");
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
