package dev.acemagex.heddle.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.util.Map;
import java.util.Random;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** Heddle 0.26.0: how a layer's sprites begin, move, age and go. */
class SpriteFieldTest {

    private static final float E = 1.0E-3F;
    private static final Vector3f UP = new Vector3f(0, 1, 0);
    private static final Vector3f EAST = new Vector3f(1, 0, 0);

    private static SpriteField field(final String layer, final float scale) {
        final EffectLayer l = LayeredEffect.read(JsonParser.parseString("{ \"format\": 2, \"layers\": [ " + layer + " ] }"), Map.of()).getOrThrow().plain().get(0);
        final Random r = new Random(7);
        return new SpriteField(l, scale, r::nextFloat);
    }

    @Test
    void theyLiveTheirLifeAndGo() {
        final SpriteField f = field("{ \"burst\": 1, \"life\": 3 }", 1);
        for (int i = 0; i < 40; i++) assertTrue(f.add(UP, 0, 0, 0));   // past the 16 it starts with
        assertEquals(40, f.count());
        f.tick(UP);
        f.tick(UP);
        assertEquals(40, f.count());
        assertEquals(2 / 3F, f.share(39, 0), E);
        f.tick(UP);
        assertEquals(0, f.count());
    }

    @Test
    void theOneWhoseLifeEndsLeavesTheOthersAsTheyWere() {
        final SpriteField f = field("{ \"burst\": 1, \"life\": 4 }", 1);
        f.add(UP, 1, 0, 0);
        f.tick(UP);
        f.add(UP, 2, 0, 0);
        f.add(UP, 3, 0, 0);
        for (int i = 0; i < 3; i++) f.tick(UP);
        assertEquals(2, f.count());
        assertEquals(5, f.x(0, 1) + f.x(1, 1), E, "the first is gone, not another");
        assertEquals(3 / 4F, f.share(0, 0), E, "and the one moved to its place keeps its age");
    }

    @Test
    void aNewOneFarAwayIsWithinReachAtOnce() {
        final SpriteField f = field("{ \"burst\": 1 }", 1);
        f.add(UP, 0, -15, 0);
        assertEquals(15, f.reach(), E, "or the game would not draw it in its first tick");
    }

    @Test
    void eachKeepsTheLightItBeganIn() {
        final SpriteField f = field("{ \"burst\": 1, \"life\": 4 }", 1);
        f.lit(1);
        f.add(UP, 0, 0, 0);
        f.tick(UP);
        for (int i = 2; i <= 20; i++) {   // past the 16 it starts with
            f.lit(i);
            f.add(UP, 0, 0, 0);
        }
        assertEquals(1, f.light(0));
        assertEquals(20, f.light(19));
        for (int i = 0; i < 3; i++) f.tick(UP);
        assertEquals(20, f.light(0), "the last one, in the place of the one that went");
    }

    @Test
    void aLayerHasNoMoreThanItMay() {
        final SpriteField f = field("{ \"burst\": 1 }", 1);
        for (int i = 0; i < EffectLayer.MAX_SPRITES; i++) assertTrue(f.add(UP, 0, 0, 0));
        assertFalse(f.add(UP, 0, 0, 0));
        assertEquals(EffectLayer.MAX_SPRITES, f.count());
    }

    @Test
    void speedsAreBlocksASecondAndScaleWithTheEffect() {
        final SpriteField f = field("{ \"burst\": 1, \"life\": 100, \"push\": 4 }", 1);
        f.add(EAST, 0, 0, 0);
        for (int i = 0; i < 20; i++) f.tick(EAST);
        assertEquals(4, f.x(0, 1), E, "4 blocks in a second");
        assertEquals(3.8F, f.x(0, 0), E, "and drawn between where it was and is");
        final SpriteField big = field("{ \"burst\": 1, \"life\": 100, \"push\": 4, \"size\": 1 }", 2);
        big.add(EAST, 0, 0, 0);
        for (int i = 0; i < 20; i++) big.tick(EAST);
        assertEquals(8, big.x(0, 1), E);
        assertEquals(2, big.size(0), E);
        assertEquals(8, big.reach(), E);
    }

    @Test
    void dragIsWhatIsLostInASecond() {
        final SpriteField f = field("{ \"burst\": 1, \"life\": 100, \"push\": 4, \"drag\": 0.75 }", 1);
        f.add(EAST, 0, 0, 0);
        for (int i = 0; i < 20; i++) f.tick(EAST);
        assertEquals(1 / 20F, f.motion(0, 0), E, "a quarter of 4 blocks a second is left");
    }

    @Test
    void liftIsGainedEachSecond() {
        final SpriteField f = field("{ \"burst\": 1, \"life\": 100, \"lift\": -20 }", 1);
        f.add(EAST, 0, 0, 0);
        for (int i = 0; i < 20; i++) f.tick(EAST);
        assertEquals(-1, f.motion(0, 1), E, "falling 20 blocks a second after one");
    }

    @Test
    void aRingLiesAcrossTheWay() {
        final SpriteField f = field("{ \"burst\": 1, \"shape\": \"ring\", \"radius\": 2, \"speed\": 20 }", 1);
        for (int i = 0; i < 50; i++) {
            final SpriteField.Start s = f.begin(EAST);
            assertEquals(0, s.at().x, E);
            assertEquals(2, s.at().length(), E);
            assertEquals(1, s.motion().length(), E, "20 blocks a second is one a tick");
            assertEquals(2, s.at().dot(s.motion()), E, "straight out");
        }
        final SpriteField ball = field("{ \"burst\": 1, \"shape\": \"ball\", \"radius\": 2 }", 1);
        double sum = 0;
        for (int i = 0; i < 2000; i++) {
            final float far = ball.begin(UP).at().length();
            assertTrue(far <= 2 + E);
            sum += far;
        }
        assertEquals(1.5, sum / 2000, 0.05, "evenly through the ball: three quarters of the way out on average");
    }

    @Test
    void aSwirlTurnsAboutTheWay() {
        final SpriteField f = field("{ \"burst\": 1, \"life\": 100, \"shape\": \"ring\", \"radius\": 2, \"swirl\": 90 }", 1);
        f.add(UP, 5, 0, 0);
        final Vector3f from = new Vector3f(f.x(0, 1) - 5, f.y(0, 1), f.z(0, 1));
        for (int i = 0; i < 20; i++) f.tick(UP);
        final Vector3f now = new Vector3f(f.x(0, 1) - 5, f.y(0, 1), f.z(0, 1));
        assertEquals(2, now.length(), 0.01F, "about where it was let go, not the field's middle");
        assertEquals(0, from.dot(now), 0.01F, "a quarter turn in a second");
    }

    @Test
    void acrossIsAcrossForEveryWay() {
        for (final Vector3f way : new Vector3f[] {UP, EAST, new Vector3f(0, -1, 0), new Vector3f(1, 2, 3).normalize()}) {
            assertEquals(0, SpriteField.side(way).dot(way), E);
            assertEquals(1, SpriteField.side(way).length(), E);
        }
    }
}
