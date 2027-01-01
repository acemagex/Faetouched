package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class LintelTest {

    private static final Doorway DOOR = Doorway.CASTLE;
    private static final double LINE = 10;
    /** How far the eye of whoever has just come in is from the door, and of whoever comes into a castle that was saved before 0.10.1. */
    private static final double ENTRY = DOOR.place(new Vec3(0.5, 102.62, 6)).ahead(), ONCE = DOOR.place(new Vec3(0.5, 102.62, 4.5)).ahead();

    /** The words with so many lines under the name, and the bar between them. */
    private static double high(final int lines) {
        return lines * LINE * Feel.OVER_DOOR_WORDS + Feel.OVER_DOOR_FREE + Feel.BAR_HIGH + Feel.OVER_DOOR_FREE + LINE * Feel.OVER_DOOR_NAME;
    }

    /** The highest that is in view so far before the door's plane. */
    private static double inView(final double ahead, final double before, final double half) {
        return 1.62 + (-ahead - before) * Math.tan(Math.toRadians(half));
    }

    @Test
    void allOfThemAreInViewFromWhereOneArrives() {
        // whoever looks straight ahead, in the game's own field of view of 70 degrees
        for (final double ahead : new double[] {ENTRY, ONCE}) {
            final double seen = inView(ahead, Feel.BEFORE_DOOR, 35);
            // two lines under the name, as many as a reason for a failure needs
            for (int lines = 1; lines < 3; lines++) {
                final double up = Lintel.up(DOOR, ahead, 35, high(lines)), top = DOOR.high() + up + high(lines);
                assertTrue(top + Feel.SHADE_OUT < seen, top + " with its plate is over " + seen);
                if (lines == 1) assertTrue(top + 0.1 < seen, "and the name isn't at the very edge: " + top + " of " + seen);
                assertTrue(up >= Feel.SHADE_OUT, "and nothing of it hangs in the way through");
            }
        }
        assertTrue(Feel.BEFORE_DOOR > Feel.STONES, "and they hang before its stones");
    }

    @Test
    void fromWhereOneArrivesTheWholeFrameIsInViewAndTheyHangOverIt() {
        assertTrue(DOOR.high() + 1 < inView(ENTRY, Feel.STONES, 35), "the frame is a block high");
        assertEquals(Feel.OVER_FRAME, Lintel.up(DOOR, ENTRY, 35, high(1)));
        assertTrue(Feel.OVER_FRAME > 1);
        assertTrue(DOOR.high() + 1 > inView(ONCE, Feel.STONES, 35), "control: from a block and a half nearer it isn't");
    }

    @Test
    void beforeTheGoldTheyHaveADarkPlateBehindThem() {
        for (int lines = 1; lines <= 2; lines++) assertEquals(1, Lintel.shade(Lintel.up(DOOR, ONCE, 35, high(lines))), "from nearer by");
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
