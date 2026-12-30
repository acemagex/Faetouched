package dev.acemagex.helve.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import dev.acemagex.helve.client.OpenFan.Aim;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Where a fan stands, and what a player who moves on points at. */
class OpenFanTest {

    private static final ResourceKey<Level> WHERE = ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld"));
    private static final Vec3 TILE = new Vec3(0.5, 64, 0.5);
    /** Which of the nine choices lies in the middle. */
    private static final int MIDDLE = 2;
    /** Blocks a tick, as fast as a player walks. */
    private static final double WALK = 0.216;
    private static final double SPRINT = 0.286;
    private static final double SPRINT_JUMP = 0.356;

    private static Vec3 turned(final double yaw, final double pitch) {
        return Vec3.directionFromRotation((float) pitch, (float) yaw);
    }

    private static OpenFan open(final boolean flat, final Vec3 eye, final Vec3 view, final double yaw) {
        return open(flat, eye, Vec3.ZERO, view, yaw);
    }

    private static OpenFan open(final boolean flat, final Vec3 eye, final Vec3 step, final Vec3 view, final double yaw) {
        return OpenFan.at(1, flat, new FanRing(9, MIDDLE), TILE, WHERE, eye, step, view, (float) yaw, eye.subtract(0, 1.62, 0), new FanHand(false, false));
    }

    private static int picked(final OpenFan f, final int age, final Vec3 eye, final Vec3 view) {
        return picked(f, age, eye, Vec3.ZERO, view);
    }

    private static int picked(final OpenFan f, final int age, final Vec3 eye, final Vec3 step, final Vec3 view) {
        final Aim a = f.aimed(age, eye, step, view);
        return a == null ? -1 : f.ring().at(a.right(), a.up());
    }

    private static Vec3 to(final Vec3 at, final Vec3 eye) {
        return at.subtract(eye).normalize();
    }

    /** Wherever the tile lies by the time the ring comes: also 20 to 34 degrees off, as after half a block of walking past a near one. */
    @Test
    void itOpensRoundTheCrosshairHoweverFarOffTheTileLies() {
        for (final double far : new double[] {0.7, 1.5, 2.5, 4}) {
            final Vec3 eye = TILE.add(0, 1.62, -far);
            final double down = Math.toDegrees(Math.atan2(1.62, far));
            for (int off = -90; off <= 90; off += 3) {
                final Vec3 view = turned(off, down);
                final OpenFan f = open(false, eye, view, off);
                assertEquals(0, f.middle().distanceTo(eye.add(view.scale(FanRing.REACH))), 1e-6);
                for (int age = 0; age < 30; age++) assertEquals(MIDDLE, picked(f, age, eye, view), "a second click where the first was, " + off + " degrees off a tile " + far + " blocks away");
            }
        }
    }

    /** Between two clicks a player walks on, and keeps the tile in sight, or looks on as before, or something between the two. */
    @Test
    void aQuickSecondClickMeetsTheMiddleWhileWalking() {
        for (final boolean flat : new boolean[] {false, true}) for (final double far : new double[] {0.7, 1.5, 2.5, 4}) for (int way = 0; way < 360; way += 30) {
            final Vec3 eye = TILE.add(0, 1.62, -far);
            final Vec3 view = to(TILE, eye);
            final OpenFan f = open(flat, eye, view, 0);
            for (int age = 0; age <= 8; age++) {
                final Vec3 now = eye.add(turned(way, 0).scale(WALK * age));
                for (final double follows : new double[] {0, 0.3, 0.7, 1}) {
                    final Vec3 looks = view.lerp(to(TILE, now), follows).normalize();
                    assertEquals(MIDDLE, picked(f, age, now, looks), "flat " + flat + ", " + far + " blocks away, walking " + way + " degrees off, after " + age + " ticks, following by " + follows);
                }
            }
        }
    }

    /** The picture a player aims in shows the world from up to a step behind where the game has them. */
    @Test
    void aQuickSecondClickMeetsTheMiddleThoughAimedAStepBehind() {
        for (final double pace : new double[] {WALK, SPRINT, SPRINT_JUMP}) for (final double far : new double[] {0.7, 1.5, 2.5, 3.5}) for (int way = 0; way < 360; way += 15) {
            final Vec3 step = turned(way, 0).scale(pace);
            final Vec3 eye = TILE.add(0, 1.62, -far);
            for (final double first : new double[] {0, 0.5, 1}) for (final double second : new double[] {0, 0.5, 1}) {
                final OpenFan f = open(false, eye, step, to(TILE, eye.subtract(step.scale(first))), 0);
                for (int age = 0; age <= 8; age++) {
                    final Vec3 now = eye.add(step.scale(age));
                    assertEquals(MIDDLE, picked(f, age, now, step, to(TILE, now.subtract(step.scale(second)))),
                            pace + " a tick, " + far + " blocks away, going " + way + " degrees off, after " + age + " ticks, the pictures " + first + " and " + second + " steps behind");
                }
            }
        }
    }

    /** One who stops, sets out or turns back between the clicks. */
    @Test
    void aStepCountsAtTheClickItWasMadeAt() {
        final Vec3 step = new Vec3(SPRINT, 0, 0);
        final Vec3 eye = TILE.add(0, 1.62, -2.5);
        final OpenFan stops = open(false, eye, step, to(TILE, eye.subtract(step)), 0);
        final Vec3 there = eye.add(step.scale(4));
        assertEquals(MIDDLE, picked(stops, 8, there, Vec3.ZERO, to(TILE, there)));
        final OpenFan starts = open(false, eye, to(TILE, eye), 0);
        assertEquals(MIDDLE, picked(starts, 8, there, step, to(TILE, there.subtract(step))));
        final Vec3 past = eye.subtract(step.scale(3));
        assertEquals(MIDDLE, picked(open(false, eye, step, to(TILE, eye), 0), 6, past, step.reverse(), to(TILE, past)), "turned back and past it, neither picture behind");
        assertEquals(MIDDLE, picked(stops, 6, eye, step.reverse(), to(TILE, eye.add(step))), "back where it opened");
    }

    @Test
    void whoStandsAndTurnsToAChoiceHasItAtOnce() {
        for (final boolean flat : new boolean[] {false, true}) for (final double pitch : new double[] {-90, -80, 0, 40, 65, 90}) {
            final Vec3 eye = TILE.add(0, 1.62, -2);
            final OpenFan f = open(flat, eye, turned(20, pitch), 20);
            for (int i = 0; i < 9; i++) {
                assertEquals(i, picked(f, 0, eye, to(choice(f, i), eye)), "choice " + i + ", looking down " + pitch);
            }
        }
    }

    /** The ring stays where it is: once a second click is no longer to be thought of, it is picked from as it is seen. */
    @Test
    void laterItIsWhereItIsSeen() {
        final Vec3 eye = TILE.add(0, 1.62, -2.5);
        final Vec3 view = to(TILE, eye);
        final OpenFan f = open(false, eye, view, 0);
        final Vec3 now = eye.add(0.6, 0, 0);
        assertEquals(MIDDLE, picked(f, 8, now, view));
        assertNotEquals(MIDDLE, picked(f, 9, now, view), "the ring has stayed behind");
        assertEquals(MIDDLE, picked(f, 9, now, to(f.middle(), now)));
        assertEquals(MIDDLE, picked(open(true, eye, view, 0), 9, now, view), "a flat one goes along");
        assertNull(f.aimed(9, now, Vec3.ZERO, view.reverse()), "behind the player");
    }

    /** The spot is one place as far away as the tile, so a step beside it is not taken for looking at it. */
    @Test
    void whoLooksElsewhereWhileWalkingChooses() {
        final Vec3 eye = TILE.add(0, 1.62, -2.5);
        for (final double pace : new double[] {0, WALK, SPRINT, SPRINT_JUMP}) {
            final Vec3 step = new Vec3(pace, 0, 0);
            final OpenFan f = open(false, eye, step, to(TILE, eye), 0);
            for (int age = 0; age <= 8; age++) {
                final Vec3 now = eye.add(step.scale(age));
                // the topmost and the one opposite: a step to the side leads to neither
                for (final int i : List.of(0, 5)) assertEquals(i, picked(f, age, now, step, to(choice(f, i), now)), pace + " a tick, after " + age + " ticks");
            }
        }
    }

    /** A step so long is a fall or a flight that ended: it says nothing of where a walking player looks. */
    @Test
    void whoLandsAndTurnsToAChoiceHasIt() {
        final Vec3 eye = TILE.add(0, 1.62, -2.5);
        for (final double fall : new double[] {0.4, 0.9, 2, 3.9}) {
            final OpenFan f = open(false, eye, new Vec3(0, -fall, 0), to(TILE, eye), 0);
            for (int age = 0; age <= 8; age++) assertEquals(0, picked(f, age, eye, to(choice(f, 0), eye)), "fallen at " + fall + " a tick");
        }
    }

    private static Vec3 choice(final OpenFan f, final int i) {
        final FanRing.Spot s = f.ring().spots().get(i);
        return f.middle().add(f.right().scale(s.right())).add(f.up().scale(s.up()));
    }

    @Test
    void aSecondClickMayLieFourDegreesBesideTheFirst() {
        final Vec3 eye = TILE.add(0, 1.62, -2.5);
        final OpenFan f = open(false, eye, turned(0, 0), 0);
        for (final double off : new double[] {-3.9, 3.9}) {
            assertEquals(Aim.MIDDLE, f.aimed(0, eye, Vec3.ZERO, turned(off, 0)));
            assertEquals(Aim.MIDDLE, f.aimed(8, eye, Vec3.ZERO, turned(0, off)));
        }
        for (final double off : new double[] {-4.1, 4.1}) {
            assertNotEquals(Aim.MIDDLE, f.aimed(0, eye, Vec3.ZERO, turned(off, 0)));
            assertNotEquals(Aim.MIDDLE, f.aimed(8, eye, Vec3.ZERO, turned(0, off)));
        }
        assertNotEquals(Aim.MIDDLE, f.aimed(9, eye, Vec3.ZERO, turned(3.9, 0)));
    }
}
