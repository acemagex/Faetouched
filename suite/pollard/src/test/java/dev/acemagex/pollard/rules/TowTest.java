package dev.acemagex.pollard.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalDouble;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A log of 6 blocks, pulled about over ground made of whole blocks. */
class TowTest {

    private static final double LONG = 6;
    private static final double NEAR = 1e-9;
    private static final Tow.Ground FLAT = ground(p -> p.getY() < 64);

    private static Tow.Ground ground(final Predicate<BlockPos> solid) {
        return (from, down) -> {
            final BlockPos at = BlockPos.containing(from);
            if (solid.test(at)) return OptionalDouble.of(from.y);
            for (BlockPos p = at.below(); p.getY() + 1 >= from.y - down; p = p.below()) if (solid.test(p)) return OptionalDouble.of(p.getY() + 1);
            return OptionalDouble.empty();
        };
    }

    private static double level(final Vec3 a, final Vec3 b) {
        return b.subtract(a).multiply(1, 0, 1).length();
    }

    /** Pulled for so many ticks, each a step farther. No tick lifts or lowers its far end by more than it may. */
    private static Tow walk(final Tow from, final Vec3 feet, final Vec3 step, final int ticks, final Tow.Ground ground) {
        Tow tow = from;
        for (int n = 0; n < ticks; n++) {
            final Tow next = tow.pulled(feet.add(step.scale(n)), ground);
            final double up = next.far().y - tow.far().y;
            assertTrue(up <= Tow.RISES + NEAR && up >= -Tow.SINKS - NEAR, "in tick " + n + " its far end goes up by " + up);
            tow = next;
        }
        return tow;
    }

    /** However whoever pulls it walks, its far end stays as far off as it is long, and it never jumps: it goes no farther than they do. */
    @Test
    void theFarEndFollows() {
        Vec3 feet = new Vec3(0, 64, LONG + Tow.BEHIND);
        Tow tow = Tow.taken(new Vec3(0, 64, 0), new Vec3(0, 64, LONG), LONG).pulled(feet, FLAT);
        assertTrue(tow.far().distanceTo(new Vec3(0, 64, 0)) < NEAR, "it moves before anybody pulls it: " + tow);
        for (int n = 0; n < 400; n++) {
            final double turn = n * 0.03;
            feet = feet.add(0.2 * Math.cos(turn), 0, 0.2 * Math.sin(turn));
            final Tow next = tow.pulled(feet, FLAT);
            assertEquals(LONG + Tow.BEHIND, level(next.far(), feet), NEAR);
            assertEquals(64, next.far().y, NEAR);
            assertTrue(level(tow.far(), next.far()) < 0.2 + NEAR, "it jumps by " + level(tow.far(), next.far()));
            assertEquals(LONG, level(next.far(), next.near()), NEAR);
            tow = next;
        }
    }

    /** Pulled straight on it comes round behind whoever pulls it. */
    @Test
    void itComesRoundBehind() {
        final Tow tow = walk(Tow.taken(new Vec3(0, 64, 0), new Vec3(0, 64, LONG), LONG), new Vec3(0, 64, LONG), new Vec3(0.1, 0, 0), 400, FLAT);
        assertTrue(tow.pull().x > 0.999, "it points " + tow.pull());
    }

    /** Up a ladder its far end is lifted off the ground once it is not long enough; right above its far end it still points somewhere. */
    @Test
    void itIsLiftedUpALadder() {
        final Tow tow = Tow.taken(new Vec3(0, 64, 0), new Vec3(0, 64, LONG), LONG);
        assertEquals(64, tow.pulled(new Vec3(0, 64 + LONG / 2, 5), FLAT).far().y, NEAR);
        assertEquals(80 - LONG, walk(tow, new Vec3(0, 70, 5), new Vec3(0, 0.1, 0), 101, FLAT).far().y, NEAR);
        assertEquals(new Vec3(0, 0, 1), tow.after(new Vec3(0, 65, 0)).pull());
    }

    /** Up a step it lies on the upper ground once it is there, and down one or a slope it sinks once it is over the edge. */
    @Test
    void itGoesUpAndDownAStep() {
        final Tow.Ground step = ground(p -> p.getY() < (p.getX() >= 10 ? 65 : 64));
        Tow up = walk(Tow.taken(new Vec3(3, 64, 0), new Vec3(3 + LONG, 64, 0), LONG), new Vec3(3 + LONG, 64, 0), new Vec3(0.1, 0, 0), 10, step);
        up = walk(up, new Vec3(10, 65, 0), new Vec3(0.1, 0, 0), 60, step);
        assertEquals(64, up.far().y, NEAR);
        assertEquals(65, walk(up, new Vec3(16, 65, 0), new Vec3(0.1, 0, 0), 10, step).far().y, NEAR);
        final Tow down = walk(Tow.taken(new Vec3(16, 65, 0), new Vec3(16 - LONG, 65, 0), LONG), new Vec3(9.9, 64, 0), new Vec3(-0.1, 0, 0), 40, step);
        assertEquals(65, down.far().y, NEAR);
        assertEquals(64, walk(down, new Vec3(5.8, 64, 0), new Vec3(-0.1, 0, 0), 40, step).far().y, NEAR);
        final Tow.Ground slope = ground(p -> p.getY() < 64 + Math.floorDiv(p.getX(), 1));
        final Tow onSlope = walk(Tow.taken(new Vec3(3, 67, 0), new Vec3(3 + LONG, 67, 0), LONG), new Vec3(3 + LONG, 73, 0), new Vec3(0.2, 0.2, 0), 60, slope);
        assertTrue(Math.abs(onSlope.far().y - 64 - onSlope.far().x) <= 1.1, "on a slope its far end is at " + onSlope.far());
    }

    /**
     * Whoever pulls it stands still, on whatever ground: its far end comes to rest and doesn't flap. In the middle of something
     * it is as high as they are, and over an edge with nothing near under it it sticks out level.
     */
    @Test
    void itComesToRest() {
        final Random random = new Random(7);
        for (int n = 0; n < 3000; n++) {
            // columns of rock with holes in it, a cliff here and there
            final int[] high = random.ints(40, 58, 71).toArray();
            final Set<BlockPos> holes = random.ints(60, 0, 40 * 13).mapToObj(i -> new BlockPos(i / 13 - 20, 58 + i % 13, 0)).collect(Collectors.toSet());
            final Predicate<BlockPos> rock = p -> p.getY() < high[Math.floorMod(p.getX() + 20, 40)] && p.getY() >= 58 && !holes.contains(p);
            final Tow.Ground ground = ground(rock);
            final Vec3 feet = new Vec3(random.nextDouble() * 10, 60 + random.nextInt(9), 0.5);
            final Vec3 near = feet.subtract(Tow.BEHIND, 0, 0);
            final Tow tow = walk(Tow.taken(near.subtract(LONG, random.nextInt(9) - 4, 0), near, LONG), feet, Vec3.ZERO, 40, ground);
            Tow next = tow;
            for (int more = 0; more < 5; more++) {
                next = next.pulled(feet, ground);
                assertTrue(next.far().distanceTo(tow.far()) < 1e-6, "ground " + n + ": it goes on from " + tow.far() + " to " + next.far());
            }
            assertTrue(!rock.test(BlockPos.containing(tow.far().add(0, 1e-6, 0))) || Math.abs(tow.far().y - feet.y) < NEAR, "ground " + n + ": with whoever pulls it at " + feet + " it is in the rock at " + tow.far());
        }
        final Tow.Ground cliff = ground(p -> p.getX() >= 0 && p.getY() < 64);
        final Tow out = walk(Tow.taken(new Vec3(-5, 64, 0), new Vec3(1, 64, 0), LONG), new Vec3(1.7, 64, 0), Vec3.ZERO, 40, cliff);
        assertEquals(new Vec3(-5, 64, 0), out.far());
    }

    /** Down a shaft and off along a tunnel it cuts the corner through the rock, and then lies in the tunnel behind them. */
    @Test
    void itComesAlongDownAShaft() {
        final Tow.Ground mine = ground(p -> p.getY() < 64 && !(p.getX() == 0 && p.getZ() == 0 && p.getY() >= 54) && !(p.getX() == 0 && p.getZ() >= 0 && p.getY() >= 54 && p.getY() < 56));
        Tow tow = walk(Tow.taken(new Vec3(-LONG, 64, 0.5), new Vec3(0, 64, 0.5), LONG), new Vec3(0.5, 64, 0.5), new Vec3(0, -0.5, 0), 21, mine);
        tow = walk(tow, new Vec3(0.5, 54, 0.5), new Vec3(0, 0, 0.15), 200, mine);
        assertEquals(54, tow.far().y, NEAR);
    }

    /** A wall in its way it goes through, as high as whoever pulls it. */
    @Test
    void itGoesThroughAWall() {
        final Tow.Ground wall = ground(p -> p.getY() < 64 || p.getX() == 5 && p.getY() < 70);
        final Tow tow = walk(Tow.taken(new Vec3(0, 64, 0), new Vec3(LONG, 64, 0), LONG), new Vec3(LONG + Tow.BEHIND, 64, 0), new Vec3(0.1, 0, 0), 100, wall);
        assertEquals(64, tow.far().y, NEAR);
    }
}
