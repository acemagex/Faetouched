package net.faetouched.fixes.fix.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Flights as the game makes them ({@code LivingEntity.travel}, 1.21.1) with the pull of Icarus' wings, tick by tick, held by our air.
 * The same flights stand in {@code reference/research/2026-12-30-flight-speed/speeds.js}, which gave the figures below.
 */
class AirBrakeTest {

    private static final double TICKS = 20;
    private static final AirBrake AIR = air(FlightSettings.LEVEL, FlightSettings.DIVE, FlightSettings.CLIMB);
    private static final double WINGS = 0.0125;

    private static AirBrake air(double level, double dive, double climb) {
        return new AirBrake(level / TICKS, dive / TICKS, climb / TICKS, FlightSettings.BEGINS, FlightSettings.LOSES);
    }

    /** One who glides: their speed, what it was a tick ago as the air gave it, and the way they have made. */
    private static final class Glider {
        private final AirBrake air;
        private final double pace;
        private final double wings;
        private double x;
        private double y;
        private double last = -1;
        /** The least that the air has left of a speed in one tick, gains aside. */
        private double kept = 1;
        private double ahead;
        private double up;

        private Glider(AirBrake air, double pace, double wings) {
            this.air = air;
            this.pace = pace;
            this.wings = wings;
        }

        private void fly(int ticks, double lookUp) {
            final double pitch = Math.toRadians(-lookUp);
            for (int i = 0; i < ticks; i++) tick(pitch, Math.cos(pitch) * pace, -Math.sin(pitch) * pace);
        }

        private void tick(double pitch, double lookX, double lookY) {
            final double was = Math.abs(x);
            final double lift = Math.cos(pitch) * Math.cos(pitch);
            y += 0.08 * pace * (-1 + lift * 0.75);
            if (y < 0) {
                final double turned = y * -0.1 * lift;
                x += turned;
                y += turned;
            }
            if (pitch < 0) {
                final double risen = was * -Math.sin(pitch) * 0.04;
                x -= risen;
                y += risen * 3.2;
            }
            x += (was - x) * 0.1;
            x *= 0.99;
            y *= 0.98;
            final double now = Math.hypot(x, y);
            final double held = air.hold(last < 0 ? now : last, Math.abs(x), y);
            assertTrue(held <= now, "the air never pushes");
            if (last > 0) kept = Math.min(kept, held / Math.min(now, last));
            if (now > 0) {
                x *= held / now;
                y *= held / now;
            }
            last = held;
            ahead = x * TICKS;
            up = y * TICKS;
            x += lookX * wings + (lookX * 1.5 - x) * wings;
            y += lookY * wings + (lookY * 1.5 - y) * wings;
        }

        private double share() {
            return air.share(Math.abs(ahead) / TICKS, up / TICKS);
        }
    }

    private static Glider settled(AirBrake air, double pace, double lookUp) {
        final Glider glider = new Glider(air, pace, WINGS);
        glider.fly(3000, lookUp);
        return glider;
    }

    @Test
    void withTheNumbersAsTheyShip() {
        final Glider level = settled(AIR, FlightSettings.PACE, 5.5);
        assertEquals(10.1, level.ahead, 0.1);
        assertEquals(0, level.up, 0.05);
        assertEquals(16.0, settled(AIR, FlightSettings.PACE, 0).ahead, 0.1);
        assertEquals(-27.0, settled(AIR, FlightSettings.PACE, -90).up, 0.1);
        assertEquals(19.9, settled(AIR, FlightSettings.PACE, -24).ahead, 0.1);
    }

    /** At the game's own pace every look but the steepest would go faster than the limit: none does, and they come close to it. */
    @Test
    void nobodySettlesOverTheLimit() {
        for (double look = -90; look <= 90; look += 5) {
            final Glider glider = settled(AIR, 1, look);
            assertTrue(glider.share() <= 1 + 1e-9, "looking " + look + " up: " + glider.share() + " of the limit");
            assertTrue(Math.abs(glider.ahead) <= FlightSettings.LEVEL + 1e-9, "looking " + look + " up: " + glider.ahead + " ahead");
        }
        assertEquals(FlightSettings.LEVEL, settled(AIR, 1, 0).ahead, 0.2);
        assertEquals(-FlightSettings.DIVE, settled(AIR, 1, -90).up, 0.2);
    }

    /** Far below the limit the air is the game's own, bit for bit. */
    @Test
    void whoeverIsSlowFeelsNothing() {
        final double ahead = 0.7 * FlightSettings.LEVEL / TICKS;
        assertEquals(ahead, AIR.hold(0, ahead, 0));
        assertEquals(0, AIR.hold(0, 0, 0));
    }

    /** What feels like a wall is a speed that is gone at once: here the largest loss in a tick is a twentieth of what is too much. */
    @Test
    void aFallIsSlowedLittleByLittle() {
        final Glider glider = new Glider(AIR, FlightSettings.PACE, WINGS);
        glider.y = -3.9;
        glider.fly(100, 5);
        assertTrue(glider.kept < 0.98, "it was braked at all: " + glider.kept);
        assertTrue(glider.kept >= 1 - FlightSettings.LOSES, "in one tick the air left only " + glider.kept);
        assertTrue(Math.hypot(glider.ahead, glider.up) < FlightSettings.LEVEL, "after five seconds it is down to " + glider.ahead);
    }

    /** One push of a rocket or a dash: it lifts a slow flight to the limit and no further. */
    @Test
    void noPushThrowsAnyoneOverTheLimit() {
        final double level = FlightSettings.LEVEL / TICKS;
        assertEquals(level, AIR.hold(0.2, 5, 0), 1e-12);
        assertEquals(level, AIR.hold(level, 5, 0), 0.05 * 5, "who was at it stays near it");
        assertTrue(AIR.hold(level * 1.5, 5, 0) <= level * 1.5, "who was over it gains nothing");
    }

    /** A tiny player's flight is the same flight, a quarter as fast. */
    @Test
    void aSmallBodyIsHeldByItsOwnMeasure() {
        for (final double[] step : new double[][] {{0.2, 1.4, -0.3}, {1.2, 1.1, 0.2}, {0.9, 0.3, -2}, {0, 0.1, 0.1}}) {
            assertEquals(AIR.hold(step[0], step[1], step[2]) / 4, AIR.at(0.25).hold(step[0] / 4, step[1] / 4, step[2] / 4), 1e-12);
        }
    }

    /** Whoever flies by the rules never empties the server's allowance, however they swing. */
    @Test
    void anHonestFlightIsNeverSetBack() {
        for (final double pace : new double[] {FlightSettings.PACE, 1}) {
            for (int down = -90; down <= 0; down += 15) {
                for (int up = 0; up <= 60; up += 15) {
                    for (final int ticks : new int[] {10, 40, 100}) {
                        final FlightAllowance allowance = new FlightAllowance();
                        final Glider glider = new Glider(AIR, pace, WINGS);
                        glider.y = -3.9; // out of a fall as fast as there is
                        for (int i = 0; i < 2400; i++) {
                            glider.fly(1, i / ticks % 2 == 0 ? down : up);
                            assertTrue(allowance.takes(glider.share(), i * 50L, 50, FlightSettings.PATIENCE * TICKS, FlightSettings.SPARE),
                                    "pace " + pace + ", from " + down + " to " + up + " every " + ticks + " ticks, set back in tick " + i);
                        }
                    }
                }
            }
        }
    }
}
