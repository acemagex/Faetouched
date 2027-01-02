package dev.acemagex.stint.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.junit.jupiter.api.Test;

/** Where the words beside a piece of work stand (0.22.0). */
class WordPlaceTest {

    private static final int WIDE = 480;
    private static final int HIGH = 270;

    /** Seen from the origin, looking north (towards smaller z), as the game's camera does. */
    private static WordPlace.View north(final Vec3 eye) {
        return new WordPlace.View(new Matrix4f().perspective((float) Math.toRadians(70), (float) WIDE / HIGH, 0.05F, 100), eye);
    }

    @Test
    void theyStandRightOfTheWorkAsItIsSeen() {
        final Vec3 eye = new Vec3(0.5, 1.6, 3);
        final Vector2f at = WordPlace.besideOf(north(eye), new AABB(0, 0, 0, 1, 2, 1), WIDE, HIGH);
        // the near face's right edge: half a block to the right, two blocks away
        final float halfHigh = (float) Math.tan(Math.toRadians(35)) * 2;
        assertEquals(WIDE / 2F + 0.5F / halfHigh * HIGH / 2F, at.x, 0.5F);
        // a tall piece's words hang a little under the eye's height, not at its middle or foot
        assertTrue(at.y > HIGH / 2F && at.y < HIGH / 2F + 12, "at " + at.y);
    }

    @Test
    void workBelowTheEyeHasThemAtItsTop() {
        final WordPlace.View v = north(new Vec3(0.5, 1.6, 3));
        final Vector2f low = WordPlace.besideOf(v, new AABB(0, -1, 0, 1, 0, 1), WIDE, HIGH);
        assertEquals(v.seen(new Vec3(0.5, -0.1, 0.5), WIDE, HIGH).orElseThrow().y, low.y, 0.01F);
    }

    @Test
    void withTheWorkAllAroundTheyStandAtTheCrosshair() {
        final Vector2f at = WordPlace.besideOf(north(new Vec3(0.5, 1, 0.9)), new AABB(0, 0, 0, 1, 2, 1), WIDE, HIGH);
        assertEquals(new Vector2f(WIDE / 2F, HIGH / 2F), at);
    }

    @Test
    void besideWorkLookedAwayFromTheyKeepToItsSide() {
        final int widest = WordPlace.room(WIDE);
        final Vec3 eye = new Vec3(0.5, 1.6, 3);
        final WordPlace left = WordPlace.passed(north(eye), new AABB(-2, 0, 0, -1, 2, 1), WIDE, HIGH, widest, 2).orElseThrow();
        assertTrue(left.x() >= WordPlace.EDGE && left.x() + widest <= WIDE / 2 - WordPlace.CLEAR, "left of the crosshair: " + left);
        final WordPlace right = WordPlace.passed(north(eye), new AABB(1, 0, 0, 2, 2, 1), WIDE, HIGH, widest, 2).orElseThrow();
        assertTrue(right.x() >= WIDE / 2 + WordPlace.CLEAR && right.x() + widest <= WIDE - WordPlace.EDGE, "right of it: " + right);
        assertTrue(WordPlace.passed(north(eye), new AABB(-9, 0, 0, -8, 2, 1), WIDE, HIGH, widest, 2).isEmpty(), "off the screen");
        assertTrue(WordPlace.passed(north(eye), new AABB(0, 0, 4, 1, 2, 5), WIDE, HIGH, widest, 2).isEmpty(), "behind the player");
    }

    @Test
    void neverOffTheScreenNorOverTheCrosshair() {
        for (int wide = 320; wide <= 1280; wide += 40) {
            final int room = WordPlace.room(wide);
            for (int widest = 10; widest <= room; widest += 7) {
                for (int x = -200; x <= wide + 200; x += 13) {
                    for (int y = -100; y <= 300; y += 25) {
                        final WordPlace b = WordPlace.of(wide, 240, widest, 2, new Vector2f(x, y));
                        assertTrue(b.x() >= wide / 2 + WordPlace.CLEAR, "over the crosshair at " + b);
                        assertTrue(b.x() + b.wide() <= wide - WordPlace.EDGE, "off the side at " + b + " of " + wide);
                        assertTrue(b.y() >= WordPlace.EDGE && b.y() + b.high() <= 240 - WordPlace.EDGE, "off the top or foot at " + b);
                    }
                }
            }
        }
    }

    @Test
    void theirMiddleIsAtTheHeightAskedFor() {
        final WordPlace b = WordPlace.of(480, 270, 60, 2, new Vector2f(300, 100));
        assertEquals(new WordPlace(306, 90, 60, 20), b);
    }
}
