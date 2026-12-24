package dev.acemagex.pollard.rules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.SplittableRandom;
import java.util.function.IntUnaryOperator;
import org.junit.jupiter.api.Test;

class WoodShareTest {

    /** What Dynamic Trees gives for one kind of wood, in sticks: its logs at eight each, and a stick for each whole eighth left over. */
    private static int worth(final int voxels) {
        return voxels / 4096 * 8 + voxels % 4096 * 8 / 4096;
    }

    @Test
    void keptAndBrokenWoodComeToWhatChoppingGives() {
        final SplittableRandom random = new SplittableRandom(52);
        for (int i = 0; i < 100_000; i++) {
            final int[] whole = {random.nextInt(200_000), random.nextInt(20_000)};
            final int[] kept = {random.nextInt(whole[0] + 1), random.nextInt(whole[1] + 1)};
            assertEquals(worth(whole[0]) + worth(whole[1]), worth(kept[0]) + worth(kept[1]) + WoodShare.sticks(whole, kept));
        }
    }

    /** As Dynamic Trees works some wood before it gives for it: by the tool's luck, then by the server's factor, each time down to a whole voxel. */
    static IntUnaryOperator worked(final int fortune, final double harvest) {
        return voxels -> (int) ((int) (voxels * (1 + 0.25 * fortune)) * harvest);
    }

    /** Whatever a tree comes apart into, with whatever luck, with sticks or without: its pieces give what the whole gives, and none much more than it would alone. */
    @Test
    void allThePiecesGiveWhatTheWholeGives() {
        final SplittableRandom random = new SplittableRandom(334);
        final double[] harvests = {0, 0.3, 1, 1.7, 3};
        for (int i = 0; i < 20_000; i++) {
            final IntUnaryOperator worked = worked(random.nextInt(4), harvests[random.nextInt(harvests.length)]);
            final int least = random.nextInt(3) == 0 ? WoodShare.LOG : WoodShare.STICK;
            final int[] given = new int[2];
            int[] before = {};
            for (int pieces = random.nextInt(1, 40); pieces > 0; pieces--) {
                final int[] own = random.ints(random.nextInt(1, 3), 0, 3000).toArray();
                final WoodShare.Piece piece = new WoodShare.Piece(before, own);
                final int[] asked = piece.asked(worked, least);
                for (int kind = 0; kind < asked.length; kind++) {
                    final int gives = worked.applyAsInt(asked[kind]) / least;
                    final int alone = kind < own.length ? worked.applyAsInt(own[kind]) / least : 0;
                    assertTrue(gives >= alone && gives <= alone + 2, "a piece that gives " + alone + " alone gives " + gives);
                    given[kind] += gives;
                }
                before = piece.after();
            }
            for (int kind = 0; kind < before.length; kind++) assertEquals(worked.applyAsInt(before[kind]) / least, given[kind]);
        }
    }

    /** Three limbs of 4,800 voxels, as the server row cuts them: nine sticks' worth each, and the bits left over come to one more with the third. */
    @Test
    void theRowsLimbs() {
        final IntUnaryOperator plain = worked(0, 1);
        assertArrayEquals(new int[] {9 * WoodShare.STICK}, new WoodShare.Piece(new int[0], new int[] {4800}).asked(plain, WoodShare.STICK));
        assertArrayEquals(new int[] {9 * WoodShare.STICK}, new WoodShare.Piece(new int[] {4800}, new int[] {4800}).asked(plain, WoodShare.STICK));
        assertArrayEquals(new int[] {10 * WoodShare.STICK}, new WoodShare.Piece(new int[] {9600}, new int[] {4800}).asked(plain, WoodShare.STICK));
        assertArrayEquals(new int[] {0, 0}, new WoodShare.Piece(new int[] {700}, new int[] {0, 300}).asked(plain, WoodShare.STICK));
    }

    @Test
    void nothingBrokenGivesNoSticks() {
        assertEquals(0, WoodShare.sticks(new int[] {51_968, 777}, new int[] {51_968, 777}));
    }

    @Test
    void aKindOfWoodAllBrokenIsAllSticks() {
        assertEquals(8 + 4, WoodShare.sticks(new int[] {4096, 2048}, new int[] {0}));
        assertEquals(8, WoodShare.sticks(new int[] {4096}, new int[] {0}));
    }

    /** The oak of the server rows: a trunk of radius 8 and 8 blocks, four limbs of radius 5 and 3 blocks. */
    @Test
    void theRowsOak() {
        final int limb = 3 * WoodShare.voxels(5);
        final int whole = 8 * WoodShare.voxels(8) + 4 * limb;
        assertEquals(51_968, whole);
        assertEquals(9, WoodShare.sticks(new int[] {whole}, new int[] {whole - limb}));
        assertEquals(19, WoodShare.sticks(new int[] {whole}, new int[] {whole - 2 * limb}));
        assertEquals(12 * 8 + 5, worth(whole));
    }
}
