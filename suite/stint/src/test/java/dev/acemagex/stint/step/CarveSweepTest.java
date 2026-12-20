package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellReplay;
import dev.acemagex.heddle.api.CellWorld;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.stint.test.CarveSweep;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * Stint 0.7.2 (B-190): a held drag at a real pace keeps every chip it shows. The author's report on 0.7.1: "About a half
 * second after drag carving, the cells that were drag carved come back, but not for all cells, and not in a predictable
 * way." Each sweep runs the client's frames ({@link CarveSweep}) against Heddle's own replay on a grid of the server's.
 */
class CarveSweepTest {

    private static final CellWorld WHERE = new CellWorld() {
        @Override public Vec3 toWorld(final Vec3 p) { return p.scale(1 / 16.0); }
        @Override public double slack() { return 0; }
    };
    private static final Vec3 EYE = new Vec3(0.5, 0.55, -1.8);
    private static final Vec3 FROM = new Vec3(0.05, 0.55, 0.0);
    private static final Vec3 TO = new Vec3(0.95, 0.45, 0.0);

    private static CarveSweep.Result sweep(final int fps, final double seconds, final int size, final CarveSweep.Order order, final boolean guarded) {
        final CellGrid server = CellGrid.full(16, 16, 16, 16);
        final CellReplay.StrokeTally tally = new CellReplay.StrokeTally();
        return CarveSweep.run(server.copy(), EYE, FROM, TO, fps, seconds, size, order, guarded, CarveStep.LIMITS, BlockPos.ZERO,
                (PickSample s) -> CellReplay.replay(server, s, WHERE, EYE, 4.5, CarveStep.LIMITS, tally, c -> Carving.cells(server, c)).refused().size(),
                () -> server);
    }

    @Test
    void zeroSevenOnesOrderLosesChipsTheClientShowed() {
        // control: the drag rule alone, each chip reported with the hover of the frame before, as 0.7.1 sent them
        final CarveSweep.Result r = sweep(144, 1.0, 2, CarveSweep.Order.HOVER_BEFORE, false);
        assertTrue(r.refused() > 0, "0.7.1's order should lose chips here: " + r);
        assertFalse(r.agrees(), "and the cells drawn should part from the server's: " + r);
    }

    @Test
    void theRowsSweepLosesChipsWithoutTheGuard() {
        // the console row carve-drag's own sweep (the stand-in's eye 2.2 blocks south of the workpiece, down the south face):
        // with no guard it loses chips, with it none; then the row's flick, which loses them under any drag rule, so the row's
        // fault (the hover check dropped) bites
        rowSweep(new Vec3(0.135, 0.9, 1.0), new Vec3(0.19, 0.1, 1.0), 144, 1.0, 8);
        rowSweep(new Vec3(0.3, 0.1, 1.0), new Vec3(0.3, 0.9, 1.0), 60, CarveSweep.FLICK, 1);
    }

    private static void rowSweep(final Vec3 from, final Vec3 to, final int fps, final double seconds, final int least) {
        final CellGrid server = CellGrid.full(16, 16, 16, 16);
        final CellGrid server2 = server.copy();
        final Vec3 eye = new Vec3(0.5, 1.62, 2.7);
        final CellReplay.StrokeTally t1 = new CellReplay.StrokeTally();
        final CellReplay.StrokeTally t2 = new CellReplay.StrokeTally();
        final CarveSweep.Result bare = CarveSweep.run(server.copy(), eye, from, to, fps, seconds, 2, CarveSweep.Order.HOVER_BEFORE, false, CarveStep.LIMITS, BlockPos.ZERO,
                (PickSample s) -> CellReplay.replay(server, s, WHERE, eye, 4.5, CarveStep.LIMITS, t1, c -> Carving.cells(server, c)).refused().size(), () -> server);
        final CarveSweep.Result guarded = CarveSweep.run(server2.copy(), eye, from, to, fps, seconds, 2, CarveSweep.Order.HOVER_BEFORE, true, CarveStep.LIMITS, BlockPos.ZERO,
                (PickSample s) -> CellReplay.replay(server2, s, WHERE, eye, 4.5, CarveStep.LIMITS, t2, c -> Carving.cells(server2, c)).refused().size(), () -> server2);
        assertTrue(bare.refused() > 0, "unguarded: " + bare);
        assertEquals(0, guarded.refused(), "guarded: " + guarded);
        assertTrue(guarded.agrees() && guarded.chips() >= least, "guarded: " + guarded);
        System.out.println("ROW-SWEEP bare " + bare + " guarded " + guarded);
    }

    @Test
    void everyChipShownIsKept() {
        for (final CarveSweep.Order order : CarveSweep.Order.values()) {
            for (final int fps : new int[] {30, 60, 144, 240}) {
                for (final double secs : new double[] {1.0, 0.5, 0.25}) {
                    for (final int size : new int[] {1, 2, 3}) {
                        final CarveSweep.Result r = sweep(fps, secs, size, order, true);
                        final String at = order + " " + fps + " fps, " + secs + " s, size " + size + ": " + r;
                        assertEquals(0, r.refused(), at);
                        assertTrue(r.agrees(), at);
                        assertTrue(r.chips() > 0, at);
                    }
                }
            }
        }
    }

    @Test
    void onThisFramesHoverNoChipIsHeldBack() {
        // 0.7.2's order: the hover is the aim, so the guard takes every chip the drag rule takes
        for (final int fps : new int[] {30, 60, 144}) {
            final CarveSweep.Result raw = sweep(fps, 0.5, 2, CarveSweep.Order.HOVER_NOW, false);
            final CarveSweep.Result guarded = sweep(fps, 0.5, 2, CarveSweep.Order.HOVER_NOW, true);
            assertEquals(raw.chips(), guarded.chips(), fps + " fps");
        }
    }

    /**
     * B-204: the look held still while the player walks past the face, a cell at a time, two thirds of a block;
     * {@code slant}: degrees the look leans, ahead of the walk (over 0) or back against it.
     * The cells gone, by how deep they lie behind the face: the first number is the face's own layer.
     */
    private static int[] walked(final int fps, final double perTick, final double slant, final boolean aheadAfter) {
        final CellGrid server = CellGrid.full(16, 16, 16, 16);
        final CellReplay.StrokeTally tally = new CellReplay.StrokeTally();
        final Vec3 eye = new Vec3(0.17 - 1.8 * Math.tan(Math.toRadians(slant)), 0.55, -1.8);
        final CarveSweep.Result r = CarveSweep.run(server.copy(), eye, new Vec3(0.17, 0.55, 0), new Vec3(0.17, 0.55, 0), fps, 0.66 / (perTick * 20), 1,
                CarveSweep.Order.HOVER_NOW, true, CarveStep.LIMITS, BlockPos.ZERO,
                (PickSample s) -> CellReplay.replay(server, s, WHERE, EYE, 4.5, CarveStep.LIMITS, tally, c -> Carving.cells(server, c)).refused().size(),
                () -> server, new CarveSweep.Walk(new Vec3(perTick, 0, 0), aheadAfter));
        assertEquals(0, r.refused(), fps + " fps, " + perTick + " a tick, " + slant + " degrees: " + r);
        final int[] gone = new int[16];
        for (int c = 0; c < server.size(); c++) if (!server.solid(c)) gone[server.z(c)]++;
        return gone;
    }

    @Test
    void aWalkingPlayersDragTakesOneLayerHoweverTheLookLeans() {
        // from cell x 2 (0.17 of a block) to cell x 13 (0.83): twelve cells of the face, each once, and none behind them
        final int[] one = new int[16];
        one[0] = 12;
        for (final double slant : new double[] {0, 1, -1, 3, -3, 5, -5, 10, -10, 20, -20, 35, -35}) {
            for (final int fps : new int[] {60, 144, 240}) {
                // sneaking and half of it, so no frame steps over a cell: 0.065 blocks a tick is 0.35 cells a frame at 60
                for (final double perTick : new double[] {0.065, 0.03}) assertArrayEquals(one, walked(fps, perTick, slant, false), fps + " fps, " + perTick + " a tick, " + slant + " degrees");
            }
            // walking (0.216 a tick), where a frame is under a cell
            assertArrayEquals(one, walked(144, 0.216, slant, false), "walking at 144 fps, " + slant + " degrees");
            assertArrayEquals(one, walked(240, 0.216, slant, false), "walking at 240 fps, " + slant + " degrees");
        }
    }

    @Test
    void readingTheAimAtTheTicksEndDigsDeeper() {
        // control: 0.12.1's client, which remembered what the ray would meet at the end of the tick
        final int[] gone = walked(144, 0.216, 0, true);
        int behind = 0;
        for (int z = 1; z < 16; z++) behind += gone[z];
        assertTrue(behind > 0, "the old reading should chip behind the face: " + java.util.Arrays.toString(gone));
        System.out.println("WALK-SWEEP 0.12.1's reading, cells gone by depth: " + java.util.Arrays.toString(gone));
    }

    @Test
    void theRateIsTheServers() {
        final CarveFrames f = new CarveFrames();
        final CarveDrag.Pair a = new CarveDrag.Pair(1, Direction.NORTH);
        assertTrue(f.press(a, a, new CellReplay.ReplayLimits(4, 2), CellGrid.full(16, 16, 16, 16), 0));
        f.chipped(null);
        f.chipped(null);
        // two a second with a second's worth at the start: two taken at 0 ms, a third waits until 500 ms
        final CarveDrag.Pair b = new CarveDrag.Pair(2, Direction.NORTH);
        assertFalse(f.frame(b, b, true, false, 400));
        assertTrue(f.frame(b, b, true, false, 500));
        // a hover on another cell than the aim takes nothing
        final CarveDrag.Pair c = new CarveDrag.Pair(3, Direction.NORTH);
        assertFalse(f.frame(c, b, true, false, 2_000));
    }
}
