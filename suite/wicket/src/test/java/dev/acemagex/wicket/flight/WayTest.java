package dev.acemagex.wicket.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class WayTest {

    private static final double[][] KEYS = {{0, 2, 99, 190, 180, -8}, {2, 1.5, 98, 150, 180, -7}, {3, 0.5, 103, 40, 170, -3}, {5}};
    private static final Way.Eye PLAYER = new Way.Eye(0.5, 102.62, 4.5, 180, 0);
    private static final Way.Span OPENS = new Way.Span(1, 3);

    private static Way way(final double[]... keys) {
        return new Way(List.of(keys), 1.5, OPENS, 13);
    }

    private static void same(final double[] want, final Way.Eye is) {
        final double[] has = {is.x(), is.y(), is.z(), is.yaw(), is.pitch()};
        for (int i = 0; i < want.length; i++) assertEquals(want[i], has[i], 1e-5, "number " + i + " of " + is);
    }

    /** The script checks that nothing stands in the way, so the game must fly the very same curve. The numbers are the script's. */
    @Test
    void isTheCurveThatTheScriptChecked() {
        final Way w = way(KEYS);
        same(new double[] {1.938750, 98.505917, 186.692500, 180.530833, -7.983667}, w.at(0.7, Double.NaN, PLAYER));
        same(new double[] {0.852000, 101.146240, 80.904000, 173.200000, -4.584000}, w.at(2.6, Double.NaN, PLAYER));
        same(new double[] {0.425750, 103.124630, 8.793000, 175.747500, -0.756000}, w.at(4.1, Double.NaN, PLAYER));
    }

    @Test
    void beginsAtThePictureAndEndsInThePlayersOwnEyes() {
        final Way w = way(KEYS);
        same(new double[] {2, 99, 190, 180, -8}, w.at(-1, Double.NaN, PLAYER));
        same(new double[] {2, 99, 190, 180, -6.5}, w.at(0, -6.5, PLAYER));
        final Way.Eye other = new Way.Eye(3, 104, 7, 95, 20);
        same(new double[] {3, 104, 7, 95, 20}, w.at(5, Double.NaN, other));
        same(new double[] {3, 104, 7, 95, 20}, w.at(99, Double.NaN, other));
    }

    /** The game may call north -180 as well as 180, and gives a player any number of turns. */
    @Test
    void neverTurnsTheLongWayRound() {
        final Way w = way(KEYS);
        for (final double yaw : new double[] {-180, 180, 540, -900}) {
            double before = w.at(0, Double.NaN, PLAYER).yaw();
            for (int i = 0; i <= 500; i++) {
                final double t = i / 100.0;
                final double now = w.at(t, Double.NaN, new Way.Eye(0.5, 102.62, 4.5, yaw, 0)).yaw();
                assertTrue(Math.abs(now - before) < 1, "from " + before + " to " + now + " at " + t + " for a player at " + yaw);
                before = now;
            }
            assertEquals(0, Math.IEEEremainder(before - yaw, 360), 1e-6);
        }
    }

    @Test
    void thePictureIsGoneWhenTheFlightBegins() {
        final Way w = way(KEYS);
        assertEquals(0, w.seen(-1.5));
        assertEquals(0.5, w.seen(-0.75), 1e-9);
        assertEquals(1, w.seen(0));
    }

    @Test
    void theGateOpensAndStaysOpen() {
        final Way w = way(KEYS);
        assertEquals(0, w.gate(-1));
        assertEquals(0.5, w.gate(2), 1e-9);
        assertEquals(1, w.gate(3));
        assertEquals(1, w.gate(5));
    }

    /** Out of the door: from where the world was seen last, slowly at both ends, and never beside the straight line. */
    @Test
    void drawsBackFromTheDoorToThePlayer() {
        final Way.Eye door = new Way.Eye(0.5, 102.62, -0.5, 178, 25);
        final Way w = Way.to(door, 1.2);
        same(new double[] {0.5, 102.62, -0.5, 178, 25}, w.at(0, Double.NaN, PLAYER));
        same(new double[] {0.5, 102.62, 2, 179, 12.5}, w.at(0.6, Double.NaN, PLAYER));
        same(new double[] {0.5, 102.62, 4.5, 180, 0}, w.at(1.2, Double.NaN, PLAYER));
    }

    @Test
    void refusesWhatIsNoWay() {
        assertThrows(IllegalArgumentException.class, () -> way(new double[] {0}), "one key");
        assertThrows(IllegalArgumentException.class, () -> way(KEYS[0], KEYS[1]), "it must end in the player");
        assertThrows(IllegalArgumentException.class, () -> way(KEYS[1], KEYS[3]), "it must begin at 0");
        assertThrows(IllegalArgumentException.class, () -> way(KEYS[0], KEYS[2], KEYS[1], KEYS[3]), "back in time");
        assertThrows(IllegalArgumentException.class, () -> way(KEYS[0], new double[] {1, 2, 3}, KEYS[3]), "a number is missing");
    }
}
