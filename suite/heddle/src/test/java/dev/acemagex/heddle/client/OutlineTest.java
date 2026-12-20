package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.junit.jupiter.api.Test;

/** 0.12.0 (B-171): a block outline's edges, the depth each outline is drawn with, and the setting outline_through. */
class OutlineTest {

    @Test
    void anOutlineIsTheTwelveEdgesOfTheCubeJustOutsideIt() {
        final List<float[]> edges = OutlineGeometry.edges();
        assertEquals(12, edges.size());
        final float lo = -OutlineGeometry.MARGIN;
        final float hi = 1 + OutlineGeometry.MARGIN;
        final Set<String> seen = new HashSet<>();
        for (final float[] e : edges) {
            int along = 0;
            for (int i = 0; i < 3; i++) {
                assertTrue(e[i] == lo || e[i] == hi, "every end on the grown cube's corners");
                assertTrue(e[i + 3] == lo || e[i + 3] == hi);
                if (e[i] != e[i + 3]) along++;
            }
            assertEquals(1, along, "an edge runs along one axis only");
            assertTrue(seen.add(java.util.Arrays.toString(e)), "no edge twice");
        }
        // control: the margin keeps the lines off the block's own faces
        assertTrue(OutlineGeometry.MARGIN > 0);
    }

    @Test
    void anOutlineIsSeenThroughOnlyWhenItAsksAndThePlayerAllows() {
        assertEquals(OutlineService.Depth.THROUGH, OutlineService.depth(true, true));
        assertEquals(OutlineService.Depth.TESTED, OutlineService.depth(true, false), "outline_through off: depth tested");
        assertEquals(OutlineService.Depth.TESTED, OutlineService.depth(false, true), "an outline that does not ask: depth tested");
        assertEquals(OutlineService.Depth.TESTED, OutlineService.depth(false, false));
    }

    @Test
    void theSettingIsOnByDefault() {
        final ModConfigSpec.ValueSpec spec = ClientConfig.SPEC.getSpec().get("outline_through");
        assertEquals(true, spec.getDefault());
        assertTrue(ClientConfig.outlineThrough(), "before the file is read: on");
    }
}
