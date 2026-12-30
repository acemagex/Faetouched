package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * The HUD row's layout (suite/heddle/docs/client-cues-and-hud.md), with no game: centred, in order, gapped, offset below or above,
 * scaled, rounded to the nearest GUI pixel, negative widths as 0.
 */
class HudLayoutTest {

    @Test
    void onePieceIsCentredBelowTheCrosshair() {
        final int[][] at = HudLayout.place(new int[] {40}, 5, 400, 300, 12, 1F);
        assertArrayEquals(new int[] {180, 162}, at[0]);
    }

    @Test
    void piecesSitSideBySideInOrderWithAGap() {
        final int[][] at = HudLayout.place(new int[] {40, 10}, 9, 400, 300, 12, 1F);
        // total 40 + 4 + 10 = 54, centred on 200: from 173
        assertEquals(173, at[0][0]);
        assertEquals(173 + 40 + HudLayout.GAP, at[1][0]);
        assertEquals(at[0][1], at[1][1], "one row");
    }

    @Test
    void theScaleKeepsTheRowCentredAndItsOffsetInScreenPixels() {
        final int[][] at = HudLayout.place(new int[] {40}, 5, 400, 300, 12, 2F);
        // in a pose scaled by 2: the screen's middle column is 100, the row's top (150 + 12) / 2 = 81
        assertArrayEquals(new int[] {80, 81}, at[0]);
    }

    @Test
    void anOffsetOfZeroPutsTheRowsTopOnTheCrosshair() {
        // 0 belongs to the below-crosshair branch: the top at 150, not the bottom (which would put the top at 140)
        assertEquals(150, HudLayout.place(new int[] {10}, 10, 400, 300, 0, 1F)[0][1]);
    }

    @Test
    void aNegativeOffsetPutsTheRowsBottomEdgeAbove() {
        // a row 10 high, offset -12: its bottom edge at 150 - 12 = 138, so its top at 128
        assertEquals(128, HudLayout.place(new int[] {10}, 10, 400, 300, -12, 1F)[0][1]);
        // scaled by 2: bottom at 138 / 2 = 69 in the pose, top 69 - 10 = 59 (the row's height is in the pose's pixels)
        assertEquals(59, HudLayout.place(new int[] {10}, 10, 400, 300, -12, 2F)[0][1]);
    }

    @Test
    void positionsRoundToTheNearestPixel() {
        // an odd total, 9 wide, centred on 200: 195.5 rounds to 196 (a cast or floor would give 195)
        assertEquals(196, HudLayout.place(new int[] {9}, 9, 400, 300, 12, 1F)[0][0]);
        // a scale of 1.5: centre 200 / 1.5 = 133.33, minus 5 = 128.33 rounds to 128 (ceil would give 129);
        // top (150 + 13) / 1.5 = 108.67 rounds to 109 (a cast or floor would give 108)
        assertArrayEquals(new int[] {128, 109}, HudLayout.place(new int[] {10}, 5, 400, 300, 13, 1.5F)[0]);
        // below, a top that rounds down: (150 + 14) / 1.5 = 109.33 rounds to 109 (ceil would give 110)
        assertEquals(109, HudLayout.place(new int[] {10}, 5, 400, 300, 14, 1.5F)[0][1]);
        // above, a row 10 high at a scale of 1.5: (150 - 13) / 1.5 = 91.33 rounds to 91, top 81 (ceil would give 82);
        // (150 - 11) / 1.5 = 92.67 rounds to 93, top 83 (a cast or floor would give 82)
        assertEquals(81, HudLayout.place(new int[] {10}, 10, 400, 300, -13, 1.5F)[0][1]);
        assertEquals(83, HudLayout.place(new int[] {10}, 10, 400, 300, -11, 1.5F)[0][1]);
    }

    @Test
    void aNegativeWidthCountsAsZero() {
        final int[][] at = HudLayout.place(new int[] {-20, 10}, 5, 400, 300, 12, 1F);
        // total 0 + 4 + 10 = 14, centred: from 193; the second piece 4 after the first (0 wide)
        assertEquals(193, at[0][0]);
        assertEquals(197, at[1][0]);
    }
}
