package dev.acemagex.pollard.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A log of 6 blocks, pulled about. */
class TowTest {

    private static final double LONG = 6;
    private static final double NEAR = 1e-9;

    private static double level(final Vec3 a, final Vec3 b) {
        return b.subtract(a).multiply(1, 0, 1).length();
    }

    /** However whoever pulls it walks, its far end stays as far off as it is long, and it never jumps: it goes no farther than they do. */
    @Test
    void theFarEndFollows() {
        Vec3 feet = new Vec3(0, 64, LONG + Tow.BEHIND);
        Tow tow = Tow.taken(new Vec3(0, 64, 0), new Vec3(0, 64, LONG), LONG).after(feet);
        assertTrue(tow.far().distanceTo(new Vec3(0, 64, 0)) < NEAR, "it moves before anybody pulls it: " + tow);
        for (int n = 0; n < 400; n++) {
            final double turn = n * 0.03;
            feet = feet.add(0.2 * Math.cos(turn), 0, 0.2 * Math.sin(turn));
            final Tow next = tow.after(feet);
            assertEquals(LONG + Tow.BEHIND, level(next.far(), feet), NEAR);
            assertTrue(level(tow.far(), next.far()) < 0.2 + NEAR, "it jumps by " + level(tow.far(), next.far()));
            assertEquals(LONG, level(next.far(), next.near()), NEAR);
            tow = next;
        }
    }

    /** Pulled straight on it comes round behind whoever pulls it. */
    @Test
    void itComesRoundBehind() {
        Tow tow = Tow.taken(new Vec3(0, 64, 0), new Vec3(0, 64, LONG), LONG);
        for (int n = 0; n <= 400; n++) tow = tow.after(new Vec3(0.1 * n, 64, LONG));
        assertTrue(tow.pull().x > 0.999, "it points " + tow.pull());
    }

    /** Up a ladder it comes in under them, and is lifted off the ground once it is not long enough; right above its far end it still points somewhere. */
    @Test
    void itReachesNoFartherThanItIsLong() {
        final Tow tow = Tow.taken(new Vec3(0, 64, 0), new Vec3(0, 64, LONG), LONG);
        final Vec3 halfUp = new Vec3(0, 64 + LONG / 2, 5);
        assertEquals(Math.sqrt(27) + Tow.BEHIND, level(tow.after(halfUp).far(), halfUp), NEAR);
        assertEquals(64, tow.after(halfUp).on(64, halfUp).far().y, NEAR);
        final Vec3 high = new Vec3(0, 80, 5);
        assertEquals(80 - LONG, tow.after(high).on(64, high).far().y, NEAR);
        assertEquals(Tow.BEHIND, level(tow.after(high).far(), high), NEAR);
        assertEquals(new Vec3(0, 0, 1), tow.after(new Vec3(0, 65, 0)).pull());
    }
}
