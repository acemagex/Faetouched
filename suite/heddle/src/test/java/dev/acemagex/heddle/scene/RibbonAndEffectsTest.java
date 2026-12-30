package dev.acemagex.heddle.scene;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * What the client draws from, checked with no client (suite/heddle/docs/scenes-props-and-drawings.md): a ribbon's corners (shortened
 * at a concave one, lengthened at a convex one, by the lift), its mitred bends on one surface, a mark cut from its
 * quads across a corner; and the effect file's reading.
 */
class RibbonAndEffectsTest {

    private static final double E = 1e-9;
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Vec3 WEST = new Vec3(-1, 0, 0);
    private static final Vec3 EAST = new Vec3(1, 0, 0);

    private static RibbonGeometry.Point p(final double x, final double y, final double z, final Vec3 n) {
        return new RibbonGeometry.Point(new Vec3(x, y, z), n);
    }

    @Test
    void aConcaveCornerShortensBothStrips() {
        // along the ground eastward to a wall at x = 2 (its west face), then up it
        final List<RibbonGeometry.Point> pts = List.of(p(0, 1, 0.5, UP), p(2, 1, 0.5, UP), p(2, 1, 0.5, WEST), p(2, 2, 0.5, WEST));
        final List<RibbonGeometry.Quad> q = RibbonGeometry.quads(pts, 0.2, 0.01);
        assertEquals(2, q.size(), "the corner itself is no strip");
        // the ground strip ends 0.01 short of the wall, lifted 0.01; the wall strip starts 0.01 up, lifted 0.01 off it
        assertEquals(2 - 0.01, q.get(0).b().x, E);
        assertEquals(1.01, q.get(0).b().y, E);
        assertEquals(1.01, q.get(1).a().y, E);
        assertEquals(2 - 0.01, q.get(1).a().x, E);
    }

    @Test
    void aConvexCornerLengthensBothStrips() {
        // along a block's top eastward, then down its east face at x = 1
        final List<RibbonGeometry.Point> pts = List.of(p(0, 1, 0.5, UP), p(1, 1, 0.5, UP), p(1, 1, 0.5, EAST), p(1, 0, 0.5, EAST));
        final List<RibbonGeometry.Quad> q = RibbonGeometry.quads(pts, 0.2, 0.01);
        assertEquals(1 + 0.01, q.get(0).b().x, E, "the top strip reaches past the edge by the lift");
        assertEquals(1 + 0.01, q.get(1).a().y, E, "the side strip starts above the edge by the lift");
        assertEquals(1 + 0.01, q.get(1).a().x, E);
    }

    @Test
    void aBendOnOneFaceSharesItsJoint() {
        final List<RibbonGeometry.Point> pts = List.of(p(0, 1, 0, UP), p(1, 1, 0, UP), p(1, 1, 1, UP));
        final List<RibbonGeometry.Quad> q = RibbonGeometry.quads(pts, 0.2, 0);
        assertEquals(2, q.size());
        // the first strip's end corners are the second strip's start corners: no gap and no overlap
        assertTrue(q.get(0).b().distanceTo(q.get(1).a()) < 1e-9 && q.get(0).c().distanceTo(q.get(1).d()) < 1e-9, q.toString());
        // the mitre at a right angle: half-width times the square root of two
        assertEquals(0.1 * Math.sqrt(2), q.get(0).b().distanceTo(new Vec3(1, 1, 0)), 1e-9);
    }

    /** 0.19.0 (found by B-218): a web's leg goes out and back, and the strip going out was twisted at its tip. */
    @Test
    void aTurnBackKeepsBothStripsWhole() {
        for (final double off : new double[] {0, 1e-5, 0.01}) {   // straight back, and back with a path's rounding or a little aside
            final List<RibbonGeometry.Point> pts = List.of(p(0, 1, 0, UP), p(1, 1, 0, UP), p(0, 1, off, UP));
            final List<RibbonGeometry.Quad> q = RibbonGeometry.quads(pts, 0.2, 0);
            assertEquals(2, q.size());
            for (final RibbonGeometry.Quad s : q) {
                // as wide at each end as the ribbon, and facing up at every corner: a twisted strip has corners facing down
                assertEquals(0.2, s.a().distanceTo(s.d()), 1e-3, s.toString());
                assertEquals(0.2, s.b().distanceTo(s.c()), 1e-3, s.toString());
                final Vec3[] c = {s.a(), s.b(), s.c(), s.d()};
                for (int i = 0; i < 4; i++) {
                    assertTrue(c[(i + 1) % 4].subtract(c[i]).cross(c[(i + 2) % 4].subtract(c[(i + 1) % 4])).y > 0, "corner " + i + " of " + s);
                }
            }
        }
    }

    @Test
    void aMarkIsCutFromTheQuads() {
        final List<RibbonGeometry.Point> pts = List.of(p(0, 1, 0.5, UP), p(2, 1, 0.5, UP), p(2, 1, 0.5, WEST), p(2, 2, 0.5, WEST));
        final List<RibbonGeometry.Quad> q = RibbonGeometry.quads(pts, 0.2, 0.01);
        final List<RibbonGeometry.Quad> mark = RibbonGeometry.stretch(q, 1.5, 2.5);
        assertEquals(2, mark.size(), "a mark across the corner is cut from both strips");
        assertEquals(1.5, mark.get(0).from(), E);
        assertEquals(2.5, mark.get(1).to(), E);
        assertEquals(3, RibbonGeometry.length(pts), E);
        assertTrue(RibbonGeometry.stretch(q, 5, 6).isEmpty(), "past the end: nothing");
    }

    @Test
    void effectFilesAreReadAndRefused() {
        final EffectFile ok = EffectFile.read(JsonParser.parseString("{ \"format\": 1, \"photon\": \"mymod:split\", \"particles\": ["
                + "{ \"particle\": { \"type\": \"minecraft:crit\" }, \"count\": 16, \"spread\": 0.2, \"speed\": 0.1 },"
                + "{ \"particle\": { \"type\": \"minecraft:dust\", \"color\": [1, 1, 1], \"scale\": 1 }, \"tint\": true } ] }")).getOrThrow();
        assertEquals("mymod:split", ok.photon().orElseThrow().toString());
        assertEquals(2, ok.particles().size());
        assertTrue(ok.particles().get(1).tint());
        assertEquals(8, ok.particles().get(1).count(), "the default count");
        assertTrue(EffectFile.read(JsonParser.parseString("{ \"particles\": [] }")).isError(), "no bursts");
        assertTrue(EffectFile.read(JsonParser.parseString("{ \"particles\": [ { \"particle\": { \"type\": \"minecraft:crit\" }, \"count\": 65 } ] }")).isError(), "a count past 64");
        assertTrue(EffectFile.read(JsonParser.parseString("{ \"particles\": [ { \"particle\": \"minecraft:crit\" } ] }")).isError(), "a particle not in vanilla's form");
        assertTrue(EffectFile.read(JsonParser.parseString("{ \"format\": 2, \"particles\": [ { \"particle\": { \"type\": \"minecraft:crit\" } } ] }")).isError(), "format 2");
        assertTrue(EffectFile.read(JsonParser.parseString("{ \"sound\": \"x\", \"particles\": [ { \"particle\": { \"type\": \"minecraft:crit\" } } ] }")).isError(), "an unknown key");
        // values of the wrong type are refused, never thrown (one bad file must not break the resource reload)
        assertTrue(EffectFile.read(JsonParser.parseString("{ \"particles\": [ { \"particle\": { \"type\": \"minecraft:crit\" }, \"count\": \"many\" } ] }")).isError(), "a count as text");
        assertTrue(EffectFile.read(JsonParser.parseString("{ \"photon\": { \"id\": \"x\" }, \"particles\": [ { \"particle\": { \"type\": \"minecraft:crit\" } } ] }")).isError(), "photon as an object");
        assertTrue(EffectFile.read(JsonParser.parseString("{ \"particles\": [ { \"particle\": { \"type\": \"minecraft:crit\" }, \"tint\": [true] } ] }")).isError(), "tint as a list");
    }
}
