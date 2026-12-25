package dev.acemagex.pollard.client;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Scene;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** A cut that gets deeper is drawn as deep as it is, and never in a way that makes Heddle stop the view: no headless run draws a scene, so it is held here against Heddle's rules. */
class SketchTest {

    private final FakeScenes heddle = new FakeScenes();
    private final Sketch sketch = new Sketch(() -> heddle, FakeScenes.ID);

    @Test
    void aCutGoneOnWithIsDrawnDeeperEachTick() {
        // let be half way, so the cut is among the lines when the work is shown again
        sketch.put(FakeScenes.TREE, List.of(FakeScenes.pick("cut")), List.of(FakeScenes.line("guide", 1), FakeScenes.line("kerf", 0.2)));
        assertEquals(0.2, heddle.seen(FakeScenes.TREE, "kerf"), 1e-6);
        for (int tick = 1; tick <= 5; tick++) {
            final double deep = 0.2 + tick * 0.05;
            assertDoesNotThrow(() -> sketch.stamp(FakeScenes.TREE, List.of(FakeScenes.line("kerf", deep))));
            assertEquals(deep, heddle.seen(FakeScenes.TREE, "kerf"), 1e-6, "tick " + tick);
        }
        assertEquals(1, heddle.seen(FakeScenes.TREE, "guide"), 1e-6, "what stands still went");
        // let go, and set to it once more
        sketch.put(FakeScenes.TREE, List.of(FakeScenes.pick("cut")), List.of(FakeScenes.line("kerf", 0.45)));
        assertFalse(heddle.shows(FakeScenes.TREE, "guide"), "a line not put again stays");
        assertDoesNotThrow(() -> sketch.stamp(FakeScenes.TREE, List.of(FakeScenes.line("kerf", 0.5))));
        assertEquals(0.5, heddle.seen(FakeScenes.TREE, "kerf"), 1e-6);
    }

    @Test
    void theFirstCutIsDrawnToo() {
        sketch.put(FakeScenes.TREE, List.of(FakeScenes.pick("cut")), List.of());
        sketch.stamp(FakeScenes.TREE, List.of(FakeScenes.line("kerf", 0.1)));
        sketch.stamp(FakeScenes.TREE, List.of(FakeScenes.line("kerf", 0.3)));
        assertEquals(0.3, heddle.seen(FakeScenes.TREE, "kerf"), 1e-6);
    }

    @Test
    void whatASceneCannotHoldIsLeftOut() {
        final List<Drawing> many = IntStream.range(0, Scene.MAX_DRAWINGS + 10).mapToObj(n -> FakeScenes.line("line." + n, 1)).toList();
        assertDoesNotThrow(() -> sketch.put(FakeScenes.TREE, List.of(), many));
        assertTrue(heddle.shows(FakeScenes.TREE, "line." + (Scene.MAX_DRAWINGS - 1)));
        assertFalse(heddle.shows(FakeScenes.TREE, "line." + Scene.MAX_DRAWINGS));
        // one that is there already is still redrawn
        sketch.stamp(FakeScenes.TREE, List.of(FakeScenes.line("line.3", 2), FakeScenes.line("one_more", 2)));
        assertEquals(2, heddle.seen(FakeScenes.TREE, "line.3"), 1e-6);
        assertFalse(heddle.shows(FakeScenes.TREE, "one_more"));
    }

    @Test
    void withNothingToShowThereIsNoScene() {
        sketch.put(FakeScenes.TREE, List.of(), List.of(FakeScenes.line("strip", 1)));
        sketch.put(FakeScenes.TREE, List.of(), List.of());
        assertTrue(heddle.get(FakeScenes.ID, FakeScenes.TREE).isEmpty());
        sketch.stamp(FakeScenes.TREE, List.of());
        assertTrue(heddle.get(FakeScenes.ID, FakeScenes.TREE).isEmpty());
        // one who only watches holds nothing, and sees the first cut all the same
        sketch.stamp(FakeScenes.TREE, List.of(FakeScenes.line("kerf", 0.1)));
        sketch.stamp(FakeScenes.TREE, List.of(FakeScenes.line("kerf", 0.2)));
        assertEquals(0.2, heddle.seen(FakeScenes.TREE, "kerf"), 1e-6);
    }

    /** What the views did before, shown to break the rules this test holds them to. */
    @Test
    void theRulesAreHeddles() {
        heddle.put(FakeScenes.ID, Scene.of(FakeScenes.TREE).withDrawings(List.of(FakeScenes.line("kerf", 0.2))));
        assertThrows(IllegalArgumentException.class, () -> heddle.get(FakeScenes.ID, FakeScenes.TREE).orElseThrow().putDrawing(FakeScenes.line("kerf", 0.3)));
        heddle.put(FakeScenes.ID, Scene.of(FakeScenes.TREE));
        heddle.get(FakeScenes.ID, FakeScenes.TREE).orElseThrow().putDrawing(FakeScenes.line("kerf", 0.2));
        assertEquals(0.2, heddle.seen(FakeScenes.TREE, "kerf"), 1e-6);
        heddle.get(FakeScenes.ID, FakeScenes.TREE).orElseThrow().putDrawing(FakeScenes.line("kerf", 0.3));
        assertEquals(0.2, heddle.seen(FakeScenes.TREE, "kerf"), 1e-6, "a stamp over another is not what is drawn");
    }
}
