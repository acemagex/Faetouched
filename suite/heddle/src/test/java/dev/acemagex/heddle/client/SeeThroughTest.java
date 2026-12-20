package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.junit.jupiter.api.Test;

/**
 * 0.13.0: the see-through pass's order (api-sketch-0.13.md, section 6) and the carving settings' defaults and words
 * (sections 3.2, 4 and 5; the author's answers 90 to 92).
 */
class SeeThroughTest {

    @Test
    void faceOutlinesThenBlockOutlinesThenChipOutlinesThenTheGuideOverThem() {
        // 0.18.2 (B-207): a flash's block outline lies over a vein's wireframe, so the faces come first
        assertEquals(List.of("face outlines", "block outlines", "chip outlines", "x-ray guides"), SeeThroughPass.ORDER);
        // the author: the staff "should render over the chipping guide", so the guide is last
        assertEquals("x-ray guides", SeeThroughPass.ORDER.get(SeeThroughPass.ORDER.size() - 1));
    }

    @Test
    void theCarvingSettingsDefaultToTheAuthorsAnswers() {
        assertEquals("buffer", spec("carving.body_draw").getDefault());
        assertEquals("xray", spec("carving.guide_mode").getDefault(), "answer 91: x-ray the default, tint kept");
        assertEquals("target", spec("carving.xray_layer").getDefault());
        assertEquals(0.25, spec("carving.xray_alpha").getDefault(), "B-192: half of answer 90's half see-through");
        assertEquals(true, spec("carving.guide_wireframe").getDefault(), "B-192: the guide's wireframe on by default");
        assertEquals("near", spec("carving.guide_wireframe_edges").getDefault(), "B-196: near, his choice");
        assertEquals("cube", spec("carving.chip_outline").getDefault());
        // before the file is read, the same
        assertTrue(ClientConfig.bodyBuffered());
        assertTrue(ClientConfig.guideXray());
        assertTrue(ClientConfig.xrayTarget());
        assertEquals(0.25F, ClientConfig.xrayAlpha());
        assertTrue(ClientConfig.guideWireframe());
        assertTrue(ClientConfig.wireframeNearOnly());
        assertEquals("cube", ClientConfig.chipOutline());
    }

    @Test
    void eachSettingTakesOnlyItsWordsAndNeverThrowsOnNull() {
        assertTrue(ClientConfig.isWord("both", ClientConfig.CHIP_OUTLINE_WORDS));
        assertTrue(ClientConfig.isWord("cells", ClientConfig.CHIP_OUTLINE_WORDS));
        assertFalse(ClientConfig.isWord("red", ClientConfig.CHIP_OUTLINE_WORDS));
        assertFalse(ClientConfig.isWord(null, ClientConfig.CHIP_OUTLINE_WORDS), "NeoForge asks a missing key's validator about null");
        assertFalse(ClientConfig.isWord("translucent", ClientConfig.GUIDE_MODE_WORDS), "only x-ray and tint are built");
        assertTrue(spec("carving.xray_alpha").test(0.1), "0.1 is the floor: below it a shader pack discards the guide");
        assertFalse(spec("carving.xray_alpha").test(0.05));
    }

    @Test
    void aPlanesOutlineIsItsBoxWhateverTheStyle() {
        final net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(0, 3, 0, 16, 4, 16);
        final dev.acemagex.heddle.api.client.ChipOutline plane = new dev.acemagex.heddle.api.client.ChipOutline(it.unimi.dsi.fastutil.ints.IntList.of(), box);
        final dev.acemagex.heddle.api.client.ChipOutline cube = new dev.acemagex.heddle.api.client.ChipOutline(it.unimi.dsi.fastutil.ints.IntList.of(5), box);
        for (final String style : ClientConfig.CHIP_OUTLINE_WORDS) {
            assertTrue(SeeThroughPass.drawsCube(plane, style), "a plane's box in " + style);
            assertFalse(SeeThroughPass.drawsCells(plane, style), "no cells to draw in " + style);
        }
        // the control: a cube's outline still follows the style
        assertFalse(SeeThroughPass.drawsCube(cube, "cells"));
        assertTrue(SeeThroughPass.drawsCells(cube, "cells"));
        assertTrue(SeeThroughPass.drawsCube(cube, "both"));
        assertTrue(SeeThroughPass.drawsCells(cube, "both"));
        assertFalse(SeeThroughPass.drawsCells(cube, "cube"));
    }

    private static ModConfigSpec.ValueSpec spec(final String path) {
        return ClientConfig.SPEC.getSpec().get(path);
    }
}
