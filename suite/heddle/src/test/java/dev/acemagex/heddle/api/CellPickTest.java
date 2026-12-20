package dev.acemagex.heddle.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/**
 * 0.13.0: the cell pick shape's ray, its forms, the server's replay of chips with every reason it refuses (api-sketch-0.13.md,
 * sections 7.1 and 7.3), and the JOML pin (section 11).
 */
class CellPickTest {

    /** A body 16 cells a block, one block: model units are blocks, one cell 1/16. */
    private static PickShape.Cells shape(final CellGrid g) {
        return new PickShape.Cells(g.snapshot());
    }

    @Test
    void aRayHitsTheFirstSolidCellAndNamesTheFaceItEnteredBy() {
        final CellGrid g = CellGrid.full(16, 16, 16, 16);
        // from the front (-z side), level with cell row 8, column 3
        final ShapeHit h = shape(g).clip(new Vec3(3.5 / 16, 8.5 / 16, -1), new Vec3(3.5 / 16, 8.5 / 16, 2)).orElseThrow();
        assertEquals(g.index(3, 8, 0), h.part());
        assertEquals(Direction.NORTH, h.face(), "entered by its -z face");
        assertEquals(0, h.point().z, 1e-9);
        // carve that cell out: the next one in is hit, by the same face
        g.remove(IntList.of(g.index(3, 8, 0)));
        final ShapeHit h2 = shape(g).clip(new Vec3(3.5 / 16, 8.5 / 16, -1), new Vec3(3.5 / 16, 8.5 / 16, 2)).orElseThrow();
        assertEquals(g.index(3, 8, 1), h2.part());
        assertEquals(1.0 / 16, h2.point().z, 1e-9);
        // from above, the top face
        final ShapeHit top = shape(g).clip(new Vec3(0.5, 2, 0.5), new Vec3(0.5, -1, 0.5)).orElseThrow();
        assertEquals(Direction.UP, top.face());
        assertEquals(15, g.y(top.part()));
    }

    @Test
    void aRayStartingInsideTheGridHitsTheCellItStartsInAndNamesTheFaceBehindItsHeading() {
        // a review of a0034e58, finding 6: the walk's start inside the box
        final CellGrid g = CellGrid.full(16, 16, 16, 16);
        final ShapeHit h = shape(g).clip(new Vec3(4.5 / 16, 8.5 / 16, 6.5 / 16), new Vec3(4.5 / 16, 8.5 / 16, 2)).orElseThrow();
        assertEquals(g.index(4, 8, 6), h.part(), "the cell it starts in");
        assertEquals(Direction.NORTH, h.face(), "heading +z: as a box's clip, the face behind the heading");
        assertEquals(0, h.fraction(), 1e-9);
        // starting inside an empty pocket, it walks to the first solid cell
        g.remove(IntList.of(g.index(4, 8, 6), g.index(4, 8, 7)));
        final ShapeHit h2 = shape(g).clip(new Vec3(4.5 / 16, 8.5 / 16, 6.5 / 16), new Vec3(4.5 / 16, 8.5 / 16, 2)).orElseThrow();
        assertEquals(g.index(4, 8, 8), h2.part());
        assertEquals(Direction.NORTH, h2.face(), "entered by its -z face");
    }

    @Test
    void aRayThatMissesOrStopsShortHitsNothing() {
        final CellGrid g = CellGrid.full(16, 16, 16, 16);
        assertTrue(shape(g).clip(new Vec3(-1, 2, -1), new Vec3(2, 2, 2)).isEmpty(), "passes above");
        assertTrue(shape(g).clip(new Vec3(0.5, 0.5, -2), new Vec3(0.5, 0.5, -1)).isEmpty(), "ends before the grid");
        assertTrue(shape(CellGrid.empty(16, 16, 16, 16)).clip(new Vec3(0.5, 0.5, -1), new Vec3(0.5, 0.5, 2)).isEmpty(), "an empty grid");
        assertTrue(shape(g).outline().isEmpty(), "no hover box: a body draws its chip's outline instead");
    }

    @Test
    void aCellsShapeRoundTrips() {
        final CellGrid g = CellGrid.full(16, 4, 4, 4);
        g.remove(IntList.of(1, 2));
        final PickShape s = shape(g);
        assertEquals(s, PickShape.CODEC.parse(JsonOps.INSTANCE, PickShape.CODEC.encodeStart(JsonOps.INSTANCE, s).getOrThrow()).getOrThrow());
        final ByteBuf b = Unpooled.buffer();
        PickShape.STREAM_CODEC.encode(b, s);
        assertEquals(2, b.getByte(0), "type byte 2");
        assertEquals(s, PickShape.STREAM_CODEC.decode(b));
        assertEquals("cells", s.type());
    }

    // ---------------------------------------------------------------- the replay

    /** A grid at the world's origin, one block, cells 1/16. */
    private static final CellWorld AT_ORIGIN = new CellWorld() {
        @Override
        public Vec3 toWorld(final Vec3 cellPoint) {
            return cellPoint.scale(1.0 / 16);
        }

        @Override
        public double slack() {
            return 0;
        }
    };

    private static final Vec3 EYE = new Vec3(0.5, 0.5, -2);

    private static PickSample at(final int hit, final List<CellChip> chips) {
        return new PickSample(Optional.of(new Anchor.Face(net.minecraft.core.BlockPos.ZERO, Direction.NORTH, 0.5F, 0.5F)), Direction.NORTH, hit, 100, chips);
    }

    /** One cell per chip. */
    private static IntList one(final CellChip c) {
        return IntList.of(c.cell());
    }

    @Test
    void eachChipIsReplayedInOrderAsOneChange() {
        final CellGrid g = CellGrid.full(16, 16, 16, 16);
        final int a = g.index(8, 8, 0);
        final int behind = g.index(8, 8, 1);
        final CellReplay.Replayed r = CellReplay.replay(g, at(a, List.of(new CellChip(a, Direction.NORTH, 0), new CellChip(behind, Direction.NORTH, 0))),
                AT_ORIGIN, EYE, 4.5, CellReplay.ReplayLimits.NONE, new CellReplay.StrokeTally(), CellPickTest::one);
        assertTrue(r.refused().isEmpty(), "the second chip's face opened when the first went: " + r.refused());
        assertEquals(IntList.of(a, behind), r.changes().removed());
        assertEquals(1, g.version(), "one version step");
    }

    @Test
    void everyForgedChipIsRefusedWithItsReason() {
        final CellGrid g = CellGrid.full(16, 16, 16, 16);
        final int front = g.index(8, 8, 0);
        final int buried = g.index(8, 8, 5);
        g.remove(IntList.of(g.index(1, 1, 0)));
        final CellReplay.StrokeTally tally = new CellReplay.StrokeTally();
        final List<CellChip> forged = List.of(
                new CellChip(9_999, Direction.NORTH, 0),                // outside a 4,096-cell grid
                new CellChip(g.index(1, 1, 0), Direction.NORTH, 0),     // already empty
                new CellChip(buried, Direction.NORTH, 0),               // its face is covered
                new CellChip(front, Direction.SOUTH, 0));               // the face toward the inside: covered too
        final CellReplay.Replayed r = CellReplay.replay(g, at(front, forged), AT_ORIGIN, EYE, 4.5, CellReplay.ReplayLimits.NONE, tally, CellPickTest::one);
        assertEquals(List.of(CellReplay.Reason.OUTSIDE, CellReplay.Reason.EMPTY, CellReplay.Reason.FACE_COVERED, CellReplay.Reason.FACE_COVERED),
                r.refused().stream().map(CellReplay.Refusal::reason).toList());
        assertTrue(r.changes().isEmpty());
        assertEquals(1, g.version(), "nothing changed");
        // out of reach: the eye 10 blocks away
        final CellReplay.Replayed far = CellReplay.replay(g, at(front, List.of(new CellChip(front, Direction.NORTH, 0))), AT_ORIGIN,
                new Vec3(0.5, 0.5, -10), 4.5, CellReplay.ReplayLimits.NONE, tally, CellPickTest::one);
        assertEquals(CellReplay.Reason.OUT_OF_REACH, far.refused().get(0).reason());
        // the control: the same chip from close by is kept
        assertTrue(CellReplay.replay(g, at(front, List.of(new CellChip(front, Direction.NORTH, 0))), AT_ORIGIN, EYE, 4.5,
                CellReplay.ReplayLimits.NONE, tally, CellPickTest::one).refused().isEmpty());
    }

    @Test
    void theModsBoundsRefuseChipsFarFromTheirHitAndPastTheRate() {
        final CellGrid g = CellGrid.full(16, 16, 16, 16);
        final int hit = g.index(2, 2, 0);
        final int near = g.index(4, 2, 0);
        final int far = g.index(12, 12, 0);
        final CellReplay.ReplayLimits bounds = new CellReplay.ReplayLimits(4, 3);
        final CellReplay.StrokeTally tally = new CellReplay.StrokeTally();
        final CellReplay.Replayed r = CellReplay.replay(g, at(hit, List.of(new CellChip(near, Direction.NORTH, 0), new CellChip(far, Direction.NORTH, 0))),
                AT_ORIGIN, EYE, 4.5, bounds, tally, CellPickTest::one);
        assertEquals(1, r.changes().removed().size());
        assertEquals(CellReplay.Reason.FAR_FROM_HIT, r.refused().get(0).reason());
        // the rate: 3 a second with a second's worth at the start; 100 ms in, the fourth chip in all is one too many
        final List<CellChip> more = new ArrayList<>();
        for (int x = 0; x < 4; x++) more.add(new CellChip(g.index(x, 3, 0), Direction.NORTH, 0));
        final CellReplay.Replayed r2 = CellReplay.replay(g, at(g.index(1, 3, 0), more), AT_ORIGIN, EYE, 4.5, bounds, tally, CellPickTest::one);
        assertEquals(2, r2.changes().removed().size(), "1 kept before, 2 more make 3");
        assertEquals(List.of(CellReplay.Reason.RATE, CellReplay.Reason.RATE), r2.refused().stream().map(CellReplay.Refusal::reason).toList());
        assertEquals(3, tally.kept());
    }

    @Test
    void aReplayPastTheChangeCapStopsWithLimitAndNeverThrows() {
        final CellGrid g = CellGrid.full(32, 32, 64, 32);   // 65,536 cells
        // each chip takes a whole 32 x 32 layer of 1,024 cells: the 17th would pass 16,384
        final List<CellChip> layers = new ArrayList<>();
        for (int y = 63; y >= 46; y--) layers.add(new CellChip(g.index(0, y, 0), Direction.UP, y));
        final CellWorld big = new CellWorld() {
            @Override
            public Vec3 toWorld(final Vec3 p) {
                return Vec3.ZERO;
            }

            @Override
            public double slack() {
                return 0;
            }
        };
        final CellReplay.Replayed r = CellReplay.replay(g, at(0, layers), big, Vec3.ZERO, 4.5, CellReplay.ReplayLimits.NONE, new CellReplay.StrokeTally(), c -> {
            final IntArrayList layer = new IntArrayList();
            for (int z = 0; z < 32; z++) for (int x = 0; x < 32; x++) layer.add(g.index(x, c.tag(), z));
            return layer;
        });
        assertEquals(16 * 1_024, r.changes().removed().size());
        assertEquals(2, r.refused().size());
        assertTrue(r.refused().stream().allMatch(x -> x.reason() == CellReplay.Reason.LIMIT));
    }

    // ---------------------------------------------------------------- the JOML pin

    @Test
    void aQuarterTurnAboutXTakesUpToSouth() {
        // JOML 1.10.5's Quaterniond.rotationX is wrong (it builds sin, 0, cos, 0); Heddle turns about x with rotationAxis or rotateX
        final Vector3d up = new Quaterniond().rotationAxis(Math.PI / 2, 1, 0, 0).transform(new Vector3d(0, 1, 0));
        assertEquals(0, up.x, 1e-9);
        assertEquals(0, up.y, 1e-9);
        assertEquals(1, up.z, 1e-9);
        final Vector3d again = new Quaterniond().rotateX(Math.PI / 2).transform(new Vector3d(0, 1, 0));
        assertEquals(1, again.z, 1e-9);
    }
}
