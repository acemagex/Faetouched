package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.BlockFace;
import dev.acemagex.heddle.api.client.FaceOutline;
import dev.acemagex.heddle.api.client.OutlineWidth;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** 0.15.0 (B-185): a face-set outline's edges, each once, flat joins left out unless asked for. */
class FaceEdgesTest {

    /** Every face of the given blocks that no other of them covers: the blob's outer shell. */
    private static Set<BlockFace> shell(final BlockPos... blocks) {
        final Set<BlockPos> in = Set.of(blocks);
        final Set<BlockFace> out = new LinkedHashSet<>();
        for (final BlockPos p : blocks) for (final Direction d : Direction.values()) if (!in.contains(p.relative(d))) out.add(new BlockFace(p, d));
        return out;
    }

    private static void eachOnce(final List<FaceEdges.Edge> edges) {
        final Set<String> seen = new HashSet<>();
        for (final FaceEdges.Edge e : edges) assertTrue(seen.add(e.x() + "," + e.y() + "," + e.z() + "/" + e.axis()), "drawn twice: " + e);
    }

    @Test
    void oneFaceIsItsFourSides() {
        final List<FaceEdges.Edge> e = FaceEdges.edges(Set.of(new BlockFace(new BlockPos(3, 4, 5), Direction.UP)), false);
        assertEquals(4, e.size());
        for (final FaceEdges.Edge x : e) {
            assertEquals(5, x.y(), "the top face lies at y 5");
            assertEquals(FaceEdges.LIFT, x.ly(), 0F, "lifted up, off the face");
            assertEquals(0F, x.lx(), 0F);
        }
    }

    @Test
    void oneBlockIsItsTwelveEdgesInBothModes() {
        final Set<BlockFace> cube = shell(BlockPos.ZERO);
        assertEquals(6, cube.size());
        assertEquals(12, FaceEdges.edges(cube, false).size(), "every edge of a cube is a turn");
        assertEquals(12, FaceEdges.edges(cube, true).size());
        eachOnce(FaceEdges.edges(cube, true));
    }

    @Test
    void twoBlocksLeaveOutTheirFlatJoinsUnlessAsked() {
        final Set<BlockFace> pair = shell(BlockPos.ZERO, new BlockPos(1, 0, 0));
        assertEquals(10, pair.size());
        // a 2 x 1 x 1 box: 4 long edges of two segments each and 8 short ones
        final List<FaceEdges.Edge> turns = FaceEdges.edges(pair, false);
        assertEquals(16, turns.size());
        eachOnce(turns);
        // with the joins: the 4 segments across the top, bottom and two sides where the blocks meet
        final List<FaceEdges.Edge> grid = FaceEdges.edges(pair, true);
        assertEquals(20, grid.size());
        eachOnce(grid);
        assertTrue(grid.stream().filter(x -> x.x() == 1 && x.axis() != 0).count() == 4, "the four joins lie on the plane x 1");
        assertTrue(turns.stream().noneMatch(x -> x.x() == 1 && x.axis() != 0), "and none of them without");
    }

    @Test
    void aSurfaceOpenOnlyInPartShowsItsBorder() {
        // a 3 x 3 floor of which only the top faces are open (the rest against rock): its border, 12 segments, no inner joins
        final Set<BlockFace> top = new LinkedHashSet<>();
        for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) top.add(new BlockFace(new BlockPos(x, 0, z), Direction.UP));
        assertEquals(12, FaceEdges.edges(top, false).size());
        assertEquals(12 + 12, FaceEdges.edges(top, true).size(), "the grid adds the 12 inner joins");
    }

    @Test
    void anInnerCornerIsDrawnAndLiftedOutOfBothFaces() {
        // an L: the top of (0,0,0) meets the west face of (1,1,0) along the segment x 1, y 1, z 0..1
        final Set<BlockFace> l = Set.of(new BlockFace(BlockPos.ZERO, Direction.UP), new BlockFace(new BlockPos(1, 1, 0), Direction.WEST));
        final FaceEdges.Edge corner = FaceEdges.edges(l, false).stream().filter(x -> x.x() == 1 && x.y() == 1 && x.axis() == 2).findFirst().orElseThrow();
        assertEquals(FaceEdges.LIFT, corner.ly(), 0F);
        assertEquals(-FaceEdges.LIFT, corner.lx(), 0F);
        assertEquals(7, FaceEdges.edges(l, false).size(), "two faces' 8 sides, the one shared drawn once");
    }

    @Test
    void theOutlinesFacesAreCappedAndCopied() {
        final Set<BlockFace> many = new HashSet<>();
        for (int i = 0; i <= FaceOutline.MAX_FACES; i++) many.add(new BlockFace(new BlockPos(i, 0, 0), Direction.UP));
        assertThrows(IllegalArgumentException.class, () -> new FaceOutline(many, 0xFFFFFFFF, OutlineWidth.THIN, true, false));
        final Set<BlockFace> mine = new HashSet<>(Set.of(new BlockFace(BlockPos.ZERO, Direction.UP)));
        final FaceOutline o = new FaceOutline(mine, 0xFFFFFFFF, OutlineWidth.THIN, true, false);
        mine.add(new BlockFace(BlockPos.ZERO, Direction.DOWN));
        assertEquals(1, o.faces().size(), "the outline keeps its own copy");
        assertEquals(new BlockFace(new BlockPos(0, 0, 0), Direction.UP), new BlockFace(BlockPos.ZERO, Direction.UP), "equal by content");
        assertEquals(2, o.withFaces(mine).faces().size());
        assertTrue(o.withFaces(mine).through() && !o.withFaces(mine).flatJoins(), "the rest kept");
    }

    @Test
    void theFrontmostEdgesAreTheDefaultAndEveryFormIsKept() {
        // 0.17.0 (B-196): "It should only be for frontmost faces I think"; 0.15.0's look kept as a value
        final Set<BlockFace> one = Set.of(new BlockFace(BlockPos.ZERO, Direction.UP));
        final FaceOutline old = new FaceOutline(one, 0xFFFFFFFF, OutlineWidth.THIN, true, false);
        assertEquals(FaceOutline.Edges.NEAR, old.edges(), "0.15.0's constructor draws the frontmost since 0.17.0");
        assertEquals(FaceOutline.Edges.ALL, old.withEdges(FaceOutline.Edges.ALL).edges());
        assertEquals(FaceOutline.Edges.ALL, old.withEdges(FaceOutline.Edges.ALL).withFaces(one).edges(), "a new set keeps the edges asked for");
        assertThrows(NullPointerException.class, () -> new FaceOutline(one, 0, OutlineWidth.THIN, true, false, null));
    }

    @Test
    void aFacingEdgeBordersAFaceTurnedToTheCamera() {
        final List<FaceEdges.Edge> cube = FaceEdges.edges(shell(BlockPos.ZERO), false);
        // from far above a corner (+x, +y, +z): the top, east and south faces are turned to the camera, and their 9 edges
        final long fromCorner = cube.stream().filter(e -> FaceEdges.facing(e, 5, 5, 5)).count();
        assertEquals(9, fromCorner, "the three faces turned to the camera have nine edges among them");
        // straight above the top's middle: only the top is turned to it, so its 4 edges
        assertEquals(4, cube.stream().filter(e -> FaceEdges.facing(e, 0.5, 5, 0.5)).count());
        // the control: a camera inside the block sees no face turned to it
        assertEquals(0, cube.stream().filter(e -> FaceEdges.facing(e, 0.5, 0.5, 0.5)).count());
    }

    @Test
    void nearSeenThroughGoesToItsOwnPassAndOtherwiseDrawsTheFacingEdges() {
        assertEquals(OutlineService.Drawn.NEAR_PASS, OutlineService.drawn(FaceOutline.Edges.NEAR, OutlineService.Depth.THROUGH, false));
        assertEquals(OutlineService.Drawn.FACING, OutlineService.drawn(FaceOutline.Edges.NEAR, OutlineService.Depth.TESTED, false),
                "depth tested: the world (the vein's own blocks) hides the rest");
        assertEquals(OutlineService.Drawn.FACING, OutlineService.drawn(FaceOutline.Edges.NEAR, OutlineService.Depth.THROUGH, true),
                "the near pass failed: its facing edges");
        assertEquals(OutlineService.Drawn.FACING, OutlineService.drawn(FaceOutline.Edges.FACING, OutlineService.Depth.THROUGH, false));
        assertEquals(OutlineService.Drawn.ALL, OutlineService.drawn(FaceOutline.Edges.ALL, OutlineService.Depth.THROUGH, false));
        assertEquals(OutlineService.Drawn.ALL, OutlineService.drawn(FaceOutline.Edges.ALL, OutlineService.Depth.TESTED, false));
    }

    @Test
    void whatHidesAnOutlinesLinesInThePicture() {
        // 0.18.2 (B-207): every face outline is drawn in the picture
        assertEquals(FaceNearPass.Hide.OWN_FACES, OutlineService.hide(OutlineService.Drawn.NEAR_PASS, OutlineService.Depth.THROUGH));
        assertEquals(FaceNearPass.Hide.NOTHING, OutlineService.hide(OutlineService.Drawn.FACING, OutlineService.Depth.THROUGH));
        assertEquals(FaceNearPass.Hide.NOTHING, OutlineService.hide(OutlineService.Drawn.ALL, OutlineService.Depth.THROUGH));
        assertEquals(FaceNearPass.Hide.WORLD, OutlineService.hide(OutlineService.Drawn.FACING, OutlineService.Depth.TESTED));
        assertEquals(FaceNearPass.Hide.WORLD, OutlineService.hide(OutlineService.Drawn.ALL, OutlineService.Depth.TESTED));
    }

    @Test
    void aFacesFourCornersLieOnItsSquare() {
        final float[][] up = FaceNearPass.corners(new BlockFace(new BlockPos(2, 3, 4), Direction.UP), new net.minecraft.world.phys.Vec3(2, 3, 4));
        for (final float[] c : up) assertEquals(1F, c[1], 0F, "the top face lies at y 4, one above the camera's y 3");
        final float[][] west = FaceNearPass.corners(new BlockFace(new BlockPos(2, 3, 4), Direction.WEST), new net.minecraft.world.phys.Vec3(0, 0, 0));
        for (final float[] c : west) assertEquals(2F, c[0], 0F, "the west face lies at x 2");
    }
}
