package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** 0.13.0: a body face's colour, shade and texture place (suite/heddle/docs/scenes-cell-bodies.md). */
class BodyPaintTest {

    private static final int GOLD = 0xFFE8B040;

    @Test
    void theGuidesCellsAreItsColourAndTintWarmsOnlyOverTheGuide() {
        final int guideFace = CellMesher.pack(1, 1, 1, 1, CellMesher.FLAG_GUIDE);
        final int overGuide = CellMesher.pack(0, 1, 1, 4, CellMesher.FLAG_BEHIND);
        final int plain = CellMesher.pack(0, 0, 0, 4, 0);
        assertEquals(GOLD, BodyPaint.colour(guideFace, GOLD, false));
        assertEquals(GOLD, BodyPaint.colour(guideFace, GOLD, true), "an uncovered staff cell is gold in both modes");
        assertEquals(0xFFFFFFFF, BodyPaint.colour(overGuide, GOLD, false), "x-ray: the wood stays wood");
        assertEquals(BodyPaint.TINT, BodyPaint.colour(overGuide, GOLD, true), "tint: warmed over the staff");
        assertEquals(0xFFFFFFFF, BodyPaint.colour(plain, GOLD, true), "and nowhere else");
        assertEquals(0xFF000000 | 0x123456, BodyPaint.colour(guideFace, 0x00123456, false), "the guide's alpha is ignored: drawn opaque");
    }

    @Test
    void shadeDarkensTheColourAndKeepsItsAlpha() {
        assertEquals(0xFFFFFFFF, BodyPaint.scale(0xFFFFFFFF, 1F));
        assertEquals(0xFF808080, BodyPaint.scale(0xFFFFFFFF, 0.5F), "the bottom face's shade");
        assertEquals(0x80000000 | 0x99 << 16 | 0x99 << 8 | 0x99, BodyPaint.scale(0x80FFFFFF, 0.6F));
    }

    @Test
    void eachCellIsOnePixelOfItsBlocksTexture() {
        // cell (3, 18, 5) at 16 a block is in the log's upper block; its +x face's corners span u 5/16..6/16 and v 13/16..14/16
        final int face = CellMesher.pack(3, 18, 5, 5, 0);
        final float[][] c = CellMesher.corners(face);
        float uMin = 1;
        float uMax = 0;
        float vMin = 1;
        float vMax = 0;
        for (final float[] p : c) {
            final float[] uv = BodyPaint.uv(p, CellMesher.DIRS[5], 3, 18, 5, 16, false);
            uMin = Math.min(uMin, uv[0]);
            uMax = Math.max(uMax, uv[0]);
            vMin = Math.min(vMin, uv[1]);
            vMax = Math.max(vMax, uv[1]);
        }
        assertArrayEquals(new float[] {5 / 16F, 6 / 16F, 13 / 16F, 14 / 16F}, new float[] {uMin, uMax, vMin, vMax}, 1e-6F);
        // the top: x and z, the end grain
        final float[] top = BodyPaint.uv(new float[] {4, 16, 7}, CellMesher.DIRS[1], 3, 15, 6, 16, true);
        assertArrayEquals(new float[] {4 / 16F, 7 / 16F}, top, 1e-6F);
    }
}
