package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class FootingTest {

    /** Somebody of the usual size who stands in the middle of a block at height 0. */
    private static final AABB BODY = new AABB(-0.3, 0, -0.3, 0.3, 1.8, 0.3);
    private static final Vec3 NORTH = new Vec3(0, 0, -1), NORTH_EAST = new Vec3(1, 0, -1);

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
            return of(BODY).beside(x, z);
        }

        boolean goesOn(final double x, final double z) {
            return goesOn(x, z, NORTH);
        }

        boolean goesOn(final double x, final double z, final Vec3 way) {
            return of(BODY).goesOn(x, z, way);
        }

        Footing of(final AABB body) {
            return new Footing(this, body, 0.6, 1.25);
        }
    }

    private static Blocks plain() {
        return new Blocks().solid(-20, -1, -20, 20, 0, 20);
    }

    /** Ground from here to there, and nothing beside it. */
    private static Blocks ground(final double west, final double north, final double east, final double south) {
        return new Blocks().solid(west, -1, north, east, 0, south).solid(-20, -9, -20, 20, -8, 20);
    }

    @Test
    void onAPlainOneGoesOnAsOneWalked() {
        assertTrue(plain().beside(0, 0));
        assertTrue(plain().beside(1.2, -0.5));
        assertTrue(plain().goesOn(1.2, -0.5));
        assertTrue(plain().goesOn(0, 0, Vec3.ZERO));
    }

    @Test
    void theKeysSayWhichWay() {
        assertTrue(Footing.way(180, 1, 0).distanceTo(NORTH) < 1e-6);
        assertTrue(Footing.way(180, 0, 1).distanceTo(new Vec3(-1, 0, 0)) < 1e-6, "left of north is west");
        assertTrue(Footing.way(180, 1, -1).distanceTo(NORTH_EAST) < 1e-6);
        assertTrue(Footing.way(0, 1, 0).distanceTo(new Vec3(0, 0, 1)) < 1e-6);
        assertTrue(Footing.way(77, 0, 0).length() < 1e-6);
    }

    @Test
    void onAPillarOneStaysWhereOneWas() {
        final Blocks b = new Blocks().solid(-0.5, -20, -0.5, 0.5, 0, 0.5).solid(-20, -21, -20, 20, -20, 20);
        assertFalse(b.beside(1, 0), "the ground is only somewhere below");
        assertFalse(b.beside(0.3, 0), "the edge is within a step");
        assertFalse(b.goesOn(0, 0));
        assertFalse(b.goesOn(0, 0, Vec3.ZERO));
    }

    @Test
    void onANarrowBridgeOneStaysAndLooksFirst() {
        final Blocks b = ground(-0.5, -20, 0.5, 20);
        assertFalse(b.beside(1, 0));
        assertFalse(b.beside(0, -0.5), "an edge on both sides");
        assertFalse(b.goesOn(0, 0));
    }

    @Test
    void anEdgeCountsWhereTheWayMayLead() {
        assertFalse(ground(-20, -2, 20, 20).goesOn(0, 0), "ahead");
        assertFalse(ground(-20, -20, 2, 20).goesOn(0, 0), "aside, where a turn of the head leads");
        assertFalse(ground(-20, -20, 20, 0.6).goesOn(0, 0), "right behind");
        assertTrue(ground(-20, -20, 20, 2).goesOn(0, 0), "well behind");
        assertTrue(ground(-20, -5, 20, 20).goesOn(0, 0), "far ahead one sees it");
        assertTrue(ground(-20, -2, 20, 20).goesOn(0, 0, Vec3.ZERO), "who holds no key goes nowhere");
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
        // half a block under a low ceiling: no room to step onto it
        assertTrue(ground(-20, -1.5, 20, 20).solid(-20, 1.9, -20, 20, 3, 20).solid(-20, 0, -1.5, 20, 0.5, -0.5).goesOn(0, 0));
        // a pane of glass is as good as a wall
        assertTrue(ground(-20, -1.5, 20, 20).solid(-20, 0, -1.1, 20, 2, -1).goesOn(0, 0));
    }

    @Test
    void whatOneCanJumpOverHoldsNobody() {
        final Blocks parapet = ground(-20, -1.5, 20, 20).solid(-20, 0, -1.5, 20, 1, -0.8);
        assertFalse(parapet.goesOn(0, 0), "an abyss behind a wall of one block");
        assertFalse(parapet.solid(-20, 3, -20, 20, 4, 20).goesOn(0, 0), "under a ceiling of three blocks one gets up there too");
        assertTrue(ground(-20, -1.5, 20, 20).solid(-20, 0, -1.5, 20, 1.5, -0.8).goesOn(0, 0), "a fence");
    }

    @Test
    void aGapThatJustFitsLeadsOn() {
        // from -0.2 to 0.45, an abyss behind it
        assertFalse(ground(-20, -1.5, 20, 20).solid(-20, 0, -1.5, -0.2, 5, -0.8).solid(0.45, 0, -1.5, 20, 5, -0.8).goesOn(0, 0));
    }

    @Test
    void alongAWallOneSlides() {
        // north-east against a wall in the north
        assertFalse(ground(-20, -20, 2, 20).solid(-20, 0, -2, 20, 5, -0.5).goesOn(0, 0, NORTH_EAST), "it leads along the wall over the edge in the east");
        assertTrue(ground(-2, -20, 20, 20).solid(-20, 0, -2, 20, 5, -0.5).goesOn(0, 0, NORTH_EAST), "never to the west");
    }

    @Test
    void overHillsOneGoesOnButStandsWhereOneWas() {
        final Blocks down = new Blocks().solid(-20, -1, -0.5, 20, 0, 20).solid(-20, -2, -20, 20, -1, -0.5);
        assertFalse(down.beside(0, -0.9), "not level");
        assertTrue(down.goesOn(0, 0), "one block down is a step");
        final Blocks up = plain().solid(-20, 0, -1.5, 20, 0.5, -0.5).solid(-20, 0, -20, 20, 1, -1.5);
        assertFalse(up.beside(0, -0.9));
        assertTrue(up.goesOn(0, 0), "half a block at a time");
        final Blocks cliff = ground(-20, -2, 20, 20);
        assertTrue(cliff.beside(0, -0.5));
        assertFalse(cliff.goesOn(0, -0.5), "the edge comes before one has looked");
    }

    @Test
    void whoStoodOnNothingStays() {
        final Blocks air = new Blocks().solid(-20, -9, -20, 20, -8, 20);
        assertFalse(air.beside(0, 0));
        assertFalse(air.goesOn(0, 0));
        assertFalse(plain().bad(-0.5, 0, -0.5, 0.5, 1, 0.5).beside(1.2, 0), "in water");
        // where one can't move at all, only the place itself tells
        final Blocks shaft = plain().solid(-20, 0, -20, -0.35, 9, 20).solid(0.35, 0, -20, 20, 9, 20).solid(-0.35, 0, -20, 0.35, 9, -0.35).solid(-0.35, 0, 0.35, 0.35, 9, 20);
        assertTrue(shaft.goesOn(0, 0));
        assertFalse(shaft.bad(-0.35, 0, -0.35, 0.35, 1, 0.35).goesOn(0, 0), "a shaft full of water");
        assertFalse(plain().of(BODY.move(0, 0.5, 0)).goesOn(0, 0, Vec3.ZERO), "in the air, half a block up");
    }

    @Test
    void whoIsSmallOrLargeIsMeasuredAsTheyAre() {
        final Blocks down = new Blocks().solid(-20, -1, -0.5, 20, 0, 20).solid(-20, -2, -20, 20, -1, -0.5);
        assertFalse(down.of(new AABB(-0.1, 0, -0.1, 0.1, 0.6, 0.1)).goesOn(0, 0, NORTH), "a block down is deep for someone small");
        assertTrue(plain().of(new AABB(-0.1, 0, -0.1, 0.1, 0.6, 0.1)).goesOn(0, 0, NORTH));
        assertFalse(plain().of(new AABB(-0.01, 0, -0.01, 0.01, 0.06, 0.01)).goesOn(0, 0, NORTH), "too many places to look at");
        final AABB large = new AABB(-0.9, 0, -0.9, 0.9, 5.4, 0.9);
        final Blocks gate = plain().solid(1.1, 0, -20, 2, 9, 20);
        assertTrue(gate.beside(0.5, 0));
        assertFalse(gate.of(large).beside(0.5, 0), "no room for someone large");
        assertFalse(ground(-20, -1.5, 20, 20).solid(-20, -3, -20, 20, -2, 20).of(large).goesOn(0, 0, NORTH), "two blocks down is an edge for them too");
    }
}
