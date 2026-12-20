package net.faetouched.fixes.fix.unium;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TreeShapeTest {

    private static final int UP = 1;
    private static final int NORTH = 2;
    private static final int WEST = 4;
    private static final int EAST = 5;
    private static final int FORK = TreeShape.FORK;
    private static final int RETURN = TreeShape.RETURN;

    private static byte[] code(int... ops) {
        final byte[] b = new byte[ops.length];
        for (int i = 0; i < ops.length; i++) {
            b[i] = (byte) ops[i];
        }
        return b;
    }

    @Test
    void aStraightTrunkHasOneTwigAtTheTop() {
        final TreeShape.Traced t = TreeShape.trace(code(UP, UP, UP, UP, UP), NORTH);
        assertArrayEquals(new int[]{0, 1, 0, 0, 2, 0, 0, 3, 0, 0, 4, 0, 0, 5, 0}, t.cells());
        assertArrayEquals(new boolean[]{false, false, false, false, true}, t.twig());
    }

    @Test
    void aForkEndsInTwoTwigs() {
        final TreeShape.Traced t = TreeShape.trace(code(UP, UP, FORK, WEST, RETURN, EAST), NORTH);
        assertArrayEquals(new int[]{0, 1, 0, 0, 2, 0, -1, 2, 0, 1, 2, 0}, t.cells());
        assertArrayEquals(new boolean[]{false, false, true, true}, t.twig());
    }

    @Test
    void theFourFacingsTurnAStepFourWays() {
        final Set<String> seen = new HashSet<>();
        for (int facing = 2; facing <= 5; facing++) {
            final int[] c = TreeShape.trace(code(UP, NORTH), facing).cells();
            assertEquals(1, c[4], "the step up is never turned");
            assertEquals(1, Math.abs(c[3]) + Math.abs(c[5]), "a horizontal step stays one block");
            seen.add(c[3] + "," + c[5]);
        }
        assertEquals(4, seen.size());
        // North is Dynamic Trees' identity facing; down and up behave as north.
        assertArrayEquals(TreeShape.trace(code(UP, NORTH), 2).cells(), TreeShape.trace(code(UP, NORTH), 0).cells());
        assertArrayEquals(new int[]{0, 1, 0, 0, 1, -1}, TreeShape.trace(code(UP, NORTH), 2).cells());
    }

    @Test
    void facingsFollowDynamicTreesTable() {
        // Dynamic Trees reads with the unfacing map, which swaps west and east in the facing: facing west turns a
        // north step by the east row (N->W), facing east by the west row (N->E), facing south reverses it.
        assertArrayEquals(new int[]{0, 1, 0, 0, 1, 1}, TreeShape.trace(code(UP, NORTH), 3).cells());
        assertArrayEquals(new int[]{0, 1, 0, -1, 1, 0}, TreeShape.trace(code(UP, NORTH), 4).cells());
        assertArrayEquals(new int[]{0, 1, 0, 1, 1, 0}, TreeShape.trace(code(UP, NORTH), 5).cells());
    }

    @Test
    void leavesGoRoundTwigsButNeverOnBranches() {
        final int[] cluster = {0, 0, 0, 0, 1, 0, 1, 0, 0};
        final TreeShape s = TreeShape.of(code(UP, UP, UP), NORTH, 2, cluster, 3, 3, 32, false);
        assertArrayEquals(new int[]{0, 1, 0, 0, 2, 0, 0, 3, 0}, s.branches);
        // Leaves stamped on the twig (0, 3, 0) only: (1, 3, 0) and (0, 4, 0); (0, 3, 0) is a branch.
        final Set<String> leaves = new HashSet<>();
        for (int i = 0; i < s.leaves.length; i += 3) {
            leaves.add(s.leaves[i] + "," + s.leaves[i + 1] + "," + s.leaves[i + 2]);
        }
        assertEquals(Set.of("1,3,0", "0,4,0"), leaves);
        assertEquals(4, s.top);
        assertEquals(1, s.reach);
    }

    @Test
    void theLeafMapClipsLeavesAsDynamicTreesDoes() {
        // radius 1 and a 3-wide cluster: a 5-wide map, x from -2 to 2; height 4: y from 1 to 4.
        final int[] cluster = {2, 0, 0, 3, 0, 0, 0, 1, 0, 0, 2, 0};
        final TreeShape s = TreeShape.of(code(UP, UP, UP), NORTH, 1, cluster, 3, 3, 4, false);
        final Set<String> leaves = new HashSet<>();
        for (int i = 0; i < s.leaves.length; i += 3) {
            leaves.add(s.leaves[i] + "," + s.leaves[i + 1] + "," + s.leaves[i + 2]);
        }
        assertTrue(leaves.contains("2,3,0"));
        assertFalse(leaves.contains("3,3,0"), "x 3 is outside the 5-wide map");
        assertTrue(leaves.contains("0,4,0"));
        assertFalse(leaves.contains("0,5,0"), "y 5 is above the 4-tall map");
    }

    @Test
    void branchesAboveTheLeafMapRotBackToTheLeaves() {
        // A 10-block trunk and a 6-tall leaf map (y 1 to 6): the cluster sits one above the only twig (y 10), outside the
        // map, so the tree has no leaves. Each cell then has one support (the branch below) and rots, down to y 1, whose
        // second support (y 2) is gone too: nothing is left, as Dynamic Trees leaves nothing of a tree with no leaves.
        final int[] cluster = {0, 1, 0};
        final TreeShape tall = TreeShape.of(code(UP, UP, UP, UP, UP, UP, UP, UP, UP, UP), NORTH, 2, cluster, 3, 3, 6, false);
        assertArrayEquals(new int[0], tall.branches);
        // Inside the map, nothing rots: the twig at y 3 has the branch below and its leaf above.
        final TreeShape low = TreeShape.of(code(UP, UP, UP), NORTH, 2, cluster, 3, 3, 6, false);
        assertArrayEquals(new int[]{0, 1, 0, 0, 2, 0, 0, 3, 0}, low.branches);
    }

    @Test
    void rotStopsWhereLeavesHoldABranch() {
        // A fork at y 2: a short arm west (with its leaf, map tall enough) and a tall trunk past the map's top (6).
        final int[] cluster = {0, 1, 0};
        final TreeShape s = TreeShape.of(code(UP, UP, FORK, WEST, RETURN, UP, UP, UP, UP, UP, UP), NORTH, 2, cluster, 3, 3, 6, false);
        // The trunk's twig at y 8 has no leaf (y 9 is outside the map) and rots down through y 3: y 3 is no twig, so the
        // arm's leaf beside it does not hold it, and one branch is not enough. y 2 stays (y 1 and the arm), y 1 (the
        // soil and y 2), and the arm (y 2 and its leaf).
        assertArrayEquals(new int[]{0, 1, 0, 0, 2, 0, -1, 2, 0}, s.branches);
        assertEquals(3, s.top);
        // Palm leaves hold any branch: then y 3 stays, held by y 2 and the arm's leaf.
        final TreeShape palm = TreeShape.of(code(UP, UP, FORK, WEST, RETURN, UP, UP, UP, UP, UP, UP), NORTH, 2, cluster, 3, 3, 6, true);
        assertArrayEquals(new int[]{0, 1, 0, 0, 2, 0, -1, 2, 0, 0, 3, 0}, palm.branches);
    }

    @Test
    void aShapeWithoutLeavesKeepsItsBranchesAndDoesNotRot() {
        final TreeShape s = TreeShape.branchesOnly(code(UP, UP, UP), NORTH);
        assertArrayEquals(new int[]{0, 1, 0, 0, 2, 0, 0, 3, 0}, s.branches);
        assertEquals(0, s.leaves.length);
        assertEquals(3, s.top);
    }

    @Test
    void differentCodesGiveDifferentShapes() {
        final int[] cluster = {0, 1, 0};
        assertNotEquals(TreeShape.of(code(UP, UP), NORTH, 2, cluster, 3, 3, 32, false).top,
                TreeShape.of(code(UP, UP, UP, UP), NORTH, 2, cluster, 3, 3, 32, false).top);
    }
}
