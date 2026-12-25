package dev.acemagex.effluvia.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Walks an eye along x through a cloud from x = 0 to x = 3, and adds up what covers the view: the tint and the face before it. */
class GasViewTest {

    private static final double FACE = 0.6;
    private static final double FRAME = 1 / 60.0;
    private static final double STEP = 4.3 * FRAME;
    private static final Vec3 EAST = new Vec3(1, 0, 0);
    private static final Vec3 WEST = new Vec3(-1, 0, 0);
    private static final Object GAS = new Object();

    private static GasView.Here at(final double x, final double y, final int layers) {
        return x < 0 || x >= 3 ? null : new GasView.Here(GAS, new BlockPos((int) x, 0, 0), false, layers, y * 8 <= layers, FACE);
    }

    /** What the view loses to gas at x: the nearest outer face that looks at the eye, and the tint over it. */
    private static double covered(final GasView view, final double x, final Vec3 look) {
        final boolean face = look.x > 0 ? x < 0 : x >= 3;
        return 1 - (1 - view.strength()) * (face ? 1 - FACE : 1);
    }

    private static double greatestJump(final double from, final double to, final Vec3 look) {
        final GasView view = new GasView();
        final double way = Math.signum(to - from);
        double jump = 0;
        double last = Double.NaN;
        for (double x = from; (to - x) * way > 0; x += STEP * way) {
            view.step(at(x, 0.5, 8), new Vec3(x, 0.5, 0.5), look, FRAME);
            final double now = covered(view, x, look);
            jump = Double.isNaN(last) ? 0 : Math.max(jump, Math.abs(now - last));
            last = now;
        }
        return jump;
    }

    /** Easing alone changes the cover by at most a tenth of a face in one frame of a sixtieth. */
    @Test
    void walkingThroughAFullCloudNeverJumps() {
        final double most = FACE * GasView.eased(FRAME) + 1e-6;
        assertTrue(greatestJump(-1, 1.5, EAST) <= most, "in, looking ahead");
        assertTrue(greatestJump(1.5, 5, EAST) <= most, "out, looking ahead");
        assertTrue(greatestJump(-1, 1.5, WEST) <= most, "in, backwards");
        assertTrue(greatestJump(1.5, -1, EAST) <= most, "out, backwards");
    }

    @Test
    void moreLayersTintMore() {
        double last = 0;
        for (int layers = 1; layers <= 8; layers++) {
            final GasView view = new GasView();
            view.step(at(1, 0.01, layers), new Vec3(1, 0.01, 0.5), EAST, FRAME);
            assertTrue(view.strength() > last, layers + " layers");
            last = view.strength();
        }
        assertEquals(FACE, last, 1e-9, "a full cell tints as much as one of its faces covers");
    }

    @Test
    void aThinCloudTintsTheEyeAboveItsLayersToo() {
        final GasView view = new GasView();
        view.step(at(1, 0.9, 1), new Vec3(1, 0.9, 0.5), EAST, FRAME);
        assertTrue(view.strength() > 0.1);
    }

    @Test
    void aLeapArrivesAtOnce() {
        final GasView view = new GasView();
        view.step(null, new Vec3(-50, 0.5, 0.5), EAST, FRAME);
        view.step(at(1, 0.5, 8), new Vec3(1, 0.5, 0.5), EAST, FRAME);
        assertEquals(FACE, view.strength(), 1e-9);
        view.step(null, new Vec3(-50, 0.5, 0.5), EAST, FRAME);
        assertEquals(0, view.strength(), 1e-9);
    }

    /** Gas can come and go around an eye that stands still. */
    @Test
    void gasThatArrivesComesSlowly() {
        final GasView view = new GasView();
        final Vec3 still = new Vec3(1, 0.5, 0.5);
        view.step(null, still, EAST, FRAME);
        view.step(at(1, 0.5, 8), still, EAST, FRAME);
        assertTrue(view.strength() > 0 && view.strength() <= FACE * GasView.eased(FRAME) + 1e-9);
        for (int i = 0; i < 120; i++) {
            view.step(at(1, 0.5, 8), still, EAST, FRAME);
        }
        assertEquals(FACE, view.strength(), 1e-3);
    }

    @Test
    void anotherWorldStartsClear() {
        final GasView view = new GasView();
        view.step(at(1, 0.5, 8), new Vec3(1, 0.5, 0.5), EAST, FRAME);
        view.reset();
        assertEquals(0, view.strength(), 0);
    }
}
