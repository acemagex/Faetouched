package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.RibbonPoint;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * Stint 0.7.3 (B-194): the trace stroke's drawings reach Heddle in an order Heddle takes, through press, samples, a
 * record update mid-stroke, release and a second press. The author's wall trace on 0.7.2 died at the first sample after
 * a record update: "the scene already has a drawing stroke", and Heddle stopped every trace for the session. No headless
 * run draws a scene, so the client's rule is held here, against a canvas that keeps Heddle's own rules
 * ({@code SceneService.Shown}: a stamp whose key the scene as put holds is refused; a put starts with no stamps; a stamped
 * ribbon is drawn from a state made once per key ({@code state}, {@code computeIfAbsent}) that only {@code removeDrawing}
 * clears, so a stamp put over another of the same key is not what is drawn).
 */
class TraceStrokeTest {

    /** Heddle's scene handle as far as the stroke uses it. */
    static final class HeddleRule implements TraceStroke.Canvas {
        List<Drawing> scene = List.of();
        final Map<String, Drawing> stamps = new HashMap<>();
        /** Heddle's ribbon state per key, made from the drawing the first frame finds and kept until removed or put anew. */
        final Map<String, List<RibbonPoint>> ribbons = new HashMap<>();
        int puts;

        @Override
        public void put(final List<Drawing> drawings) {
            scene = List.copyOf(drawings);
            stamps.clear();
            ribbons.clear();
            puts++;
        }

        @Override
        public void remove(final String key) {
            stamps.remove(key);
            ribbons.remove(key);
        }

        /** A frame drawn: each stamped ribbon's points as Heddle draws them. */
        void frame() {
            for (final Drawing d : stamps.values()) {
                if (d instanceof Drawing.Ribbon r) ribbons.computeIfAbsent(r.key(), k -> new java.util.ArrayList<>(r.points()));
            }
        }

        @Override
        public void stamp(final Drawing d) {
            if (scene.stream().anyMatch(x -> x.key().equals(d.key()))) throw new IllegalArgumentException("the scene already has a drawing " + d.key());
            stamps.remove(d.key());
            stamps.put(d.key(), d);
        }

        /** The stroke's points as drawn on the next frame. */
        int strokePoints() {
            frame();
            final List<RibbonPoint> p = ribbons.get(TraceStroke.KEY);
            return p == null ? 0 : p.size();
        }
    }

    private static final ResourceKey<Level> DIM = ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld"));

    private static RibbonPoint pt(final double x) {
        return new RibbonPoint(new Anchor.Point(DIM, new Vec3(x, 0.5, 0), Optional.of(new Vec3(0, 0, -1))));
    }

    private static List<Drawing> paths() {
        return List.of(new Drawing.Ribbon("path.0", List.of(pt(0.2), pt(2.8)), 0.04F, 0x90E6D7B0, List.of(), Layer.RIBBON));
    }

    @Test
    void aStrokeLivesThroughARecordUpdateAndASecondPress() {
        final HeddleRule c = new HeddleRule();
        final TraceStroke s = new TraceStroke();
        s.put(c, paths(), 0.03F, 0xE0FFC832);                         // the step opens
        s.press();
        s.add(pt(0.2));
        s.add(pt(0.3));
        assertDoesNotThrow(() -> s.stamp(c, 0.03F, 0xE0FFC832));      // the first samples
        assertEquals(2, c.strokePoints(), "drawn");
        s.add(pt(0.25));
        s.stamp(c, 0.03F, 0xE0FFC832);                                 // more samples before any put: the drawn ribbon grows
        assertEquals(3, c.strokePoints(), "a later stamp is what is drawn");
        s.put(c, paths(), 0.03F, 0xE0FFC832);                         // a record update mid-stroke (0.7.2 died after this)
        assertEquals(3, c.strokePoints(), "the stroke is stamped again after the put");
        s.add(pt(0.4));
        assertDoesNotThrow(() -> s.stamp(c, 0.03F, 0xE0FFC832));      // the next samples
        assertEquals(4, c.strokePoints());
        s.put(c, paths(), 0.03F, 0xE0FFC832);                         // another update
        s.add(pt(0.5));
        assertDoesNotThrow(() -> s.stamp(c, 0.03F, 0xE0FFC832));
        s.end();                                                       // release
        s.put(c, paths(), 0.03F, 0xE0FFC832);
        assertEquals(0, c.strokePoints(), "a released stroke is gone");
        s.press();                                                     // a second stroke
        s.add(pt(1.0));
        s.add(pt(1.1));
        assertDoesNotThrow(() -> s.stamp(c, 0.03F, 0xE0FFC832));
        assertEquals(2, c.strokePoints());
        assertTrue(c.scene.stream().noneMatch(d -> d.key().equals(TraceStroke.KEY)), "the stroke is never put with the scene");
    }

    @Test
    void zeroSevenTwosOrderIsRefused() {
        // control: 0.7.2 put the stroke inside the scene and then stamped it: the canvas refuses, as Heddle did in his game
        final HeddleRule c = new HeddleRule();
        final Drawing.Ribbon stroke = new Drawing.Ribbon(TraceStroke.KEY, List.of(pt(0.2), pt(0.3)), 0.03F, 0xE0FFC832, List.of(), Layer.MARK);
        c.put(List.of(paths().get(0), stroke));
        assertThrows(IllegalArgumentException.class, () -> c.stamp(stroke));
        // and the stroke class will not be handed such a scene
        assertThrows(IllegalArgumentException.class, () -> new TraceStroke().put(c, List.of(stroke), 0.03F, 0));
    }

    @Test
    void aShortStrokeIsNotStamped() {
        final HeddleRule c = new HeddleRule();
        final TraceStroke s = new TraceStroke();
        s.put(c, paths(), 0.03F, 0);
        s.press();
        s.add(pt(0.2));
        s.stamp(c, 0.03F, 0);
        assertEquals(0, c.strokePoints(), "one point is no ribbon");
    }
}
