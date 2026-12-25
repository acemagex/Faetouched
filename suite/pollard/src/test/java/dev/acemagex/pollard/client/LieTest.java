package dev.acemagex.pollard.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.pollard.rules.Limbs;
import dev.acemagex.pollard.rules.Soundness;
import dev.acemagex.pollard.rules.Timber;
import dev.acemagex.pollard.rules.Tow;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Where a log is drawn while it is moved. */
class LieTest {

    private static final double NEAR = 1e-6;
    private static final Vec3 FEET = new Vec3(100, 64, -50);

    private static Timber stem(final int length, final Direction toward) {
        final List<Timber.Block> wood = new ArrayList<>();
        for (int up = 0; up < length; up++) wood.add(Timber.Block.grown(new BlockPos(0, up, 0), 8, new int[] {up > 0 ? 8 : 0, up < length - 1 ? 8 : 0, 0, 0, 0, 0}, 0));
        return Timber.felled(ResourceLocation.fromNamespaceAndPath("dynamictrees", "oak"), toward, Soundness.PLAIN, wood, Limbs.of(wood), new BitSet());
    }

    private static void near(final Vec3 want, final Vec3 is) {
        assertTrue(want.distanceTo(is) < NEAR, is + ", not " + want);
    }

    /** What the renderer does with it: a way on the standing tree is laid over the way the log fell, and turned. */
    private static Vec3 drawn(final Lie lies, final Direction toward) {
        final double rise = Math.toRadians(lies.rise());
        final double turn = lies.turned(toward);
        final Vec3 laid = Vec3.atLowerCornerOf(toward.getNormal()).scale(Math.cos(rise)).add(0, Math.sin(rise), 0);
        return new Vec3(laid.x * Math.cos(turn) + laid.z * Math.sin(turn), laid.y, laid.z * Math.cos(turn) - laid.x * Math.sin(turn));
    }

    @Test
    void itIsDrawnTheWayItPoints() {
        for (final Direction toward : Direction.Plane.HORIZONTAL) {
            final Timber log = stem(6, toward);
            near(Vec3.atLowerCornerOf(toward.getNormal()), drawn(Lie.ground(FEET, log), toward));
            for (int yaw = 0; yaw < 360; yaw += 35) near(Vec3.directionFromRotation(0, yaw), drawn(Lie.shoulder(FEET, 1.4, yaw, log, false), toward));
            final Lie pulled = Lie.pulled(FEET, FEET.add(3, -1, 5), log, true);
            near(pulled.points(), drawn(pulled, toward));
        }
    }

    /** On the right shoulder, its middle beside the neck; seen with one's own eyes no more than a bit of it is ahead. */
    @Test
    void itLiesOnTheRightShoulder() {
        final Timber log = stem(2, Direction.EAST);
        final Lie lies = Lie.shoulder(FEET, 1.4, 0, log, false);
        final Vec3 middle = lies.butt().add(lies.points()).subtract(FEET);
        assertEquals(0, middle.z, NEAR);
        assertEquals(1.9, middle.y, NEAR);
        // whoever looks south has the west at their right
        assertEquals(-0.7, middle.x, NEAR);
        final Lie own = Lie.shoulder(FEET, 1.4, 0, log, true);
        assertEquals(0.3, own.butt().add(own.points().scale(2)).subtract(FEET).z, NEAR);
    }

    /** Whichever end is held, that end is at the hands of whoever pulls it and the other on the ground; up a slope it lies along it. */
    @Test
    void oneEndIsHeldAndTheOtherDrags() {
        final Timber log = stem(6, Direction.EAST);
        final Vec3 far = FEET.add(0, 0, -6 - Tow.BEHIND);
        for (final boolean byButt : new boolean[] {true, false}) {
            final Lie lies = Lie.pulled(FEET, far, log, byButt);
            final Vec3 top = lies.butt().add(lies.points().scale(6));
            near(FEET.add(0, 0.8, -Tow.BEHIND), byButt ? lies.butt() : top);
            // held a little higher than it lies, it reaches not quite so far
            final Vec3 other = byButt ? top : lies.butt();
            assertTrue(other.distanceTo(far.add(0, 0.5, 0)) < 0.03, other + ", not at " + far);
            final Lie slope = Lie.pulled(FEET, far.add(0, -6, 0), log, byButt);
            assertEquals(1, slope.points().y / slope.points().z, 0.06);
        }
    }

    @Test
    void itGoesFromOnePlaceToTheOther() {
        final Lie from = new Lie(Vec3.ZERO, new Vec3(1, 0, 0));
        final Lie to = new Lie(new Vec3(4, 2, 0), new Vec3(0, 0, 1));
        near(new Vec3(2, 1, 0), from.to(to, 0.5).butt());
        near(new Vec3(Math.sqrt(0.5), 0, Math.sqrt(0.5)), from.to(to, 0.5).points());
        near(new Vec3(-1, 0, 0), from.to(new Lie(Vec3.ZERO, new Vec3(-1, 0, 0)), 0.5).points());
    }
}
