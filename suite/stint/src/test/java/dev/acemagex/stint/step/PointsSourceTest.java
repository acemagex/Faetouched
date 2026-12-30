package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.DataResult;
import dev.acemagex.stint.TestEnv;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** 0.7.0 (docs/data-formats-carving-and-patterns.md): {@code stint:points}' settings read and refused at load. */
class PointsSourceTest {

    private static DataResult<Object> read(final String json) {
        return PointsSource.INSTANCE.settings(TestEnv.json(json));
    }

    @SuppressWarnings("unchecked")
    private static List<PointsSource.Path> ok(final String json) {
        final DataResult<Object> r = read(json);
        assertTrue(r.error().isEmpty(), () -> json + " was refused: " + r.error().map(e -> e.message()).orElse(""));
        return (List<PointsSource.Path>) r.result().orElseThrow();
    }

    private static void refused(final String why, final String json) {
        assertTrue(read(json).error().isPresent(), why + ": " + json);
    }

    /** {@code n} points along x, as JSON. */
    private static String line(final int n) {
        final StringBuilder b = new StringBuilder("[");
        for (int i = 0; i < n; i++) b.append(i == 0 ? "" : ", ").append("[").append(i % 60).append(", 1, 0]");
        return b.append("]").toString();
    }

    private static String paths(final int... sizes) {
        final StringBuilder b = new StringBuilder("{ \"paths\": [");
        for (int i = 0; i < sizes.length; i++) b.append(i == 0 ? "" : ", ").append(line(sizes[i]));
        return b.append("] }").toString();
    }

    @Test
    void pathsReadAsArraysAndAsPointsWithAFace() {
        final List<PointsSource.Path> p = ok("{ \"paths\": [ [[0.5, 1.001, 0.2], [0.5, 1.001, 0.8]],"
                + " { \"points\": [[1, 2, 3], [4, 5, 6], [7, 8, 9]], \"face\": \"north\" } ] }");
        assertEquals(2, p.size());
        assertEquals(List.of(new Vec3(0.5, 1.001, 0.2), new Vec3(0.5, 1.001, 0.8)), p.get(0).points());
        assertEquals(Optional.empty(), p.get(0).face(), "a bare list names no face: the world tells it when the step begins");
        assertEquals(3, p.get(1).points().size());
        assertEquals(new Vec3(7, 8, 9), p.get(1).points().get(2));
        assertEquals(Optional.of(Direction.NORTH), p.get(1).face());
    }

    @Test
    void theBoundsAreInclusive() {
        assertEquals(16, ok(paths(2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2)).size(), "16 paths");
        assertEquals(1, ok(paths(2)).size(), "2 points");
        assertEquals(64, ok(paths(64)).get(0).points().size(), "64 points");
        assertEquals(4, ok(paths(64, 64, 64, 64)).size(), "256 points in all");
        ok("{ \"paths\": [ [[63, -63, 63], [-63, 63, -63]] ] }");
    }

    @Test
    void theCountsAreChecked() {
        refused("no paths key", "{ }");
        refused("paths is no list", "{ \"paths\": 3 }");
        refused("an empty list", "{ \"paths\": [] }");
        refused("17 paths", paths(2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2));
        refused("a path of 1 point", paths(1));
        refused("a path of 65 points", paths(65));
        refused("257 points in all", paths(64, 64, 64, 63, 2));
        refused("a path that is no list", "{ \"paths\": [ 5 ] }");
        refused("a path object with no points", "{ \"paths\": [ { \"face\": \"up\" } ] }");
    }

    @Test
    void thePointsAreChecked() {
        refused("a point of 2 numbers", "{ \"paths\": [ [[0, 0], [1, 1]] ] }");
        refused("a point of 4 numbers", "{ \"paths\": [ [[0, 0, 0, 0], [1, 1, 1]] ] }");
        refused("a coordinate past 63", "{ \"paths\": [ [[0, 0, 0], [64, 0, 0]] ] }");
        refused("a coordinate past -63", "{ \"paths\": [ [[0, 0, 0], [0, -63.5, 0]] ] }");
        refused("a string coordinate", "{ \"paths\": [ [[0, 0, 0], [\"1\", 0, 0]] ] }");
    }

    @Test
    void unknownKeysAndBadFacesAreRefused() {
        refused("a key beside paths", "{ \"paths\": [ [[0, 0, 0], [1, 0, 0]] ], \"tolerance\": 0.1 }");
        refused("a key in a path", "{ \"paths\": [ { \"points\": [[0, 0, 0], [1, 0, 0]], \"normal\": \"up\" } ] }");
        refused("a bad face name", "{ \"paths\": [ { \"points\": [[0, 0, 0], [1, 0, 0]], \"face\": \"sideways\" } ] }");
        refused("a face that is no string", "{ \"paths\": [ { \"points\": [[0, 0, 0], [1, 0, 0]], \"face\": 3 } ] }");
    }
}
