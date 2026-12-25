package dev.acemagex.nock.rules;

import static dev.acemagex.nock.rules.Wood.F;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BowMeshTest {

    private record Face(BowMesh.Skin skin, double[] p, double[] n) { }

    private static List<Face> faces(final Limbs limbs, final double draw) {
        final List<Face> out = new ArrayList<>();
        BowMesh.draw(limbs, draw, (skin, p, nx, ny, nz, along, length) -> {
            assertTrue(length > 0 && along >= 0);
            out.add(new Face(skin, p, new double[] {nx, ny, nz}));
        });
        return out;
    }

    /** Any bow at any draw: every face has a place, an upright of length 1, and is square to it. */
    @Test
    void everyFaceIsWhole() {
        final Random random = new Random(4);
        for (int run = 0; run < 200; run++) {
            final Set<BowMesh.Skin> seen = EnumSet.noneOf(BowMesh.Skin.class);
            for (final Face f : faces(Limbs.rough(random, F), random.nextDouble())) {
                seen.add(f.skin());
                assertEquals(12, f.p().length);
                for (final double v : f.p()) assertTrue(Math.abs(v) < 2, "a corner at " + v);
                assertEquals(1, Math.sqrt(f.n()[0] * f.n()[0] + f.n()[1] * f.n()[1] + f.n()[2] * f.n()[2]), 1e-9);
                for (int corner = 1; corner < 4; corner++) {
                    double off = 0;
                    for (int axis = 0; axis < 3; axis++) off += (f.p()[corner * 3 + axis] - f.p()[axis]) * f.n()[axis];
                    assertEquals(0, off, 2e-3, f.skin() + " leans out of its own face");
                }
            }
            assertEquals(EnumSet.allOf(BowMesh.Skin.class), seen);
        }
    }

    /** The string's two halves meet at the hook, which goes down with the draw. */
    @Test
    void theStringComesDownWithTheDraw() {
        for (final double draw : new double[] {0, 0.4, 1}) {
            double lowest = 0;
            for (final Face f : faces(Wood.even(1), draw)) {
                if (f.skin() != BowMesh.Skin.STRING) continue;
                for (int corner = 0; corner < 4; corner++) lowest = Math.min(lowest, f.p()[corner * 3 + 1]);
            }
            assertEquals(-BowShape.hook(draw), lowest, 0.03);
        }
    }
}
