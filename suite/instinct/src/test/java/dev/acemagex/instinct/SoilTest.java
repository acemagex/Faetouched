package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.way.Soil;
import dev.acemagex.instinct.way.Soil.Fill;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Earth from height 10 down, air above it, and what a test puts in; a hound is to come up in the middle of block 0, 0. */
class SoilTest {
    private static final double HALF = 0.4;
    private static final double HIGH = 0.95;
    private final Map<List<Integer>, Fill> put = new HashMap<>();
    /** Where a roof lies, and at which height it ends. */
    private final Map<List<Integer>, Integer> roofs = new HashMap<>();
    private final Soil.Land land = new Soil.Land() {
        @Override
        public Fill at(final int x, final int y, final int z) {
            return put.getOrDefault(List.of(x, y, z), y < 10 ? Fill.EARTH : Fill.OPEN);
        }

        @Override
        public boolean roofed(final int x, final int y, final int z) {
            return roofs.getOrDefault(List.of(x, z), y) > y;
        }
    };

    private String refuses(final double y) {
        return Soil.refuses(land, 0.5, y, 0.5, HALF, HIGH);
    }

    @Test
    void openNaturalGroundWillDo() {
        assertNull(refuses(10));
    }

    @Test
    void notOutOfWhatSomebodyBuilt() {
        put.put(List.of(0, 9, 0), Fill.OTHER); // a floor of planks
        assertTrue(refuses(10).contains("no natural ground"));
        put.clear();
        put.put(List.of(-1, 9, 1), Fill.OTHER); // beside a path of theirs: its tail would lie on it
        assertTrue(refuses(10).contains("no natural ground"));
        put.clear();
        put.put(List.of(2, 9, 0), Fill.OTHER); // two blocks off
        assertNull(refuses(10));
    }

    private void layer(final int y, final Fill of) {
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) put.put(List.of(x, y, z), of);
    }

    @Test
    void notOutOfStoneThatWasLaid() {
        layer(9, Fill.STONE);
        assertEquals("stone was laid on the earth there", refuses(10));
        layer(8, Fill.STONE);
        assertEquals("stone was laid on the earth there", refuses(10));
        layer(7, Fill.STONE);
        assertNull(refuses(10), "a bare mountain");
        layer(9, Fill.EARTH);
        assertNull(refuses(10), "earth on stone, as the land has it");
    }

    @Test
    void notInAHouse() {
        roofs.put(List.of(1, 1), 14);
        assertEquals("there is a roof over it", refuses(10));
        roofs.put(List.of(1, 1), 10);
        assertNull(refuses(10));
    }

    @Test
    void notOutOfAFloorOverARoom() {
        for (int depth = 1; depth <= 3; depth++) {
            put.clear();
            put.put(List.of(0, 10 - depth, 0), Fill.OPEN);
            assertTrue(refuses(10).contains("no natural ground"), "a room " + depth + " blocks below");
        }
        put.clear();
        put.put(List.of(0, 6, 0), Fill.OPEN);
        assertNull(refuses(10), "a cave farther down");
        assertTrue(Math.ceil(Soil.deep(HIGH)) < 3, "it begins deeper than was looked");
        assertTrue(Soil.deep(HIGH) > 1.125, "its ears show before it begins: hound.geo.json is 1.125 blocks high");
    }

    @Test
    void notInWaterNorWhereSomethingStands() {
        put.put(List.of(0, 10, 0), Fill.OTHER); // water
        assertEquals("it has no room there", refuses(10));
        put.clear();
        put.put(List.of(1, 10, 1), Fill.EARTH); // a step up
        assertEquals("it has no room there", refuses(10));
        put.clear();
        put.put(List.of(0, 9, 0), Fill.OTHER); // the bed of a brook, filled to its brim
        assertTrue(refuses(10).contains("no natural ground"));
    }

    @Test
    void notOutOfHalfABlock() {
        assertEquals("the ground there is no whole block", refuses(9.9375)); // a path somebody trod
        assertEquals("the ground there is no whole block", refuses(10.5));
    }

    @Test
    void whoIsHigherNeedsMore() {
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) put.put(List.of(x, 13, z), Fill.OTHER); // leaves
        assertNull(refuses(10));
        assertEquals("it has no room there", Soil.refuses(land, 0.5, 10, 0.5, 0.5, 4.95));
    }
}
