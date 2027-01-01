package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.wicket.doorway.Doorway.Arrival;
import dev.acemagex.wicket.doorway.Section.Face;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class SectionTest {

    private static final Doorway DOOR = Doorway.CASTLE;
    private static final BlockPos FEET = new BlockPos(0, 64, 0), HEAD = FEET.above();

    private static double area(final List<Face> faces) {
        return faces.stream().mapToDouble(f -> (f.right() - f.left()) * (f.high() - f.low())).sum();
    }

    @Test
    void roundATunnelTheRockIsClosed() {
        final List<Face> f = Section.of(DOOR, new Arrival(new Vec3(0.5, 64, 0.5), 0), p -> !p.equals(FEET) && !p.equals(HEAD));
        assertEquals(10, f.size());
        assertEquals(10, area(f), 1e-6);
        assertEquals(Set.of(-1, 0, 1), f.stream().map(x -> x.block().getX()).collect(Collectors.toSet()));
        assertTrue(f.stream().allMatch(x -> x.block().getZ() == 0));
        assertTrue(f.stream().noneMatch(x -> x.block().getX() == 0 && x.low() < 2), "the tunnel stays open");
    }

    @Test
    void openLandHasNone() {
        assertTrue(Section.of(DOOR, new Arrival(new Vec3(3.2, 70, -8.9), 37), p -> p.getY() < 70).isEmpty());
    }

    @Test
    void aFaceIsSeenAsItLies() {
        // looking south, east is on the left
        final Face south = Section.of(DOOR, new Arrival(new Vec3(0.5, 64.25, 0.5), 0), p -> p.equals(FEET)).getFirst();
        assertEquals(-0.5, south.left(), 1e-6);
        assertEquals(0, south.u0(), 1e-6);
        assertEquals(1, south.u1(), 1e-6);
        assertEquals(0, south.low(), 1e-6);
        assertEquals(0.75, south.high(), 1e-6);
        assertEquals(0, south.v0(), 1e-6);
        assertEquals(0.75, south.v1(), 1e-6);
        final Face north = Section.of(DOOR, new Arrival(new Vec3(0.25, 64, 0.5), 180), p -> p.equals(FEET)).getFirst();
        assertEquals(-0.25, north.left(), 1e-6);
        assertEquals(0, north.u0(), 1e-6);
        assertEquals(1, north.u1(), 1e-6);
    }

    /** One who stands just on a border between two blocks looks at the one before them, not at the one they have their back to. */
    @Test
    void onABorderTheBlockAheadCounts() {
        final Arrival to = new Arrival(new Vec3(0.5, 64, 1), 0);
        assertEquals(12, Section.of(DOOR, to, p -> p.getZ() == 1).size());
        assertTrue(Section.of(DOOR, to, p -> p.getZ() == 0).isEmpty());
    }

    @Test
    void whereverOneStandsAndLooksEachSpotIsClosedOnceByItsOwnBlock() {
        final Random r = new Random(5);
        for (int i = 0; i < 2000; i++) {
            final Arrival to = new Arrival(new Vec3(r.nextDouble() * 40 - 20, r.nextDouble() * 40 - 20, r.nextDouble() * 40 - 20), i % 4 == 0 ? r.nextInt(8) * 45 : r.nextFloat() * 720 - 360);
            final List<Face> all = Section.of(DOOR, to, p -> true);
            assertEquals(DOOR.wide() * DOOR.high(), area(all), 1e-3);
            for (int k = 0; k < 5; k++) {
                final double right = (r.nextDouble() - 0.5) * DOOR.wide(), up = r.nextDouble() * DOOR.high();
                final List<Face> here = all.stream().filter(f -> f.left() < right && right < f.right() && f.low() < up && up < f.high()).toList();
                if (here.isEmpty()) continue; // just on an edge
                assertEquals(1, here.size());
                final Vec3 at = to.at().add(Doorway.right(to.yaw()).scale(right)).add(0, up, 0);
                final Face f = here.getFirst();
                // right beside a border the block just behind the plane may be the next one already
                assertTrue(f.block().equals(BlockPos.containing(at)) || f.block().equals(BlockPos.containing(at.add(Doorway.ahead(to.yaw()).scale(1e-4)))), f + " at " + at);
                assertTrue(f.u0() <= f.u1() && f.v0() < f.v1(), "not mirrored: " + f);
            }
        }
    }
}
