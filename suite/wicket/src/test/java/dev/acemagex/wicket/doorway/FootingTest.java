package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class FootingTest {

    /** Somebody of the usual size who stands in the middle of a block at height 0 and looks north. */
    private static final AABB BODY = new AABB(-0.3, 0, -0.3, 0.3, 1.8, 0.3);
    private static final Vec3 NORTH = new Vec3(0, 0, -0.2);

    private static final class Blocks implements Footing.Land {

        private final List<AABB> solid = new ArrayList<>(), bad = new ArrayList<>();

        Blocks solid(final double x, final double y, final double z, final double u, final double v, final double w) {
            solid.add(new AABB(x, y, z, u, v, w));
            return this;
        }

        Blocks bad(final double x, final double y, final double z, final double u, final double v, final double w) {
            bad.add(new AABB(x, y, z, u, v, w));
            return this;
        }

        @Override
        public boolean free(final AABB body) {
            return solid.stream().noneMatch(body.deflate(1e-5)::intersects);
        }

        @Override
        public double falls(final AABB body, final double most) {
            final AABB way = body.deflate(1e-5, 0, 1e-5).expandTowards(0, -most, 0);
            return solid.stream().filter(s -> s.maxY <= body.minY + 1e-6 && s.intersects(way)).mapToDouble(s -> body.minY - s.maxY).min().orElse(most);
        }

        @Override
        public boolean harms(final AABB body) {
            return bad.stream().anyMatch(body::intersects);
        }

        boolean beside(final double x, final double z) {
            return of().beside(x, z);
        }

        boolean goesOn(final double x, final double z) {
            return of().goesOn(x, z, NORTH);
        }

        private Footing of() {
            return new Footing(this, BODY, 0.6, 1.08);
        }
    }

    private static Blocks plain() {
        return new Blocks().solid(-20, -1, -20, 20, 0, 20);
    }

    @Test
    void onAPlainOneGoesOnAsOneWalked() {
        assertTrue(plain().beside(0, 0));
        assertTrue(plain().beside(1.2, -0.5));
        assertTrue(plain().goesOn(1.2, -0.5));
        assertTrue(new Footing(plain(), BODY, 0.6, 1.08).goesOn(0, 0, Vec3.ZERO));
    }

    @Test
    void onAPillarOneStaysWhereOneWas() {
        final Blocks b = new Blocks().solid(-0.5, -20, -0.5, 0.5, 0, 0.5).solid(-20, -21, -20, 20, -20, 20);
        assertFalse(b.beside(1, 0), "the ground is only somewhere below");
        assertFalse(b.beside(0.3, 0), "the edge is within a step");
        assertFalse(b.goesOn(0, 0));
    }

    @Test
    void onANarrowBridgeOneStaysAndLooksFirst() {
        final Blocks b = new Blocks().solid(-0.5, -1, -20, 0.5, 0, 20);
        assertFalse(b.beside(1, 0));
        assertFalse(b.beside(0, -0.5), "an edge on both sides");
        assertFalse(b.goesOn(0, 0));
    }

    @Test
    void lavaOrFireBesideTheWay() {
        assertFalse(plain().bad(0.9, 0, -0.5, 1.9, 1, 0.5).beside(1.2, 0), "in it");
        assertFalse(plain().bad(1.9, 0, -0.5, 2.9, 1, 0.5).beside(1.2, 0), "a step from it");
        assertFalse(plain().bad(-0.5, 0, -3.5, 0.5, 1, -2.5).goesOn(0, 0), "ahead");
        assertTrue(plain().bad(-0.5, 0, -6.5, 0.5, 1, -5.5).goesOn(0, 0), "far ahead one sees it");
        assertFalse(plain().bad(-0.5, -1, -1.5, 0.5, 0, -0.5).goesOn(0, 0), "what one would stand on burns");
        // a pool in the ground: nothing holds one there
        final Blocks pool = new Blocks().solid(-20, -1, -1.5, 20, 0, 20).solid(-20, -2, -20, 20, -1, 20).bad(-20, -1, -20, 20, 0, -1.5);
        assertFalse(pool.goesOn(0, 0));
        assertFalse(pool.beside(0, -0.9));
    }

    @Test
    void aWallEndsTheWayWithoutHarm() {
        final Blocks b = plain().solid(-20, 0, -1.5, 20, 5, -0.5);
        assertFalse(b.beside(0, -0.5), "no room");
        assertTrue(b.beside(1, 0));
        assertTrue(b.goesOn(0, 0));
        // a low ceiling, with a wall in the way that one can't step onto
        assertTrue(new Blocks().solid(-20, -1, -20, 20, 0, 20).solid(-20, 1.9, -20, 20, 3, 20).solid(-20, 0, -1.5, 20, 0.5, -0.5).goesOn(0, 0));
    }

    @Test
    void overHillsOneGoesOnButStandsWhereOneWas() {
        final Blocks down = new Blocks().solid(-20, -1, -0.5, 20, 0, 20).solid(-20, -2, -20, 20, -1, -0.5);
        assertFalse(down.beside(0, -0.9), "not level");
        assertTrue(down.goesOn(0, 0), "one block down is a step");
        final Blocks up = plain().solid(-20, 0, -1.5, 20, 0.5, -0.5).solid(-20, 0, -20, 20, 1, -1.5);
        assertFalse(up.beside(0, -0.9));
        assertTrue(up.goesOn(0, 0), "half a block at a time");
        final Blocks cliff = new Blocks().solid(-20, -1, -2, 20, 0, 20).solid(-20, -9, -20, 20, -8, 20);
        assertTrue(cliff.beside(0, -0.5));
        assertFalse(cliff.goesOn(0, -0.5), "the edge comes before one has looked");
        // up onto a wall and down on its other side
        final Blocks wall = new Blocks().solid(-20, -1, -1.5, 20, 0, 20).solid(-20, 0, -1.5, 20, 0.5, -1).solid(-20, -9, -20, 20, -8, 20);
        assertFalse(wall.goesOn(0, 0));
    }

    @Test
    void whoStoodOnNothingStays() {
        final Blocks air = new Blocks().solid(-20, -9, -20, 20, -8, 20);
        assertFalse(air.beside(0, 0));
        assertFalse(air.goesOn(0, 0));
        assertFalse(plain().bad(-0.5, 0, -0.5, 0.5, 1, 0.5).beside(1.2, 0), "in water");
    }
}
