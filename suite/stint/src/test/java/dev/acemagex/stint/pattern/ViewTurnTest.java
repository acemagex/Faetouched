package dev.acemagex.stint.pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.PropPose;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** B-197 (knowledge/archive/suite-api-sketches/stint/api-sketch-patterns.md, section 4.6): the log's quarter turns, and the angles Heddle's pose takes for them. */
class ViewTurnTest {

    /** The largest angle, in degrees, between where two turns put an arrow along any axis. */
    private static double apart(final Quaternionf a, final Quaternionf b) {
        double worst = 0;
        for (final Vector3f v : new Vector3f[] {new Vector3f(1, 0, 0), new Vector3f(0, 1, 0), new Vector3f(0, 0, 1)}) {
            worst = Math.max(worst, Math.toDegrees(a.transform(new Vector3f(v)).angle(b.transform(new Vector3f(v)))));
        }
        return worst;
    }

    private static Quaternionf asPosed(final Quaternionf q) {
        return PropPose.DEFAULT.withTurn(ViewTurn.angles(q)).rotation();
    }

    private static String key(final Quaternionf q) {
        final StringBuilder s = new StringBuilder();
        for (final Vector3f v : new Vector3f[] {new Vector3f(1, 0, 0), new Vector3f(0, 1, 0)}) {
            final Vector3f w = q.transform(v);
            s.append(Math.round(w.x)).append(Math.round(w.y)).append(Math.round(w.z)).append(' ');
        }
        return s.toString();
    }

    /** Every way the log can rest, reached by quarter turns from upright. */
    private static Map<String, ViewTurn> rests() {
        final Map<String, ViewTurn> all = new HashMap<>();
        for (int y = 0; y < 4; y++) {
            for (int x = 0; x < 4; x++) {
                for (int z = 0; z < 4; z++) {
                    final ViewTurn t = new ViewTurn();
                    t.turn(Direction.UP, y, 0);
                    t.turn(Direction.EAST, x, 1);
                    t.turn(Direction.SOUTH, z, 2);
                    all.putIfAbsent(key(t.rest()), t);
                }
            }
        }
        return all;
    }

    @Test
    void theAnglesGiveBackEveryRestAndEveryEaseBetweenThem() {
        final Map<String, ViewTurn> rests = rests();
        assertEquals(24, rests.size());
        int eased = 0;
        for (final ViewTurn t : rests.values()) {
            assertEquals(0, apart(t.rest(), asPosed(t.rest())), 0.01);
            for (final Direction d : Direction.values()) {
                final ViewTurn u = new ViewTurn();
                u.turn(Direction.UP, 0, 0);
                // the same rest again, then one quarter on
                final ViewTurn from = copy(t);
                from.turn(d, 1, 10);
                for (int i = 0; i <= 50; i++) {
                    final Quaternionf q = from.at(10 + ViewTurn.EASE * i / 50);
                    assertEquals(0, apart(q, asPosed(q)), 0.05, d + " at " + i);
                    eased++;
                }
            }
        }
        assertEquals(24 * 6 * 51, eased);
    }

    private static ViewTurn copy(final ViewTurn t) {
        for (int y = 0; y < 4; y++) {
            for (int x = 0; x < 4; x++) {
                for (int z = 0; z < 4; z++) {
                    final ViewTurn c = new ViewTurn();
                    c.turn(Direction.UP, y, 0);
                    c.turn(Direction.EAST, x, 1);
                    c.turn(Direction.SOUTH, z, 2);
                    if (key(c.rest()).equals(key(t.rest()))) return c;
                }
            }
        }
        throw new AssertionError("no such rest");
    }

    @Test
    void aQuarterBringsTheSideItSays() {
        // the author looks north, so south is toward them and east is to their right
        final ViewTurn t = new ViewTurn();
        assertEquals(Direction.SOUTH, t.inLog(Direction.SOUTH));
        t.turn(Direction.UP, 1, 0);
        assertEquals(Direction.SOUTH, t.inLog(Direction.EAST), "the side that faced them has gone to their right");
        final ViewTurn tip = new ViewTurn();
        tip.turn(Direction.EAST, 1, 0);
        assertEquals(Direction.UP, tip.inLog(Direction.SOUTH), "the top has come toward them");
    }

    @Test
    void aTurnEasesAndManyTurnsDoNotDrift() {
        final ViewTurn t = new ViewTurn();
        t.turn(Direction.UP, 1, 5);
        assertTrue(t.turning(5.1));
        assertEquals(45, apart(new Quaternionf(), t.at(5 + ViewTurn.EASE / 2)), 0.1);
        assertFalse(t.turning(5.5));
        for (int i = 0; i < 4000; i++) t.turn(Direction.values()[i % 6], 1, 6 + i);
        final ViewTurn u = new ViewTurn();
        u.turn(Direction.UP, 1, 0);
        for (int i = 0; i < 4000; i++) u.turn(Direction.values()[i % 6], 1, 6 + i);
        assertEquals(0, apart(t.rest(), u.rest()), 1e-4);
        final Vector3f v = t.rest().transform(new Vector3f(1, 0, 0));
        assertEquals(1, Math.max(Math.abs(v.x), Math.max(Math.abs(v.y), Math.abs(v.z))), 1e-5, "still square to the world");
    }
}
