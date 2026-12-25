package dev.acemagex.nock.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.nock.rules.ArrowShape.Skin;
import dev.acemagex.nock.rules.Truing.Off;
import dev.acemagex.nock.rules.Truing.Part;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ArrowShapeTest {

    private static final double PIXEL = 1 / 16.0;

    private record Face(Skin skin, double[] p, double nx, double ny, double nz) { }

    private static List<Face> faces(final Truing t, final double angle) {
        final List<Face> out = new ArrayList<>();
        ArrowShape.arrow(t, angle, (skin, p, nx, ny, nz) -> out.add(new Face(skin, p, nx, ny, nz)));
        return out;
    }

    private static Truing only(final Part part, final double pixels) {
        final List<Off> parts = new ArrayList<>(List.of(Off.NONE, Off.NONE, Off.NONE));
        parts.set(part.ordinal(), new Off(pixels, 0));
        return new Truing(parts, 0);
    }

    /** The highest and the lowest the wood's middle comes at a place along the arrow, over one turn. */
    private static double swing(final Truing t, final double fromX, final double toX) {
        double low = 9;
        double high = -9;
        for (int tick = 0; tick < Truing.TURN; tick++) {
            for (final Face f : faces(t, Truing.angle(tick, 0))) {
                if (f.skin() != Skin.WOOD) continue;
                double x = 0;
                double y = 0;
                for (int i = 0; i < 4; i++) {
                    x += f.p()[i * 3] / 4;
                    y += f.p()[i * 3 + 1] / 4;
                }
                if (x < fromX || x > toX) continue;
                low = Math.min(low, y);
                high = Math.max(high, y);
            }
        }
        return high - low;
    }

    /** What the author chose the spin for: of a part one pixel off, only its own stretch swings, and the others only turn. */
    @Test
    void onlyThePartThatIsOffSwings() {
        final double still = swing(only(Part.HEAD, 0), -1, 1);
        for (final Part off : Part.values()) {
            for (final Part seen : Part.values()) {
                final double from = ArrowShape.middle(seen) - ArrowShape.length(seen) / 2;
                final double swing = swing(only(off, 1), from + 0.01, from + ArrowShape.length(seen) - 0.01);
                if (off == seen) assertTrue(swing > still + 1.1 * PIXEL, off + " swings " + swing / PIXEL + " pixels, still " + still / PIXEL);
                else assertEquals(still, swing, 0.02 * PIXEL, seen + " with the " + off + " off");
            }
        }
    }

    @Test
    void thePartsLieEndToEnd() {
        assertEquals(ArrowShape.middle(Part.FEATHERS) + ArrowShape.length(Part.FEATHERS) / 2, ArrowShape.middle(Part.WOOD) - ArrowShape.length(Part.WOOD) / 2, 1e-9);
        assertEquals(ArrowShape.middle(Part.WOOD) + ArrowShape.length(Part.WOOD) / 2, ArrowShape.middle(Part.HEAD) - ArrowShape.length(Part.HEAD) / 2, 1e-9);
        assertEquals(-ArrowShape.LENGTH / 2, ArrowShape.middle(Part.FEATHERS) - ArrowShape.length(Part.FEATHERS) / 2, 1e-9);
    }

    @Test
    void aPartsFaultGrowsFromNothingAtTheRests() {
        for (final Part part : Part.values()) {
            double most = 0;
            for (int i = 0; i <= 1000; i++) most = Math.max(most, ArrowShape.share(part, i / 1000.0));
            assertEquals(1, most, 1e-4, part.toString());
            assertEquals(0, ArrowShape.share(part, ArrowShape.BACK_REST), 1e-9);
            assertEquals(0, ArrowShape.share(part, ArrowShape.FRONT_REST), 1e-9);
        }
    }

    @Test
    void theArrowIsDrawnWhereTheRuleHasIt() {
        final Truing t = only(Part.HEAD, 3);
        final double angle = 1.1;
        double tip = -9;
        double y = 0;
        for (final Face f : faces(t, angle)) {
            for (int i = 0; i < 4; i++) {
                if (f.skin() == Skin.HEAD && f.p()[i * 3] > tip) {
                    tip = f.p()[i * 3];
                    y = f.p()[i * 3 + 1];
                }
            }
        }
        assertEquals(t.off(Part.HEAD).height(angle) * ArrowShape.share(Part.HEAD, 1.03) * PIXEL, y, 1e-9);
    }

    @Test
    void everyFaceIsWhole() {
        final List<Face> all = faces(only(Part.WOOD, 2), 0.4);
        ArrowShape.rests(0.5, (skin, p, nx, ny, nz) -> all.add(new Face(skin, p, nx, ny, nz)));
        for (final Skin skin : Skin.values()) assertTrue(all.stream().anyMatch(f -> f.skin() == skin), skin.toString());
        for (final Face f : all) {
            assertEquals(12, f.p().length);
            for (final double v : f.p()) assertTrue(Math.abs(v) < 1, "a corner at " + v);
            assertEquals(1, Math.sqrt(f.nx() * f.nx() + f.ny() * f.ny() + f.nz() * f.nz()), 1e-9);
        }
    }
}
