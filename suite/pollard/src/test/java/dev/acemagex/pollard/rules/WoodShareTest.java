package dev.acemagex.pollard.rules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.SplittableRandom;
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

    /** Wood that comes off bit by bit, each bit given for with what was left over before, gives what it would have given in one go. */
    @Test
    void woodThatComesOffInBitsLosesNothing() {
        final SplittableRandom random = new SplittableRandom(334);
        for (int i = 0; i < 10_000; i++) {
            int whole = 0;
            int given = 0;
            int[] left = {0};
            for (int bits = random.nextInt(1, 40); bits > 0; bits--) {
                final int bit = random.nextInt(3000);
                whole += bit;
                final int[] off = WoodShare.sum(new int[] {bit}, left);
                given += worth(off[0]);
                left = WoodShare.left(off, off, WoodShare.STICK);
            }
            assertEquals(worth(whole), given);
        }
    }

    /** With a tool's luck in it: what is left over is what the wood gave too little for, before the luck. */
    @Test
    void whatIsLeftOverIsReckonedBeforeTheLuck() {
        assertArrayEquals(new int[] {89}, WoodShare.left(new int[] {1728}, new int[] {2160}, WoodShare.STICK));
        assertArrayEquals(new int[] {300, 0}, WoodShare.left(new int[] {300, 1024}, new int[] {300, 1024}, WoodShare.STICK));
        assertArrayEquals(new int[] {3136}, WoodShare.left(new int[] {3136}, new int[] {3136}, WoodShare.LOG), "a wood without sticks gives logs or nothing");
        assertArrayEquals(new int[] {700}, WoodShare.left(new int[] {700}, new int[] {0}, WoodShare.STICK), "where trees give nothing");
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
